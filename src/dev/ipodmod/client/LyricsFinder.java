package dev.ipodmod.client;

import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

final class LyricsFinder {
   private static final Logger LOG = LogUtils.getLogger();
   private static final String AGENT = "ipodmod/0.1.0 (Minecraft Forge mod; synced lyrics)";
   private static final Set<Path> TRIED = ConcurrentHashMap.newKeySet();

   /** Those of songs that aren't files, only as long as the game runs: what somebody listens to is not written down anywhere. */
   private static final Map<String, Lyrics> HEARD = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, Lyrics> eldest) {
         return this.size() > 60;
      }
   });

   private LyricsFinder() {
   }

   /** For a song from Spotify or Apple Music. The answer comes on the game's own thread, and may be that there are none. */
   static void find(String artist, String title, long durationMs, Consumer<Lyrics> found) {
      LyricsSearch.Query q = LyricsSearch.exactly(artist, title);
      String key = artist + "\n" + title + "\n" + Math.round(durationMs / 4000.0);
      Lyrics known = HEARD.get(key);
      if (known != null) {
         found.accept(known);
      } else if (q.firstArtist().isEmpty()) {
         found.accept(Lyrics.EMPTY); // an advertisement, or an episode of something
      } else {
         CompletableFuture.runAsync(
            () -> {
               Lyrics lyrics = Lyrics.EMPTY;

               try {
                  for (String url : LyricsSearch.urls(q)) {
                     String body = get(url);
                     LyricsSearch.Found f = body == null ? null : LyricsSearch.pick(q, body, durationMs / 1000.0, true);
                     if (f != null) {
                        lyrics = Lyrics.parse(LyricsSearch.lrc(f).lines().toList());
                        break;
                     }
                  }

                  HEARD.put(key, lyrics);
               } catch (Exception e) {
                  LOG.warn("iPod: couldn't look for lyrics: {}", e.toString()); // tried again the next time the song comes
               }

               Lyrics got = lyrics;
               Minecraft.m_91087_().execute(() -> found.accept(got));
            },
            Util.m_183991_()
         );
      }
   }

   static Path lrcFor(Path audio) {
      String name = audio.getFileName().toString();
      int dot = name.lastIndexOf(46);
      return audio.resolveSibling((dot > 0 ? name.substring(0, dot) : name) + ".lrc");
   }

   @Nullable
   static Path saved(Path audio) {
      Path p = lrcFor(audio);
      return Files.isRegularFile(p) && !Rejected.is(Rejected.What.LYRICS, audio, p) ? p : null;
   }

   /** They may be looked for once more, though they were already. */
   static void again(Path song) {
      TRIED.remove(song);
   }

   static void find(MusicLibrary.Track track, long durationMs, Consumer<Path> found) {
      Path audio = track.audio();
      if (!Rejected.any(Rejected.What.LYRICS, audio) && TRIED.add(audio)) {
         LyricsSearch.Query asked = LyricsSearch.query(track.artist(), track.title());
         double fileS = durationMs / 1000.0;
         CompletableFuture.runAsync(
            () -> {
               LyricsSearch.Query q = asked;

               try {
                  if (q.firstArtist().isEmpty()) {
                     // the shop with the covers knows better whose song it is than the lyrics that people have sent in
                     JsonObject song = CoverSearch.find(q, CoverFinder.countries(), fileS, LyricsFinder::get);
                     if (song != null) {
                        q = LyricsSearch.query(CoverSearch.artist(song), track.title());
                     }
                  }

                  for (String url : LyricsSearch.urls(q)) {
                     String body = get(url);
                     if (body != null) {
                        LyricsSearch.Found f = LyricsSearch.pick(q, body, fileS);
                        if (f != null) {
                           Path out = lrcFor(audio);
                           if (!Files.exists(out)) {
                              Files.writeString(out, LyricsSearch.lrc(f), StandardCharsets.UTF_8);
                           }

                           LOG.info(
                              "iPod: lyrics for \"{} - {}\" found (\"{} - {}\"{}), saved as {}",
                              q.firstArtist(),
                              q.title(),
                              f.artist(),
                              f.title(),
                              f.scale() != 1.0 ? String.format(Locale.ROOT, ", times x %.3f", f.scale()) : "",
                              out.getFileName()
                           );
                           Minecraft.m_91087_().execute(() -> found.accept(out));
                           return;
                        }
                     }
                  }

                  LOG.info("iPod: no synced lyrics found for \"{} - {}\"", q.firstArtist(), q.title());
               } catch (Exception e) {
                  TRIED.remove(audio);
                  LOG.warn("iPod: couldn't look lyrics up for \"{} - {}\": {}", q.firstArtist(), q.title(), e.toString());
               }
            },
            Util.m_183991_()
         );
      }
   }

   @Nullable
   private static String get(String url) throws IOException {
      HttpURLConnection c = (HttpURLConnection)URI.create(url).toURL().openConnection();
      c.setConnectTimeout(10000);
      c.setReadTimeout(15000);
      c.setRequestProperty("User-Agent", AGENT);
      c.setRequestProperty("Accept", "application/json");

      try {
         if (c.getResponseCode() != 200) {
            return null;
         }

         try (InputStream in = c.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
         }
      } finally {
         c.disconnect();
      }
   }
}
