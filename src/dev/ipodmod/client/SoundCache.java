package dev.ipodmod.client;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Songs and episodes that the iPod has no reader for (.m4a, .flac and rare kinds of .wav and .ogg). The first time, an .ogg or .mp3 is made of them in ipod_cache,
 * by ffmpeg or by what Windows brings along; it takes a few seconds, and the next song is made while the one before it plays.
 */
final class SoundCache {
   private static final Logger LOG = LogUtils.getLogger();
   /** What the made files may take up; those that weren't played for the longest time go first. */
   private static final long ROOM = 1L << 30;
   private static final Pattern TIME = Pattern.compile("time=(\\d+):(\\d+):(\\d+(?:\\.\\d+)?)");
   private static final Map<Path, Path> MADE = new ConcurrentHashMap<>();
   private static final Map<Path, Boolean> NEEDED = new ConcurrentHashMap<>();
   private static final Map<Path, Making> JOBS = new ConcurrentHashMap<>();
   private static final ArrayDeque<Making> WAITING = new ArrayDeque<>();
   /** Two, so that a song that was chosen needn't wait for one that is only made in advance. */
   private static final ExecutorService WORKERS = Executors.newFixedThreadPool(2, r -> {
      Thread t = new Thread(r, "iPod sound converter");
      t.setDaemon(true);
      t.setPriority(2);
      return t;
   });

   private SoundCache() {
   }

   static boolean needed(Path file) {
      return NEEDED.computeIfAbsent(file, SoundCache::foreign);
   }

   /** What is in the file counts more than its ending: many an .mp3 is an .m4a that was only given another name. */
   private static boolean foreign(Path file) {
      String type = MusicLibrary.ending(file);
      if (type.equals("wav")) {
         try {
            new WavAudioStream(file, 0.0).close();
            return false;
         } catch (IOException e) {
            return true;
         }
      } else if (!type.equals("mp3") && !type.equals("ogg")) {
         return true;
      }

      try (InputStream in = Files.newInputStream(file)) {
         String start = new String(in.readNBytes(40), StandardCharsets.ISO_8859_1);
         return type.equals("ogg")
            ? !(start.startsWith("OggS") && start.startsWith("vorbis", 29))
            : start.startsWith("ftyp", 4) || start.startsWith("fLaC") || start.startsWith("OggS") || start.startsWith("RIFF");
      } catch (IOException e) {
         return false;
      }
   }

   /** The folder was looked through again: a file may have become another one. */
   static void forget() {
      MADE.clear();
      NEEDED.clear();
   }

   /** What to read the sound from: the file itself, or what was made of it; null if that has still to be done. */
   @Nullable
   static Path playable(Path file) {
      if (!needed(file)) {
         return file;
      }

      Path made = MADE.get(file);
      if (made == null) {
         for (String type : List.of(".ogg", ".mp3")) {
            Path there = named(file, type);
            if (Files.isRegularFile(there)) {
               made = there;
               MADE.put(file, there);
               break;
            }
         }
      }

      return made;
   }

   /** Makes it if it has to be made. now: it was chosen, so it comes before those that are made in advance. */
   static Making request(Path file, boolean now) {
      Path there = playable(file);
      if (there != null) {
         Making done = new Making(file);
         done.state = VideoCache.State.READY;
         done.progress = 1.0F;
         done.result.complete(there);
         if (now && !there.equals(file)) {
            try {
               Files.setLastModifiedTime(there, FileTime.fromMillis(System.currentTimeMillis()));
            } catch (IOException e) {
            }
         }

         return done;
      }

      synchronized (WAITING) {
         Making job = JOBS.get(file);
         if (job == null) {
            job = new Making(file);
            JOBS.put(file, job);
            WAITING.addLast(job);
            WORKERS.execute(SoundCache::makeNext);
         }

         if (now && WAITING.remove(job)) {
            WAITING.addFirst(job);
         }

         return job;
      }
   }

   private static void makeNext() {
      Making job;
      synchronized (WAITING) {
         job = WAITING.pollFirst();
      }

      if (job != null) {
         job.state = VideoCache.State.WORKING;

         try {
            Path made = make(job);
            MADE.put(job.file, made);
            job.progress = 1.0F;
            job.state = VideoCache.State.READY;
            job.result.complete(made);
            tidy(root(), ROOM, made);
         } catch (Exception e) {
            LOG.warn("iPod: {} couldn't be made playable: {}", job.file, e.toString());
            job.error = VideoCache.Problem.of(e);
            job.state = VideoCache.State.FAILED;
            job.result.completeExceptionally(e);
         } finally {
            JOBS.remove(job.file);
         }
      }
   }

   private static Path make(Making job) throws Exception {
      long begun = System.nanoTime();
      Ffmpeg ffmpeg = Ffmpeg.find();
      if (ffmpeg == null && !VideoTool.available()) {
         throw new VideoCache.Problem("ipodmod.error.no_ffmpeg");
      }

      String type = ffmpeg == null ? "mp3" : ffmpeg.soundType();
      Path out = named(job.file, "." + type);
      Path temp = named(job.file, ".tmp." + type);
      Files.createDirectories(out.getParent());

      try {
         if (ffmpeg != null) {
            double length = MusicLibrary.durationMs(job.file) / 1000.0;
            List<String> args = new ArrayList<>(
               List.of("-hide_banner", "-y", "-i", job.file.toString(), "-map", "0:a:0", "-map_metadata", "-1", "-ac", "2", "-ar", "44100")
            );
            args.addAll(ffmpeg.sound("5"));
            args.add(temp.toString());
            int code = VideoCache.run(ffmpeg, args, line -> {
               Matcher time = TIME.matcher(line);
               if (length > 0.0 && time.find()) {
                  job.progress = (float)Math.min(0.99, VideoCache.seconds(time) / length);
               }
            });
            if (code != 0 || !Files.isRegularFile(temp) || Files.size(temp) < 64L) {
               throw new VideoCache.Problem("ipodmod.error.unreadable");
            }
         } else {
            VideoTool.run("sound", job.file, temp, part -> job.progress = (float)part);
         }

         Files.move(temp, out, StandardCopyOption.REPLACE_EXISTING);
      } finally {
         Files.deleteIfExists(temp);
      }

      LOG.info("iPod: {} made playable in {} ms", job.file.getFileName(), (System.nanoTime() - begun) / 1000000L);
      return out;
   }

   /** Deletes the oldest files in this folder of the cache until the others take up no more than room. */
   static void tidy(Path folder, long room, Path justMade) {
      try (Stream<Path> all = Files.list(folder)) {
         List<Path> files = new ArrayList<>(all.filter(p -> !p.equals(justMade) && !p.getFileName().toString().contains(".tmp.")).toList());
         files.sort(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed());
         long taken = Files.size(justMade);

         for (Path p : files) {
            taken += Files.size(p);
            if (taken > room) {
               taken -= Files.size(p);
               MADE.values().remove(p);
               Files.deleteIfExists(p);
            }
         }
      } catch (IOException e) {
         // the one that is playing can't be deleted; the next time then
      }
   }

   private static Path root() {
      return FMLPaths.GAMEDIR.get().resolve("ipod_cache").resolve("sounds");
   }

   private static Path named(Path file, String ending) {
      Path plain = VideoCache.cacheDir(root(), file);
      return plain.resolveSibling(plain.getFileName() + ending);
   }

   static final class Making extends VideoCache.Job {
      final Path file;
      final CompletableFuture<Path> result = new CompletableFuture<>();

      Making(Path file) {
         this.file = file;
      }
   }
}
