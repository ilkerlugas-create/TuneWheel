package dev.ipodmod.client;

import com.mojang.logging.LogUtils;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;

final class VideoCache {
   private static final Logger LOG = LogUtils.getLogger();
   static final int FPS = VideoSize.FPS;
   /** Counted up when videos are prepared in another way than before, so that they are prepared anew. */
   private static final String WAY = "-2";
   /** What the prepared videos may take up, some two hours of them; those that weren't watched for the longest time go first. */
   private static final long ROOM = 8L << 30;
   /** A folder in which nothing was written for so long is not being worked on by another game either. */
   private static final long LEFT_BEHIND_MS = 3600000L;
   private static final AtomicLong NEXT_TIDY = new AtomicLong(Long.MIN_VALUE);
   static final Pattern DURATION = Pattern.compile("Duration: (\\d+):(\\d+):(\\d+(?:\\.\\d+)?)");
   private static final Pattern TIME = Pattern.compile("time=(\\d+):(\\d+):(\\d+(?:\\.\\d+)?)");
   private static final Map<Path, VideoCache.Job> JOBS = new ConcurrentHashMap<>();
   private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(var0 -> {
      Thread var1 = new Thread(var0, "iPod video converter");
      var1.setDaemon(true);
      var1.setPriority(1);
      return var1;
   });
   private static final Map<Path, Path> DIRS = new ConcurrentHashMap<>();
   private static final Map<Path, Path> SOUNDS = new ConcurrentHashMap<>();
   static final String THREADS = String.valueOf(Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 3)));

   private VideoCache() {
   }

   static Path root() {
      return FMLPaths.GAMEDIR.get().resolve("ipod_cache").resolve("videos");
   }

   static void forget() {
      DIRS.clear();
      SOUNDS.clear();
      tidySoon();
   }

   /** Looks after the prepared videos when no video is being prepared, but not all the time. */
   static void tidySoon() {
      long next = NEXT_TIDY.get();
      long now = System.nanoTime() / 1000000L;
      if ((next == Long.MIN_VALUE || now >= next) && NEXT_TIDY.compareAndSet(next, now + 60000L)) {
         WORKER.execute(VideoCache::tidy);
      }
   }

   /** Deletes what was prepared of videos that were deleted or changed, what was never finished, and the oldest if it is too much. */
   private static void tidy() {
      record Kept(Path dir, long watched, long size) {
      }

      if (!Files.isDirectory(root())) {
         return;
      }

      boolean foldersThere = Files.isDirectory(Media.VIDEOS.folder()); // it may be on a disk that isn't connected right now
      List<Kept> kept = new ArrayList<>();
      boolean changed = false;

      try (DirectoryStream<Path> dirs = Files.newDirectoryStream(root())) {
         for (Path dir : dirs) {
            if (Files.isDirectory(dir)) {
               Path done = dir.resolve("done");
               long size = 0L;
               long written = 0L;

               try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
                  for (Path file : files) {
                     size += Files.size(file);
                     written = Math.max(written, Files.getLastModifiedTime(file).toMillis());
                  }
               }

               if (!Files.isRegularFile(done)) {
                  if (System.currentTimeMillis() - Math.max(written, Files.getLastModifiedTime(dir).toMillis()) > LEFT_BEHIND_MS) {
                     changed |= delete(dir);
                  }
               } else if (foldersThere && !preparedFrom(dir, Files.readString(done))) {
                  changed |= delete(dir);
               } else {
                  kept.add(new Kept(dir, Files.getLastModifiedTime(done).toMillis(), size));
               }
            }
         }
      } catch (IOException | DirectoryIteratorException e) {
         LOG.warn("iPod: the prepared videos can't be looked through: {}", e.toString());
      }

      kept.sort(Comparator.comparingLong(Kept::watched).reversed());
      long taken = 0L;

      for (Kept k : kept) {
         taken += k.size;
         if (taken > ROOM && k != kept.get(0) && delete(k.dir)) {
            taken -= k.size;
            changed = true;
         }
      }

      if (changed) {
         Minecraft.m_91087_().execute(() -> {
            if (IpodPlayer.source() == Media.VIDEOS) {
               IpodPlayer.refresh();
            }
         });
      }
   }

   /** Whether the video is still there, unchanged. */
   private static boolean preparedFrom(Path dir, String video) {
      try {
         Path file = Path.of(video.trim());
         return Files.isRegularFile(file) && dirOf(file).getFileName().equals(dir.getFileName());
      } catch (InvalidPathException e) {
         return false;
      }
   }

   private static boolean delete(Path dir) {
      if (IpodPlayer.playsFrom(dir)) {
         return false;
      }

      try {
         Files.deleteIfExists(dir.resolve("done")); // first of all: from now on it isn't ready any more
         SOUNDS.values().removeIf(sound -> sound.startsWith(dir));

         try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
            for (Path file : files) {
               Files.delete(file);
            }
         }

         Files.delete(dir);
         LOG.info("iPod: the prepared video {} isn't needed any more", dir.getFileName());
         return true;
      } catch (IOException e) {
         LOG.warn("iPod: the prepared video {} can't be deleted yet: {}", dir.getFileName(), e.toString());
         return false;
      }
   }

   /** The video begins to play, so it is among the last ones that would have to go. */
   static void watched(Path video) {
      try {
         Files.setLastModifiedTime(dir(video).resolve("done"), FileTime.fromMillis(System.currentTimeMillis()));
      } catch (IOException e) {
      }
   }

   static Path dir(Path var0) {
      return DIRS.computeIfAbsent(var0, VideoCache::dirOf);
   }

   private static Path dirOf(Path var0) {
      Path dir = cacheDir(root(), var0);
      return dir.resolveSibling(dir.getFileName() + WAY);
   }

   static Path cacheDir(Path var0, Path var1) {
      String var2 = var1.toAbsolutePath().normalize().toString();

      try {
         var2 = var2 + "|" + Files.size(var1) + "|" + Files.getLastModifiedTime(var1).toMillis();
         byte[] var3 = MessageDigest.getInstance("SHA-1").digest(var2.getBytes(StandardCharsets.UTF_8));
         StringBuilder var4 = new StringBuilder();

         for (int var5 = 0; var5 < 10; var5++) {
            var4.append(String.format(Locale.ROOT, "%02x", var3[var5]));
         }

         return var0.resolve(var4.toString());
      } catch (Exception var6) {
         return var0.resolve(Integer.toHexString(var2.hashCode()));
      }
   }

   /** The sound of a video: an ogg or an mp3, depending on what made it. */
   static Path audio(Path video) {
      Path known = SOUNDS.get(video);
      if (known != null) {
         return known;
      }

      boolean ready = ready(video);
      Path ogg = dir(video).resolve("audio.ogg");
      Path mp3 = ogg.resolveSibling("audio.mp3");
      Path sound = !Files.isRegularFile(ogg) && Files.isRegularFile(mp3) ? mp3 : ogg;
      if (ready) {
         SOUNDS.put(video, sound);
      }

      return sound;
   }

   static Path frames(Path var0) {
      return var0.resolveSibling("frames.ipv");
   }

   static boolean ready(Path var0) {
      return Files.isRegularFile(dir(var0).resolve("done"));
   }

   static List<MusicLibrary.Track> readyTracks() {
      ArrayList var0 = new ArrayList();

      for (MusicLibrary.Track var2 : Media.VIDEOS.scan()) {
         if (ready(var2.audio())) {
            Path var3 = dir(var2.audio());
            Path var4 = var3.resolve("thumb.png");
            var0.add(new MusicLibrary.Track(var2.title(), var2.artist(), audio(var2.audio()), null, Files.isRegularFile(var4) ? var4 : null));
         }
      }

      return List.copyOf(var0);
   }

   static VideoCache.Job request(Path var0) {
      if (ready(var0)) {
         VideoCache.Job var3 = new VideoCache.Job();
         var3.state = VideoCache.State.READY;
         var3.progress = 1.0F;
         return var3;
      }

      VideoCache.Job var1 = JOBS.get(var0);
      if (var1 != null && var1.state != VideoCache.State.FAILED) {
         return var1;
      }

      VideoCache.Job var2 = new VideoCache.Job();
      JOBS.put(var0, var2);
      WORKER.execute(() -> convert(var0, var2));
      return var2;
   }

   private static void convert(Path var0, VideoCache.Job var1) {
      var1.state = VideoCache.State.WORKING;
      Path var2 = dir(var0);

      try {
         Ffmpeg var3 = Ffmpeg.find();
         Files.createDirectories(var2);
         if (var3 != null) {
            withFfmpeg(var3, var0, var2, var1);
         } else if (VideoTool.available()) {
            VideoTool.run("video", var0, var2, part -> var1.progress = (float)part);
            Files.move(var2.resolve("audio.tmp.mp3"), var2.resolve("audio.mp3"), StandardCopyOption.REPLACE_EXISTING);
         } else {
            throw new VideoCache.Problem("ipodmod.error.no_ffmpeg");
         }

         Files.writeString(var2.resolve("done"), var0.toString());
         var1.progress = 1.0F;
         var1.state = VideoCache.State.READY;
         JOBS.remove(var0, var1); // the file "done" says it from now on, for as long as it is there
         WORKER.execute(VideoCache::tidy);
      } catch (Exception var9) {
         LOG.warn("iPod video conversion failed: {}", var0, var9);
         var1.error = VideoCache.Problem.of(var9);
         var1.state = VideoCache.State.FAILED;
      }
   }

   private static void withFfmpeg(Ffmpeg var3, Path var0, Path var2, VideoCache.Job var1) throws Exception {
      double[] var4 = new double[]{0.0};
      Path var5 = var2.resolve("audio.tmp." + var3.soundType());
      ArrayList<String> sound = new ArrayList<>(List.of("-hide_banner", "-y", "-i", var0.toString(), "-vn", "-ac", "2", "-ar", "44100"));
      sound.addAll(var3.sound("4"));
      sound.add(var5.toString());
      int var6 = run(
         var3,
         sound,
         var2x -> {
            Matcher var3x = DURATION.matcher(var2x);
            if (var3x.find() && var4[0] == 0.0) {
               var4[0] = seconds(var3x);
            }

            Matcher var4x = TIME.matcher(var2x);
            if (var4x.find() && var4[0] > 0.0) {
               var1.progress = (float)Math.min(0.15, 0.15 * seconds(var4x) / var4[0]);
            }
         }
      );
      if (var6 != 0 || !Files.isRegularFile(var5) || Files.size(var5) < 64L) {
         if (var4[0] <= 0.0) {
            throw new VideoCache.Problem("ipodmod.error.unreadable");
         }

         ArrayList<String> silence = new ArrayList<>(
            List.of("-hide_banner", "-y", "-f", "lavfi", "-i", "anullsrc=r=44100:cl=stereo", "-t", String.format(Locale.ROOT, "%.3f", var4[0]))
         );
         silence.addAll(var3.sound("1"));
         silence.add(var5.toString());
         var6 = run(var3, silence, var0x -> {});
         if (var6 != 0) {
            throw new VideoCache.Problem("ipodmod.error.sound");
         }
      }

      var1.progress = 0.15F;
      Path var7 = var2.resolve("thumb.png");
      String var8 = "scale=240:240:force_original_aspect_ratio=increase,crop=240:240";
      if (run(var3, List.of("-hide_banner", "-y", "-ss", "1", "-i", var0.toString(), "-frames:v", "1", "-vf", var8, var7.toString()), var0x -> {})
            != 0
         || !Files.isRegularFile(var7)) {
         run(var3, List.of("-hide_banner", "-y", "-i", var0.toString(), "-frames:v", "1", "-vf", var8, var7.toString()), var0x -> {});
      }

      var1.progress = 0.2F;
      writeFrames(var3, var0, var2, var4[0], var1);
      Files.move(var5, var2.resolve("audio." + var3.soundType()), StandardCopyOption.REPLACE_EXISTING);
   }

   private static void writeFrames(Ffmpeg var0, Path var1, Path var2, double var3, VideoCache.Job var5) throws Exception {
      writeIpv(
         var0,
         List.of(
            "-hide_banner",
            "-y",
            "-threads",
            THREADS,
            "-i",
            var1.toString(),
            "-an",
            "-vf",
            VideoSize.filter(var3, var2.toFile().getUsableSpace()),
            "-threads",
            THREADS,
            "-c:v",
            "mjpeg",
            "-q:v",
            "5",
            "-f",
            "image2pipe",
            "-"
         ),
         var2.resolve("frames.ipv"),
         FPS,
         var3,
         var1x -> var5.progress = (float)(0.2 + 0.8 * var1x)
      );
   }

   static void writeIpv(Ffmpeg ffmpeg, List<String> var0, Path var1, int var2, double var3, DoubleConsumer var5) throws Exception {
      Path var6 = var1.resolveSibling(var1.getFileName() + ".data.tmp");
      ArrayList<Integer> var7 = new ArrayList<>();
      int[] var8 = new int[]{0, 0};
      Process var9 = ffmpeg.process(var0).start();
      LowPriority.lower(var9);
      var9.getOutputStream().close();
      Thread var10 = new Thread(() -> {
         String var5x;
         try (BufferedReader var4 = new BufferedReader(new InputStreamReader(var9.getErrorStream(), StandardCharsets.UTF_8))) {
            while ((var5x = readLine(var4)) != null) {
               Matcher var6x = TIME.matcher(var5x);
               if (var6x.find() && var3 > 0.0) {
                  var5.accept(Math.min(1.0, seconds(var6x) / var3));
               }
            }
         } catch (IOException var9x) {
         }
      }, "iPod video converter log");
      var10.setDaemon(true);
      var10.start();

      try (
         InputStream var11 = var9.getInputStream();
         OutputStream var12 = Files.newOutputStream(var6);
      ) {
         ByteArrayOutputStream var13 = new ByteArrayOutputStream(65536);
         byte[] var14 = new byte[131072];
         boolean var15 = false;

         int var16;
         while ((var16 = var11.read(var14)) > 0) {
            int var17 = 0;

            for (int var18 = 0; var18 < var16; var18++) {
               boolean var19 = var14[var18] == -39 && (var18 > 0 ? var14[var18 - 1] == -1 : var15);
               if (var19 && var13.size() + (var18 + 1 - var17) > 4) {
                  var13.write(var14, var17, var18 + 1 - var17);
                  var17 = var18 + 1;
                  byte[] var20 = var13.toByteArray();
                  if (var8[0] == 0) {
                     size(var20, var8);
                  }

                  var12.write(var20);
                  var7.add(var20.length);
                  var13.reset();
               }
            }

            var13.write(var14, var17, var16 - var17);
            var15 = var14[var16 - 1] == -1 && var17 < var16;
         }
      }

      int var27 = var9.waitFor();
      var10.join(2000L);
      if (var27 == 0 && !var7.isEmpty() && var8[0] > 0) {
         try (DataOutputStream var28 = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(var1), 65536))) {
            var28.writeInt(1230001713);
            var28.writeInt(var7.size());
            var28.writeInt(var8[0]);
            var28.writeInt(var8[1]);
            var28.writeInt(var2 * 1000);

            for (int var30 : var7) {
               var28.writeInt(var30);
            }

            Files.copy(var6, var28);
         }

         Files.deleteIfExists(var6);
      } else {
         Files.deleteIfExists(var6);
         throw new VideoCache.Problem("ipodmod.error.picture", var27);
      }
   }

   private static void size(byte[] var0, int[] var1) {
      ByteBuffer var2 = MemoryUtil.memAlloc(var0.length);

      try (MemoryStack var3 = MemoryStack.stackPush()) {
         var2.put(var0).flip();
         IntBuffer var4 = var3.mallocInt(1);
         IntBuffer var5 = var3.mallocInt(1);
         IntBuffer var6 = var3.mallocInt(1);
         if (STBImage.stbi_info_from_memory(var2, var4, var5, var6)) {
            var1[0] = var4.get(0);
            var1[1] = var5.get(0);
         }
      } finally {
         MemoryUtil.memFree(var2);
      }
   }

   static double seconds(Matcher var0) {
      return Integer.parseInt(var0.group(1)) * 3600.0 + Integer.parseInt(var0.group(2)) * 60.0 + Double.parseDouble(var0.group(3));
   }

   @Nullable
   private static String readLine(BufferedReader var0) throws IOException {
      StringBuilder var1 = new StringBuilder();

      int var2;
      while ((var2 = var0.read()) >= 0) {
         if (var2 != 13 && var2 != 10) {
            var1.append((char)var2);
         } else if (var1.length() > 0) {
            return var1.toString();
         }
      }

      return var1.length() > 0 ? var1.toString() : null;
   }

   static int run(Ffmpeg ffmpeg, List<String> var0, Consumer<String> var1) throws Exception {
      ArrayList<String> var2 = new ArrayList<>(List.of("-threads", THREADS));
      var2.addAll(var0);
      Process var3 = ffmpeg.process(var2).redirectErrorStream(true).start();
      LowPriority.lower(var3);
      var3.getOutputStream().close();

      String var5;
      try (BufferedReader var4 = new BufferedReader(new InputStreamReader(var3.getInputStream(), StandardCharsets.UTF_8))) {
         while ((var5 = readLine(var4)) != null) {
            var1.accept(var5);
         }
      }

      return var3.waitFor();
   }

   static class Job {
      volatile VideoCache.State state = VideoCache.State.WAITING;
      volatile float progress;
      @Nullable
      volatile Component error;
   }

   /** Something the player is told about; the text comes from the language files, so it follows the game's language. */
   static final class Problem extends IOException {
      private final Component text;

      Problem(String key, Object... args) {
         super(args.length == 0 ? key : key + " " + Arrays.toString(args));
         this.text = Component.m_237110_(key, args);
      }

      @Nullable
      static Component of(Exception e) {
         if (e instanceof VideoCache.Problem problem) {
            return problem.text;
         }

         return e.getMessage() == null ? null : Component.m_237113_(e.getMessage());
      }
   }

   enum State {
      WAITING,
      WORKING,
      READY,
      FAILED;
   }
}
