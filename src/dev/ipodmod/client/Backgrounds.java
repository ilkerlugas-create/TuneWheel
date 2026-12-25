package dev.ipodmod.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

final class Backgrounds {
   private static final Logger LOG = LogUtils.getLogger();
   private static final int FPS = 24;
   private static final int WIDTH = 640;
   private static final int HEIGHT = 466;
   private static final double MAX_SECONDS = 30.0;
   static final List<Backgrounds.BuiltIn> BUILT_IN = List.of(
      new Backgrounds.BuiltIn(
         "pink_flowers", "ipodmod.ui.background_flowers", new ResourceLocation("ipodmod", "video/backgrounds/pink_flowers.ipv"), "Pembe Çiçekler.mp4"
      ),
      new Backgrounds.BuiltIn("sunflower", "ipodmod.ui.background_sunflower", new ResourceLocation("ipodmod", "video/backgrounds/sunflower.ipv"), null)
   );
   private static final String BUILT_IN_KEY = "builtin:";
   private static final Map<Path, VideoCache.Job> JOBS = new ConcurrentHashMap<>();
   private static final Map<Path, Path> DIRS = new ConcurrentHashMap<>();
   private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(var0 -> {
      Thread var1 = new Thread(var0, "iPod background converter");
      var1.setDaemon(true);
      var1.setPriority(1);
      return var1;
   });
   private static boolean loaded;
   private static final Map<UUID, String> CHOSEN = new HashMap<>();
   private static final Map<UUID, Backgrounds.Resolved> RESOLVED = new HashMap<>();
   private static volatile int version;
   private static List<Path> listed = List.of();
   private static long listedAt;

   private Backgrounds() {
   }

   static Path folder() {
      return FMLPaths.GAMEDIR.get().resolve("ipod_backgrounds");
   }

   private static Path root() {
      return FMLPaths.GAMEDIR.get().resolve("ipod_cache").resolve("backgrounds");
   }

   private static Path config() {
      return FMLPaths.CONFIGDIR.get().resolve("ipodmod-backgrounds.json");
   }

   static int version() {
      return version;
   }

   static List<Path> list() {
      long var0 = System.nanoTime();
      if (var0 - listedAt < 1000000000L && listedAt != 0L) {
         return listed;
      }

      listedAt = var0;
      DIRS.clear();
      Path var2 = folder();

      try {
         Files.createDirectories(var2);
      } catch (IOException var8) {
      }

      List var3;
      try (Stream<Path> var4 = Files.list(var2)) {
         var3 = var4.filter(var0x -> Files.isRegularFile(var0x) && Media.VIDEOS.accepts(var0x))
            .sorted(Comparator.comparing(var0x -> var0x.getFileName().toString().toLowerCase(Locale.ROOT)))
            .toList();
      } catch (IOException var10) {
         var3 = List.of();
      }

      if (!var3.equals(listed)) {
         listed = var3;
         version++;
      }

      return listed;
   }

   static String name(Path var0) {
      String var1 = var0.getFileName().toString();
      int var2 = var1.lastIndexOf(46);
      return var2 > 0 ? var1.substring(0, var2) : var1;
   }

   static String key(Backgrounds.BuiltIn var0) {
      return "builtin:" + var0.id();
   }

   static String key(Path var0) {
      return var0.getFileName().toString();
   }

   @Nullable
   private static Backgrounds.BuiltIn builtIn(String var0) {
      for (Backgrounds.BuiltIn var2 : BUILT_IN) {
         if (key(var2).equals(var0)) {
            return var2;
         }
      }

      return null;
   }

   static boolean chosenFor(UUID id) {
      return chosenKey(id) != null;
   }

   @Nullable
   static String chosenKey() {
      return chosenKey(Ipods.viewing());
   }

   @Nullable
   private static String chosenKey(UUID var0) {
      load();
      String var1 = CHOSEN.get(var0);
      if (var1 == null) {
         return null;
      } else if (var1.startsWith("builtin:")) {
         return builtIn(var1) != null ? var1 : null;
      } else {
         return Files.isRegularFile(folder().resolve(var1)) ? var1 : null;
      }
   }

   static void choose(@Nullable String var0) {
      load();
      UUID var1 = Ipods.viewing();
      if (var0 == null) {
         CHOSEN.remove(var1);
      } else {
         CHOSEN.put(var1, var0);
      }

      save();
      if (var0 != null && !var0.startsWith("builtin:")) {
         request(folder().resolve(var0));
      }

      version++;
   }

   @Nullable
   static Backgrounds.Source clipFor(UUID var0) {
      int var1 = version;
      Backgrounds.Resolved var2 = RESOLVED.get(var0);
      if (var2 != null && var2.version() == var1) {
         return var2.clip();
      }

      Backgrounds.Source var3 = clip(var0);
      RESOLVED.put(var0, new Backgrounds.Resolved(var1, var3));
      return var3;
   }

   @Nullable
   private static Backgrounds.Source clip(UUID var0) {
      String var1 = chosenKey(var0);
      if (var1 == null) {
         return null;
      }

      Backgrounds.BuiltIn var2 = builtIn(var1);
      if (var2 != null) {
         return new Backgrounds.Source(null, var2.clip());
      }

      Path var3 = folder().resolve(var1);
      if (ready(var3)) {
         return new Backgrounds.Source(ipv(var3), null);
      }

      if (!JOBS.containsKey(var3)) {
         request(var3);
      }

      return null;
   }

   private static Path ipv(Path var0) {
      return DIRS.computeIfAbsent(var0, var0x -> VideoCache.cacheDir(root(), var0x)).resolve("loop.ipv");
   }

   static boolean ready(Path var0) {
      return Files.isRegularFile(ipv(var0).resolveSibling("done"));
   }

   @Nullable
   static VideoCache.Job job(Path var0) {
      if (ready(var0)) {
         VideoCache.Job var1 = new VideoCache.Job();
         var1.state = VideoCache.State.READY;
         var1.progress = 1.0F;
         return var1;
      } else {
         return JOBS.get(var0);
      }
   }

   static VideoCache.Job request(Path var0) {
      VideoCache.Job var1 = job(var0);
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

      try {
         Ffmpeg var2 = Ffmpeg.find();
         Path var3 = ipv(var0);
         Path var4 = var3.getParent();
         Files.createDirectories(var4);
         if (var2 != null) {
            withFfmpeg(var2, var0, var3, var1);
         } else if (VideoTool.available()) {
            VideoTool.run("loop", var0, var3, part -> var1.progress = (float)part);
         } else {
            throw new VideoCache.Problem("ipodmod.error.no_ffmpeg");
         }

         Files.writeString(var4.resolve("done"), var0.toString());
         var1.progress = 1.0F;
         var1.state = VideoCache.State.READY;
      } catch (Exception var12) {
         LOG.warn("iPod background conversion failed: {}", var0, var12);
         var1.error = VideoCache.Problem.of(var12);
         var1.state = VideoCache.State.FAILED;
      }

      version++;
   }

   private static void withFfmpeg(Ffmpeg var2, Path var0, Path var3, VideoCache.Job var1) throws Exception {
      double[] var5 = new double[]{0.0};
      VideoCache.run(var2, List.of("-hide_banner", "-i", var0.toString()), var1x -> {
         Matcher var2x = VideoCache.DURATION.matcher(var1x);
         if (var2x.find() && var5[0] == 0.0) {
            var5[0] = VideoCache.seconds(var2x);
         }
      });
      if (var5[0] <= 0.0) {
         throw new VideoCache.Problem("ipodmod.error.unreadable");
      }

      double var6 = Math.min(var5[0], 30.0);
      double var8 = var6 >= 2.0 ? Math.min(1.0, var6 * 0.15) : 0.0;
      String var10 = "fps=24,scale=640:466:force_original_aspect_ratio=increase,crop=640:466,setsar=1";
      String var11 = var8 > 0.0
         ? String.format(
            Locale.ROOT,
            "[0:v]%s,split[a][b];[a]trim=start=%.3f,setpts=PTS-STARTPTS[m];[b]trim=end=%.3f,setpts=PTS-STARTPTS[h];[m][h]xfade=transition=fade:duration=%.3f:offset=%.3f",
            var10,
            var8,
            var8,
            var8,
            var6 - 2.0 * var8
         )
         : "[0:v]" + var10;
      VideoCache.writeIpv(
         var2,
         List.of(
            "-hide_banner",
            "-y",
            "-threads",
            VideoCache.THREADS,
            "-t",
            String.format(Locale.ROOT, "%.3f", var6),
            "-i",
            var0.toString(),
            "-an",
            "-filter_complex",
            var11,
            "-threads",
            VideoCache.THREADS,
            "-c:v",
            "mjpeg",
            "-q:v",
            "4",
            "-f",
            "image2pipe",
            "-"
         ),
         var3,
         24,
         var6 - var8,
         var1x -> var1.progress = (float)var1x
      );
   }

   private static void load() {
      if (!loaded) {
         loaded = true;
         Path var0 = config();
         if (Files.isRegularFile(var0)) {
            try {
               JsonObject var1 = JsonParser.parseString(Files.readString(var0, StandardCharsets.UTF_8)).getAsJsonObject();

               for (String var3 : var1.keySet()) {
                  String var4 = var1.get(var3).getAsString();

                  for (Backgrounds.BuiltIn var6 : BUILT_IN) {
                     if (var4.equals(var6.oldFile()) && !Files.isRegularFile(folder().resolve(var4))) {
                        var4 = key(var6);
                     }
                  }

                  CHOSEN.put(UUID.fromString(var3), var4);
               }
            } catch (IOException | RuntimeException var7) {
               LOG.warn("iPod: couldn't read the backgrounds: {}", var7.toString());
            }
         }
      }
   }

   private static void save() {
      JsonObject var0 = new JsonObject();

      for (Entry var2 : CHOSEN.entrySet()) {
         if (!((UUID)var2.getKey()).equals(Ipods.NONE)) {
            var0.addProperty(((UUID)var2.getKey()).toString(), (String)var2.getValue());
         }
      }

      try {
         Files.writeString(config(), var0.toString(), StandardCharsets.UTF_8);
      } catch (IOException var3) {
         LOG.warn("iPod: couldn't save the backgrounds: {}", var3.toString());
      }
   }

   record BuiltIn(String id, String nameKey, ResourceLocation clip, @Nullable String oldFile) {
   }

   private record Resolved(int version, @Nullable Backgrounds.Source clip) {
   }

   record Source(@Nullable Path file, @Nullable ResourceLocation resource) {
      String key() {
         return this.file != null ? "file:" + this.file : "res:" + this.resource;
      }
   }
}
