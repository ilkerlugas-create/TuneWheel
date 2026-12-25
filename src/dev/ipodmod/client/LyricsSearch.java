package dev.ipodmod.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jetbrains.annotations.Nullable;

final class LyricsSearch {
   static final String SITE = "https://lrclib.net";
   private static final Pattern BRACKETS = Pattern.compile("\\s*[(\\[{【][^)\\]}】]*[)\\]}】]");
   private static final Pattern FEAT = Pattern.compile("(?i)\\s+(?:ft\\.?|feat\\.?|featuring)\\s+.*$");
   private static final Pattern ALTERED = Pattern.compile("(?i)\\b(?:sped\\s*up|speed\\s*up|slowed(?:\\s*down)?|nightcore|daycore|reverb)\\b");
   private static final Pattern NOISE = Pattern.compile(
      "(?i)\\b(?:official\\s+(?:music\\s+|hd\\s+)?(?:video|audio)|lyric\\s+video|lyrics|visuali[sz]er|hd|hq|4k)\\b"
   );
   private static final Pattern SPLIT_ARTISTS = Pattern.compile("(?i)\\s*(?:,|&|\\+|/|\\s+x\\s+|\\s+and\\s+|\\s+vs\\.?\\s+)\\s*");
   /** " - Remastered 2011", as Spotify writes it behind a title. */
   private static final Pattern EDITION = Pattern.compile(
      "(?i)\\s+[-–—]\\s+[^-–—]*\\b(?:re-?master(?:ed)?|version|edit|mix|mono|stereo|live|acoustic|bonus\\s+track|deluxe|soundtrack|from)\\b.*$"
   );
   /** How many seconds a song may be longer or shorter than the one that was found, if it has to be the same one. */
   private static final double SAME_LENGTH = 3.0;
   private static final Pattern TAG = Pattern.compile("\\[(\\d+):(\\d+(?:[.:]\\d+)?)]");

   private LyricsSearch() {
   }

   static LyricsSearch.Query query(String artist, String title) {
      String rawTitle = title.replace('_', ' ');
      boolean altered = ALTERED.matcher(rawTitle).find() || ALTERED.matcher(artist).find();
      String t = clean(rawTitle);
      if (t.isEmpty()) {
         t = rawTitle.trim();
      }

      String a = clean(artist.replace('_', ' '));
      String first = SPLIT_ARTISTS.split(a, 2)[0].trim();
      String all = (rawTitle + " " + artist).toLowerCase(Locale.ROOT);
      int speed = all.matches("(?s).*\\b(sped\\s*up|speed\\s*up|nightcore).*") ? 1 : (all.matches("(?s).*\\b(slowed|daycore).*") ? -1 : 0);
      return new LyricsSearch.Query(a, t, first, altered, speed);
   }

   /** For a song whose name, artist and length are known for certain. */
   static LyricsSearch.Query exactly(String artist, String title) {
      String short_ = EDITION.matcher(title).replaceAll("").trim();
      return query(artist, short_.isEmpty() ? title : short_);
   }

   static String clean(String s) {
      s = BRACKETS.matcher(s).replaceAll(" ");
      s = FEAT.matcher(s).replaceAll("");
      s = ALTERED.matcher(s).replaceAll(" ");
      s = NOISE.matcher(s).replaceAll(" ");
      s = s.replaceAll("\\s+", " ").trim();
      s = s.replaceAll("[\\s\\-–—|:,+&]+$", "").replaceAll("^[\\s\\-–—|:,+&]+", "").trim();
      return s;
   }

   static List<String> urls(LyricsSearch.Query q) {
      List<String> out = new ArrayList<>();
      if (!q.firstArtist().isEmpty()) {
         out.add("https://lrclib.net/api/search?track_name=" + enc(q.title()) + "&artist_name=" + enc(q.firstArtist()));
      }

      out.add("https://lrclib.net/api/search?q=" + enc((q.firstArtist() + " " + q.title()).trim()));
      return out;
   }

   private static String enc(String s) {
      return URLEncoder.encode(s, StandardCharsets.UTF_8);
   }

   @Nullable
   static LyricsSearch.Found pick(LyricsSearch.Query q, String json, double fileS) {
      return pick(q, json, fileS, false);
   }

   /** exact: rather nothing than the lyrics of another artist's song or of a version with other times. */
   @Nullable
   static LyricsSearch.Found pick(LyricsSearch.Query q, String json, double fileS, boolean exact) {
      JsonElement root = JsonParser.parseString(json);
      if (!root.isJsonArray()) {
         return null;
      }

      JsonArray arr = root.getAsJsonArray();
      String wantTitle = norm(q.title());
      String wantArtist = norm(q.firstArtist());
      if (wantTitle.isEmpty()) {
         return null;
      }

      boolean unknown = wantArtist.isEmpty();
      if (unknown) {
         List<String> artists = new ArrayList<>();

         for (JsonElement e : arr) {
            if (e.isJsonObject() && !str(e.getAsJsonObject(), "syncedLyrics").isBlank()) {
               JsonObject o = e.getAsJsonObject();
               if (sameSong(q, str(o, "trackName"), number(o, "duration"), fileS)) {
                  artists.add(norm(str(o, "artistName")));
               }
            }
         }

         wantArtist = agreed(artists, q.altered());
         if (wantArtist == null) {
            return null;
         }
      }

      LyricsSearch.Found best = null;
      double bestScore = Double.NEGATIVE_INFINITY;

      for (JsonElement e : arr) {
         if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            String synced = str(o, "syncedLyrics");
            if (!synced.isBlank()) {
               String name = str(o, "trackName");
               String artist = str(o, "artistName");
               double score = titleScore(norm(clean(name.replace('_', ' '))), wantTitle);
               if (!(score <= 0.0)) {
                  double dur = number(o, "duration");
                  boolean his = norm(artist).contains(wantArtist);
                  if (exact && (!his || !q.altered() && fileS > 0.0 && Math.abs(dur - fileS) > SAME_LENGTH)) {
                     continue;
                  }

                  // somebody else's song only if it is surely this one, with its artist written in another way
                  if ((unknown || !his) && (unknown && !his || !unknown && q.altered() || !sameSong(q, name, dur, fileS))) {
                     continue;
                  }

                  score += his ? 20.0 : -10.0;

                  if (!q.altered() && fileS > 0.0 && dur > 0.0) {
                     score -= Math.min(Math.abs(dur - fileS), 60.0) * 0.5;
                  }

                  double scale = q.altered() && fileS > 0.0 && dur > 0.0 ? fileS / dur : 1.0;
                  if (q.speed() > 0 && (scale < 0.55 || scale > 0.99)) {
                     score -= 25.0;
                  }

                  if (q.speed() < 0 && (scale < 1.01 || scale > 1.8)) {
                     score -= 25.0;
                  }

                  if (score > bestScore) {
                     if (scale < 0.5 || scale > 2.0) {
                        scale = 1.0;
                     }

                     best = new LyricsSearch.Found(artist, name, dur, synced, scale);
                     bestScore = score;
                  }
               }
            }
         }
      }

      return best;
   }

   /** The same title, and the same length unless the file is a faster or slower version. */
   static boolean sameSong(LyricsSearch.Query q, String name, double seconds, double fileS) {
      return norm(clean(name.replace('_', ' '))).equals(norm(q.title())) && (q.altered() || fileS > 0.0 && Math.abs(seconds - fileS) <= SAME_LENGTH);
   }

   /**
    * Whose song it is if only its title is known: the artist that most finds agree on, or who has three times as many as any other.
    * null: it can't be told, and nothing is better than another song's lyrics or cover. blind: the finds could not be compared by length.
    */
   @Nullable
   static String agreed(List<String> artists, boolean blind) {
      String best = mostOften(artists);
      if (best == null) {
         return null;
      }

      List<String> others = artists.stream().filter(a -> !a.contains(best)).toList();
      String second = mostOften(others);
      int most = artists.size() - others.size();
      boolean clear = most * 2 > artists.size() || most >= 3 && (second == null || most >= 3 * times(others, second));
      return clear && most >= (blind ? 3 : 1) ? best : null;
   }

   /** A shorter name counts for the longer ones as well: "a" is in "a feat. b". */
   @Nullable
   private static String mostOften(List<String> artists) {
      String best = null;

      for (String a : artists) {
         int more = a.isEmpty() ? -1 : best == null ? 1 : times(artists, a) - times(artists, best);
         if (more > 0 || more == 0 && a.length() < best.length()) {
            best = a;
         }
      }

      return best;
   }

   private static int times(List<String> artists, String one) {
      return (int)artists.stream().filter(a -> a.contains(one)).count();
   }

   static double titleScore(String name, String want) {
      if (name.isEmpty()) {
         return 0.0;
      } else if (name.equals(want)) {
         return 30.0;
      } else {
         return !name.contains(want) && !want.contains(name) ? 0.0 : 15.0;
      }
   }

   static String str(JsonObject o, String key) {
      JsonElement e = o.get(key);
      return e != null && !e.isJsonNull() ? e.getAsString() : "";
   }

   static double number(JsonObject o, String key) {
      JsonElement e = o.get(key);

      try {
         return e != null && e.isJsonPrimitive() ? e.getAsDouble() : 0.0;
      } catch (NumberFormatException notOne) {
         return 0.0;
      }
   }

   static String norm(String s) {
      s = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Form.NFD).replaceAll("\\p{M}", "");
      return s.replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
   }

   static String lrc(LyricsSearch.Found f) {
      StringBuilder out = new StringBuilder();
      out.append("[ar:").append(f.artist()).append("]\n");
      out.append("[ti:").append(f.title()).append("]\n");
      out.append("[re:TuneWheel mod, lyrics from lrclib.net")
         .append(f.scale() != 1.0 ? String.format(Locale.ROOT, ", times x %.3f for this version", f.scale()) : "")
         .append("]\n");

      for (String line : f.synced().split("\\R")) {
         Matcher m = TAG.matcher(line);
         int textStart = 0;
         StringBuilder tags = new StringBuilder();

         while (m.find() && m.start() == textStart) {
            long ms = Long.parseLong(m.group(1)) * 60000L + Math.round(Double.parseDouble(m.group(2).replace(':', '.')) * 1000.0);
            long cs = Math.round(ms * f.scale() / 10.0);
            tags.append(String.format(Locale.ROOT, "[%02d:%02d.%02d]", cs / 6000L, cs / 100L % 60L, cs % 100L));
            textStart = m.end();
         }

         if (tags.length() > 0) {
            out.append(tags).append(line.substring(textStart).trim()).append('\n');
         }
      }

      return out.toString();
   }

   record Found(String artist, String title, double durationS, String synced, double scale) {
   }

   record Query(String artist, String title, String firstArtist, boolean altered, int speed) {
   }
}
