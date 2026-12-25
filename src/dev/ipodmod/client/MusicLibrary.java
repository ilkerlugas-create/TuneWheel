package dev.ipodmod.client;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

public final class MusicLibrary {
   /** How deep the folders in the iPod's folders may be nested. */
   private static final int DEPTH = 8;
   /** The songs' own information is read at once for as long as nobody notices it, the rest while the game goes on. */
   private static final long AT_ONCE = 25000000L;
   private static final long SHOW_EVERY = 2000000000L;
   private static final Pattern NUMBER = Pattern.compile("^\\d{1,2} - (?=\\S)");
   private static final Pattern NO_TITLE = Pattern.compile("(?iu)(?:(?:track|parça|titel|pista|piste|faixa|трек|дорожка)[\\s_#]*)?\\d+");
   private static final Pattern ADDRESS = Pattern.compile("(?i)https?:|www\\.|\\.(?:com|net|org|info|biz)\\b");
   private static final Pattern CHANNEL = Pattern.compile("(?i)(?:\\s*vevo| - topic)$");
   private static final Map<Path, Known> KNOWN = new ConcurrentHashMap<>();
   private static final Set<Path> ASKED = ConcurrentHashMap.newKeySet();
   private static final ExecutorService READER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "iPod song information");
      t.setDaemon(true);
      t.setPriority(2);
      return t;
   });

   private MusicLibrary() {
   }

   static String ending(Path file) {
      String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
      return name.substring(name.lastIndexOf(46) + 1);
   }

   static long durationMs(Path file) {
      if (SoundCache.needed(file)) {
         long ms = Tags.read(file).durationMs();
         Path made = ms > 0L ? null : SoundCache.playable(file);
         return made == null ? ms : durationMs(made);
      }

      return switch (ending(file)) {
         case "mp3" -> Mp3AudioStream.durationMs(file);
         case "ogg" -> OggInfo.durationMs(file);
         default -> Tags.read(file).durationMs();
      };
   }

   public static Path folder() {
      return Media.MUSIC.folder();
   }

   public static List<MusicLibrary.Track> scan() {
      return scan(Media.MUSIC);
   }

   /** All files of this kind: first those in the folder itself, then those in the folders in it. */
   public static List<MusicLibrary.Track> scan(Media media) {
      Looked looked;

      try {
         Files.createDirectories(media.folder());
         looked = look(media);
      } catch (IOException e) {
         return List.of();
      }

      long until = ASKED.isEmpty() ? System.nanoTime() + AT_ONCE : 0L; // the reader is at it already
      boolean now = until != 0L;
      List<MusicLibrary.Track> tracks = new ArrayList<>(looked.files.size());
      List<Found> later = new ArrayList<>();

      for (Found f : looked.files) {
         Known known = null;
         if (media.playable()) {
            known = KNOWN.get(f.file);
            if (known == null || known.size != f.size || known.time != f.time) {
               if (now && System.nanoTime() < until) {
                  known = learn(f, media);
               } else if (ASKED.add(f.file)) {
                  later.add(f);
               }
            }
         }

         tracks.add(track(f.file, media, known, looked.beside(f, ".lrc"), looked.beside(f, ".png")));
      }

      if (!later.isEmpty()) {
         READER.execute(() -> {
            long shown = System.nanoTime();

            for (Found f : later) {
               learn(f, media);
               ASKED.remove(f.file);
               if (System.nanoTime() - shown > SHOW_EVERY) {
                  shown = System.nanoTime();
                  Minecraft.m_91087_().execute(() -> IpodPlayer.tagsRead(media));
               }
            }

            Minecraft.m_91087_().execute(() -> IpodPlayer.tagsRead(media));
         });
      }

      return List.copyOf(tracks);
   }

   /** Looks through the folder and the folders in it. */
   static Looked look(Media media) throws IOException {
      Path folder = media.folder();
      List<Found> files = new ArrayList<>();
      Map<String, Path> beside = new HashMap<>();
      Files.walkFileTree(folder, EnumSet.of(FileVisitOption.FOLLOW_LINKS), DEPTH, new SimpleFileVisitor<>() {
         @Override
         public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes about) {
            String name = dir.getFileName().toString();
            return !dir.equals(folder) && (name.startsWith(".") || name.equals("__MACOSX")) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
         }

         @Override
         public FileVisitResult postVisitDirectory(Path dir, @Nullable IOException e) {
            return FileVisitResult.CONTINUE; // what could be read of it counts
         }

         @Override
         public FileVisitResult visitFile(Path file, BasicFileAttributes about) {
            String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
            boolean wanted = media.accepts(file) && !name.startsWith("._");
            boolean helps = name.endsWith(".lrc") || name.endsWith(".png");
            if (about.isRegularFile() && (wanted || helps)) {
               String order = folder.relativize(file.resolveSibling("")).toString().toLowerCase(Locale.ROOT) + "\0" + name;
               if (helps) {
                  beside.put(order, file);
               }

               if (wanted) {
                  files.add(new Found(file, order, about.size(), about.lastModifiedTime().toMillis()));
               }
            }

            return FileVisitResult.CONTINUE;
         }

         @Override
         public FileVisitResult visitFileFailed(Path file, IOException e) throws IOException {
            if (file.equals(folder)) {
               throw e;
            }

            return FileVisitResult.CONTINUE;
         }
      });
      files.sort(Comparator.comparing(Found::order));
      return new Looked(files, beside);
   }

   private static String base(Path file) {
      String name = file.getFileName().toString();
      return name.substring(0, name.lastIndexOf(46));
   }

   private static MusicLibrary.Track track(Path file, Media media, @Nullable Known known, @Nullable Path lrc, @Nullable Path cover) {
      String[] said = known != null ? new String[]{known.artist, known.title} : byName(base(file), media.playable());
      if (media == Media.MUSIC) {
         if (lrc != null && Rejected.is(Rejected.What.LYRICS, file, lrc)) {
            lrc = null;
         }

         if (cover != null && Rejected.is(Rejected.What.COVER, file, cover)) {
            cover = null;
         }
      }

      if (cover == null && known != null && known.cover != null && !Rejected.is(Rejected.What.COVER, file, file)) {
         cover = known.cover;
      }

      return new MusicLibrary.Track(said[1], said[0], file, lrc, cover);
   }

   /** Artist and title out of "Artist - Title". */
   private static String[] byName(String name, boolean song) {
      if (song) {
         name = NUMBER.matcher(name).replaceFirst(""); // the number on the album, not an artist
      }

      int dash = name.indexOf(" - ");
      return dash > 0 ? new String[]{name.substring(0, dash).trim(), name.substring(dash + 3).trim()} : new String[]{"", name};
   }

   /** Artist and title, from the file's own information or else from its name. */
   static String[] named(String name, Tags.Info info) {
      String[] plain = byName(name, true);
      String title = info.title();
      String artist = info.artist().replaceAll("\\s*;\\s*", ", ");
      if (title.isEmpty() || NO_TITLE.matcher(title).matches() || ADDRESS.matcher(title).find()) {
         return plain;
      }

      if (artist.isEmpty() || ADDRESS.matcher(artist).find()) {
         String[] both = byName(title, false);
         return both[0].isEmpty() && !plain[0].isEmpty() ? plain : both;
      }

      if (CHANNEL.matcher(artist).find()) { // the channel a video came from
         String[] both = byName(title, false);
         return both[0].isEmpty() ? new String[]{CHANNEL.matcher(artist).replaceFirst(""), title} : both;
      }

      String twice = artist + " - ";
      return new String[]{artist, title.regionMatches(true, 0, twice, 0, twice.length()) && title.length() > twice.length() ? title.substring(twice.length()).trim() : title};
   }

   private static Known learn(Found f, Media media) {
      Tags.Info info = Tags.read(f.file);
      String[] said = named(base(f.file), info);
      Known known = new Known(f.size, f.time, said[1], said[0]);
      if (info.picture() && media == Media.MUSIC) {
         Path cover = coverFile(f.file);
         if (Files.isRegularFile(cover)) {
            known.cover = cover;
         } else {
            known.picture = true;
         }
      }

      KNOWN.put(f.file, known);
      return known;
   }

   /** The same song, with what its file says about itself even if that wasn't read yet. */
   static MusicLibrary.Track sure(MusicLibrary.Track track, Media media) {
      if (media.playable() && !KNOWN.containsKey(track.audio())) {
         try {
            BasicFileAttributes about = Files.readAttributes(track.audio(), BasicFileAttributes.class);
            Known known = learn(new Found(track.audio(), "", about.size(), about.lastModifiedTime().toMillis()), media);
            return track(track.audio(), media, known, track.lrc(), track.cover());
         } catch (IOException e) {
            LogUtils.getLogger().warn("iPod: {} can't be read: {}", track.audio(), e.toString());
         }
      }

      return track;
   }

   /** Whether the song's own information was read already; until then its name may still change. */
   static boolean known(Path song) {
      return KNOWN.containsKey(song);
   }

   /** Whether there is a picture in the file that wasn't taken out yet. */
   static boolean pictureInside(Path song) {
      Known known = KNOWN.get(song);
      return known != null && known.picture;
   }

   /** The picture in the file was taken out; null: it can't be read. */
   static void pictureTaken(Path song, @Nullable Path cover) {
      Known known = KNOWN.get(song);
      if (known != null) {
         known.cover = cover;
         known.picture = false;
      }
   }

   static Path coverFile(Path song) {
      Path plain = VideoCache.cacheDir(FMLPaths.GAMEDIR.get().resolve("ipod_cache").resolve("covers"), song);
      return plain.resolveSibling(plain.getFileName() + ".jpg");
   }

   public record Track(String title, String artist, Path audio, @Nullable Path lrc, @Nullable Path cover) {
   }

   /** order: its folder and its name, which is how the files are sorted. */
   record Found(Path file, String order, long size, long time) {
   }

   /** beside: the lyrics and pictures that lie next to them. */
   record Looked(List<Found> files, Map<String, Path> beside) {
      @Nullable
      private Path beside(Found f, String type) {
         return this.beside.get(f.order.substring(0, f.order.lastIndexOf(46)) + type);
      }
   }

   private static final class Known {
      final long size;
      final long time;
      final String title;
      final String artist;
      volatile boolean picture;
      @Nullable
      volatile Path cover;

      Known(long size, long time, String title, String artist) {
         this.size = size;
         this.time = time;
         this.title = title;
         this.artist = artist;
      }
   }
}
