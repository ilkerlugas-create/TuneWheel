package dev.ipodmod.client;

import com.mojang.logging.LogUtils;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.WString;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Prepares videos where no ffmpeg runs with what Windows brings along. {@link WinVideo} does the work in a process of its own,
 * run by the game's Java: it can be slowed down on its own, and a broken video can't take the game with it. It runs straight
 * from the mod's own file and the game's jna, nothing is copied or taken out for it.
 */
final class VideoTool {
   private static final Logger LOG = LogUtils.getLogger();
   private static final Pattern JNA = Pattern.compile("jna-\\d[^/\\\\]*\\.jar");
   private static final Pattern JAR_IN_URL = Pattern.compile("^[a-z:]+/+(.*?\\.jar)");

   private VideoTool() {
   }

   static boolean available() {
      return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win") && System.getProperty("os.arch", "").contains("64");
   }

   /** Task "video" makes audio.tmp.mp3, thumb.png and frames.ipv in the given folder, tasks "loop", "sound" and "picture" the given file. */
   static void run(String task, Path video, Path to, DoubleConsumer progress) throws Exception {
      Process process = outside(WinVideo.class, "-Xmx256m").redirectErrorStream(true).start();
      LowPriority.lower(process);

      try (var input = process.outputWriter(StandardCharsets.UTF_8)) {
         input.write(String.join("\n", task, VideoCache.THREADS, video.toAbsolutePath().toString(), to.toAbsolutePath().toString(), ""));
      }

      StringBuilder said = new StringBuilder();

      try (BufferedReader output = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
         for (String line; (line = output.readLine()) != null; ) {
            if (line.startsWith("P ")) {
               progress.accept(Double.parseDouble(line.substring(2)));
            } else if (said.length() < 4000) {
               said.append(line).append('\n');
            }
         }
      }

      int code = process.waitFor();
      if (code != 0) {
         LOG.warn("iPod: Windows couldn't prepare {} ({}): {}", video, code, said.toString().trim());
         throw code == WinVideo.CANT_OPEN || code == WinVideo.NO_MEDIA_FOUNDATION
            ? new VideoCache.Problem("ipodmod.error.needs_ffmpeg")
            : new VideoCache.Problem("ipodmod.error.windows", code);
      }
   }

   /** One of the mod's programs that run next to the game, with the game's Java. */
   static ProcessBuilder outside(Class<?> program, String memory) throws IOException {
      // Java loses letters that the system's old code page doesn't know from its command line, so nothing but plain names
      // is on it: the tool is started from inside the mod's folder and gets the paths of the videos through its input
      Path mod = ModList.get().getModFileById("ipodmod").getFile().getFilePath().toAbsolutePath();
      Path jna = jna();
      if (!Files.isRegularFile(mod) || jna == null) {
         throw new IOException("not found: " + (jna == null ? "jna" : mod));
      }

      Path folder = mod.getParent();
      return new ProcessBuilder(
            java(), memory, "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Djava.awt.headless=true", "-cp", name(folder, mod) + File.pathSeparator + name(folder, jna.toAbsolutePath()), program.getName()
         )
         .directory(folder.toFile());
   }

   private static String java() {
      String running = ProcessHandle.current().info().command().orElse("");
      String name = running.substring(Math.max(running.lastIndexOf('\\'), running.lastIndexOf('/')) + 1).toLowerCase(Locale.ROOT);
      return name.equals("java.exe") || name.equals("javaw.exe") ? running : Path.of(System.getProperty("java.home"), "bin", "java.exe").toString();
   }

   /** A file's name for the command line, seen from the given folder and made of plain letters only. */
   private static String name(Path folder, Path file) throws IOException {
      if (plain(file.toString())) {
         return file.toString();
      }

      if (folder.getRoot().equals(file.getRoot())) {
         String way = folder.relativize(file).toString();
         if (plain(way)) {
            return way;
         }
      }

      // the old names that Windows keeps for such files, like C:/Users/KULLAN~1
      char[] old = new char[1024];
      int length = NativeLibrary.getInstance("kernel32").getFunction("GetShortPathNameW").invokeInt(new Object[]{new WString(file.toString()), old, old.length});
      if (length > 0 && length < old.length && plain(new String(old, 0, length))) {
         return new String(old, 0, length);
      }

      throw new IOException("can't be put on a command line: " + file);
   }

   private static boolean plain(String name) {
      return name.chars().allMatch(c -> c >= ' ' && c < 127 && c != ';');
   }

   @Nullable
   private static Path jna() {
      for (String property : List.of("java.class.path", "legacyClassPath")) {
         for (String entry : System.getProperty(property, "").split(File.pathSeparator)) {
            if (JNA.matcher(entry.substring(Math.max(entry.lastIndexOf('/'), entry.lastIndexOf('\\')) + 1)).matches() && Files.isRegularFile(Path.of(entry))) {
               return Path.of(entry);
            }
         }
      }

      // otherwise where the class itself came from, such as union:/C:/.../jna-5.12.1.jar%2371!/com/sun/jna/Native.class
      Matcher url = JAR_IN_URL.matcher(String.valueOf(Native.class.getResource("Native.class")));
      if (url.find()) {
         Path file = Path.of(URLDecoder.decode(url.group(1).replace("+", "%2B"), StandardCharsets.UTF_8));
         return Files.isRegularFile(file) ? file : null;
      }

      return null;
   }
}
