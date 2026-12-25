package dev.ipodmod.client;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.NativeImage.Format;
import com.mojang.logging.LogUtils;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

final class CoverFinder {
   private static final Logger LOG = LogUtils.getLogger();
   private static final String AGENT = "ipodmod/0.1.0 (Minecraft Forge mod; album art for local songs)";
   private static final int INSIDE_SIZE = 400;
   private static final Set<Path> TRIED = ConcurrentHashMap.newKeySet();
   private static final Set<Path> TAKING = ConcurrentHashMap.newKeySet();
   private static final ExecutorService TAKER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "iPod album art in songs");
      t.setDaemon(true);
      t.setPriority(3);
      return t;
   });
   private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "iPod album art");
      t.setDaemon(true);
      return t;
   });

   private CoverFinder() {
   }

   static Path pngFor(Path audio) {
      String name = audio.getFileName().toString();
      int dot = name.lastIndexOf(46);
      return audio.resolveSibling((dot > 0 ? name.substring(0, dot) : name) + ".png");
   }

   /** Takes the picture out of the song's file, or looks for one on the internet if there is none in it and online allows it. */
   static void find(MusicLibrary.Track track, boolean online) {
      Path audio = track.audio();
      if (track.cover() == null && MusicLibrary.pictureInside(audio)) {
         if (!Rejected.is(Rejected.What.COVER, audio, audio) && TAKING.add(audio)) {
            TAKER.execute(() -> take(track, online));
         }
      } else if (track.cover() == null && online && !Rejected.any(Rejected.What.COVER, audio) && TRIED.add(audio)) {
         QUEUE.execute(() -> {
            LyricsSearch.Query q = query(track);

            try {
               try {
                  Path out = pngFor(audio);
                  if (!Files.exists(out)) {
                     double seconds = q.firstArtist().isEmpty() ? MusicLibrary.durationMs(audio) / 1000.0 : 0.0;
                     JsonObject song = CoverSearch.find(q, countries(), seconds, CoverFinder::text);
                     if (song == null) {
                        LOG.info("iPod: no album art found for \"{} - {}\"", q.firstArtist(), q.title());
                        return;
                     }

                     byte[] picture = bytes(CoverSearch.picture(song));
                     if (picture == null) {
                        throw new IOException("the picture didn't come");
                     }

                     try (NativeImage img = NativeImage.m_85048_(Format.RGBA, new ByteArrayInputStream(picture))) {
                        img.m_85066_(out);
                     }

                     LOG.info("iPod: album art for \"{} - {}\" saved as {}", q.firstArtist(), q.title(), out.getFileName());
                  }

                  Minecraft.m_91087_().execute(() -> IpodPlayer.coverFound(audio, out));
               } catch (Exception e) {
                  TRIED.remove(audio);
                  LOG.warn("iPod: couldn't look album art up for \"{} - {}\": {}", q.firstArtist(), q.title(), e.toString());
               }
            } finally {
               try {
                  Thread.sleep(CoverSearch.APART_MS);
               } catch (InterruptedException ignored) {
                  Thread.currentThread().interrupt();
               }
            }
         });
      }
   }

   /** It may be looked for once more, though it was already. */
   static void again(Path song) {
      TRIED.remove(song);
   }

   static Set<String> countries() {
      return CoverSearch.countries(Minecraft.m_91087_().m_91102_().m_264236_(), Locale.getDefault().getCountry());
   }

   /** Its lyrics were found, and they say whose song it is: the cover that couldn't be told before is looked for once more. */
   static void artistKnown(MusicLibrary.Track track) {
      if (track.artist().isEmpty() && track.cover() == null && TRIED.remove(track.audio())) {
         find(track, true);
      }
   }

   private static void take(MusicLibrary.Track track, boolean online) {
      Path audio = track.audio();

      try {
         byte[] picture = Tags.picture(audio);
         if (picture == null) {
            throw new IOException("a kind of picture that can't be read");
         }

         Path out = MusicLibrary.coverFile(audio);
         Files.createDirectories(out.getParent());
         Path temp = out.resolveSibling(out.getFileName() + ".tmp");
         Files.write(temp, square(picture));
         Files.move(temp, out, StandardCopyOption.REPLACE_EXISTING);
         MusicLibrary.pictureTaken(audio, out);
         Minecraft.m_91087_().execute(() -> IpodPlayer.coverFound(audio, out));
      } catch (Exception e) {
         LOG.warn("iPod: the album art in {} can't be used: {}", audio.getFileName(), e.toString());
         MusicLibrary.pictureTaken(audio, null);
         Minecraft.m_91087_().execute(() -> find(track, online));
      } finally {
         TAKING.remove(audio);
      }
   }

   /** The middle of the picture, as large as the iPod shows it, as a .jpg. */
   private static byte[] square(byte[] picture) throws IOException {
      try (NativeImage all = NativeImage.m_85048_(Format.RGBA, new ByteArrayInputStream(picture))) {
         int side = Math.min(all.m_84982_(), all.m_85084_());
         int size = Math.min(side, INSIDE_SIZE);

         try (NativeImage small = new NativeImage(Format.RGBA, size, size, false)) {
            all.m_85034_((all.m_84982_() - side) / 2, (all.m_85084_() - side) / 2, side, side, small);
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);

            for (int y = 0; y < size; y++) {
               for (int x = 0; x < size; x++) {
                  int abgr = small.m_84985_(x, y);
                  image.setRGB(x, y, (abgr & 255) << 16 | abgr & 0xFF00 | abgr >> 16 & 255);
               }
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream(65536);
            ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();

            try (MemoryCacheImageOutputStream to = new MemoryCacheImageOutputStream(out)) {
               writer.setOutput(to);
               ImageWriteParam how = writer.getDefaultWriteParam();
               how.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
               how.setCompressionQuality(0.92F);
               writer.write(null, new IIOImage(image, null, null), how);
            } finally {
               writer.dispose();
            }

            return out.toByteArray();
         }
      }
   }

   private static LyricsSearch.Query query(MusicLibrary.Track track) {
      Path lrc = track.lrc() != null ? track.lrc() : LyricsFinder.saved(track.audio());
      if (lrc != null) {
         try {
            String ar = null;
            String ti = null;
            List<String> lines = Files.readAllLines(lrc, StandardCharsets.UTF_8);

            for (String l : lines.subList(0, Math.min(lines.size(), 12))) {
               String s = l.trim().replace("\ufeff", "");
               if (s.startsWith("[ar:") && s.endsWith("]")) {
                  ar = s.substring(4, s.length() - 1).trim();
               }

               if (s.startsWith("[ti:") && s.endsWith("]")) {
                  ti = s.substring(4, s.length() - 1).trim();
               }
            }

            if (ar != null && ti != null && !ar.isEmpty() && !ti.isEmpty()) {
               return LyricsSearch.query(ar, ti);
            }
         } catch (IOException | RuntimeException var8) {
         }
      }

      return LyricsSearch.query(track.artist(), track.title());
   }

   @Nullable
   private static String text(String url) throws IOException {
      byte[] b = bytes(url);
      return b == null ? null : new String(b, StandardCharsets.UTF_8);
   }

   @Nullable
   private static byte[] bytes(String url) throws IOException {
      HttpURLConnection c = (HttpURLConnection)URI.create(url).toURL().openConnection();
      c.setConnectTimeout(10000);
      c.setReadTimeout(15000);
      c.setRequestProperty("User-Agent", "ipodmod/0.1.0 (Minecraft Forge mod; album art for local songs)");

      try {
         int code = c.getResponseCode();
         if (code == 403 || code == 429 || code >= 500) { // the shop says 403 to somebody who asks too often
            throw new IOException("HTTP " + code);
         }

         if (code != 200) {
            return null;
         }

         try (InputStream in = c.getInputStream()) {
            return in.readAllBytes();
         }
      } finally {
         c.disconnect();
      }
   }
}
