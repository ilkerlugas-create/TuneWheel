package dev.ipodmod.client;

import com.mojang.logging.LogUtils;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * An ffmpeg that runs on this computer: the player's own if there is one, otherwise the one that {@link BundledFfmpeg} has.
 */
final class Ffmpeg {
   private static final Logger LOG = LogUtils.getLogger();
   /** The player's own ones that were tried; null for one that doesn't run or can't do what is needed here. */
   private static final Map<Path, Ffmpeg> TRIED = new HashMap<>();
   private final Path program;
   /** Whether it can make good ogg files; if not, it makes mp3 files. */
   private final boolean ogg;

   private Ffmpeg(Path program, boolean ogg) {
      this.program = program;
      this.ogg = ogg;
   }

   @Nullable
   static synchronized Ffmpeg find() {
      for (Path program : installed()) {
         if (Files.isRegularFile(program)) {
            if (!TRIED.containsKey(program)) {
               TRIED.put(program, check(program));
            }

            Ffmpeg own = TRIED.get(program);
            if (own != null) {
               return own;
            }
         }
      }

      return BundledFfmpeg.find();
   }

   Path program() {
      return this.program;
   }

   ProcessBuilder process(List<String> args) {
      return process(this.program, args);
   }

   private static ProcessBuilder process(Path program, List<String> args) {
      List<String> command = new ArrayList<>();
      command.add(program.toString());
      command.addAll(args);
      ProcessBuilder process = new ProcessBuilder(command);
      BundledFfmpeg.prepare(program, process);
      return process;
   }

   /** The ending of the sound files that it makes. */
   String soundType() {
      return this.ogg ? "ogg" : "mp3";
   }

   /** How to write a sound file. */
   List<String> sound(String oggQuality) {
      // the mp3 is a plain one for Mp3AudioStream; the encoder puts 1105 empty samples in front, so as many are left out
      return this.ogg
         ? List.of("-c:a", "libvorbis", "-q:a", oggQuality)
         : List.of(
            "-af", "aresample=44100,atrim=start_sample=1105", "-c:a", "libmp3lame", "-b:a", "192k", "-write_xing", "0", "-id3v2_version", "0"
         );
   }

   @Nullable
   static Ffmpeg check(Path program) {
      StringBuilder said = new StringBuilder();

      try {
         Process process = process(program, List.of("-hide_banner", "-encoders")).redirectErrorStream(true).start();
         process.getOutputStream().close();
         CompletableFuture.delayedExecutor(60L, TimeUnit.SECONDS).execute(process::destroyForcibly);

         try (BufferedReader output = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            for (String line; (line = output.readLine()) != null; ) {
               said.append(line).append('\n');
            }
         }

         int code = process.waitFor();
         boolean ogg = said.indexOf(" libvorbis ") >= 0;
         if (code == 0 && said.indexOf(" mjpeg ") >= 0 && (ogg || said.indexOf(" libmp3lame ") >= 0)) {
            LOG.info("iPod: videos are prepared with {}", program);
            return new Ffmpeg(program, ogg);
         }

         LOG.warn("iPod: {} can't be used ({}): {}", program, code, said.substring(0, Math.min(1000, said.length())).trim());
      } catch (IOException e) {
         LOG.warn("iPod: {} can't be used: {}", program, e.toString());
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }

      return null;
   }

   /** Where the player may have put one. */
   private static List<Path> installed() {
      List<Path> places = new ArrayList<>();
      Path tools = FMLPaths.GAMEDIR.get().resolve("ipod_tools");
      places.add(tools.resolve("ffmpeg.exe"));
      places.add(tools.resolve("ffmpeg"));
      String path = System.getenv("PATH");
      if (path != null) {
         for (String part : path.split(File.pathSeparator)) {
            if (!part.isBlank()) {
               places.add(Path.of(part.trim(), "ffmpeg.exe"));
               places.add(Path.of(part.trim(), "ffmpeg"));
            }
         }
      }

      // a game that was started from the desktop of a Mac doesn't have these in its PATH
      if (File.separatorChar == '/') {
         for (String folder : List.of("/opt/homebrew/bin", "/usr/local/bin", "/usr/bin")) {
            places.add(Path.of(folder, "ffmpeg"));
         }
      }

      String local = System.getenv("LOCALAPPDATA");
      if (local != null) {
         Path winget = Path.of(local, "Microsoft", "WinGet");
         places.add(winget.resolve("Links").resolve("ffmpeg.exe"));
         Path packages = winget.resolve("Packages");
         if (Files.isDirectory(packages)) {
            try (DirectoryStream<Path> found = Files.newDirectoryStream(packages, "*FFmpeg*")) {
               for (Path one : found) {
                  try (DirectoryStream<Path> versions = Files.newDirectoryStream(one)) {
                     for (Path version : versions) {
                        places.add(version.resolve("bin").resolve("ffmpeg.exe"));
                     }
                  }
               }
            } catch (IOException e) {
            }
         }
      }

      return places;
   }
}
