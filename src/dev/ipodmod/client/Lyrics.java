package dev.ipodmod.client;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jetbrains.annotations.Nullable;

public final class Lyrics {
   public static final Lyrics EMPTY = new Lyrics(List.of());
   private static final Pattern TAG = Pattern.compile("\\[(\\d+):(\\d+(?:[.:]\\d+)?)]");
   private static final Pattern OFFSET = Pattern.compile("(?i)\\uFEFF?\\[offset:\\s*([+-]?\\d+)\\s*]");
   private final List<Lyrics.Line> lines;

   private Lyrics(List<Lyrics.Line> lines) {
      this.lines = lines;
   }

   public List<Lyrics.Line> lines() {
      return this.lines;
   }

   public boolean isEmpty() {
      return this.lines.isEmpty();
   }

   public int indexAt(long ms) {
      int lo = 0;
      int hi = this.lines.size() - 1;
      int found = -1;

      while (lo <= hi) {
         int mid = lo + hi >>> 1;
         if (this.lines.get(mid).timeMs() <= ms) {
            found = mid;
            lo = mid + 1;
         } else {
            hi = mid - 1;
         }
      }

      return found;
   }

   public static Lyrics load(@Nullable Path file) {
      return file == null ? EMPTY : parse(readLines(file));
   }

   static Lyrics parse(List<String> raw) {
      List<Lyrics.Line> out = new ArrayList<>();
      long offset = 0L;

      for (String line : raw) {
         Matcher o = OFFSET.matcher(line.trim());
         if (o.matches()) {
            offset = Long.parseLong(o.group(1).replace("+", ""));
         }
      }

      for (String line : raw) {
         if (!line.isEmpty() && line.charAt(0) == '\ufeff') {
            line = line.substring(1);
         }

         Matcher m = TAG.matcher(line);
         List<Long> times = new ArrayList<>();

         int textStart;
         for (textStart = 0; m.find() && m.start() == textStart; textStart = m.end()) {
            long min = Long.parseLong(m.group(1));
            double sec = Double.parseDouble(m.group(2).replace(':', '.'));
            times.add(min * 60000L + Math.round(sec * 1000.0));
         }

         String text = line.substring(textStart).trim();

         for (long t : times) {
            out.add(new Lyrics.Line(Math.max(0L, t - offset), text));
         }
      }

      out.sort(Comparator.comparingLong(Lyrics.Line::timeMs));
      return out.isEmpty() ? EMPTY : new Lyrics(List.copyOf(out));
   }

   private static List<String> readLines(Path file) {
      Charset[] var1 = new Charset[]{StandardCharsets.UTF_8, Charset.forName("windows-1254")};
      int var2 = var1.length;
      int var3 = 0;

      while (var3 < var2) {
         Charset cs = var1[var3];

         try {
            return Files.readAllLines(file, cs);
         } catch (CharacterCodingException var6) {
            var3++;
         } catch (IOException e) {
            return List.of();
         }
      }

      return List.of();
   }

   public record Line(long timeMs, String text) {
   }
}
