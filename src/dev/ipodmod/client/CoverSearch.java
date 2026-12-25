package dev.ipodmod.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.jetbrains.annotations.Nullable;

final class CoverSearch {
   static final String SITE = "https://itunes.apple.com";
   private static final Pattern NOT_ORIGINAL = Pattern.compile(
      "\\b(?:live|karaoke|tribute|instrumental|remix|cover|made famous|in the style of|8 bit|lullaby)\\b"
   );

   private static final Pattern COUNTRY = Pattern.compile("[A-Z]{2}");
   /** Between two questions; somebody who asks too often gets no answers any more. */
   static final long APART_MS = 1500L;

   private CoverSearch() {
   }

   /**
    * The song in the shops, or null. Every country has its own shop, and many a song is only in that of its own country, so they are
    * asked one after the other. If nobody knows whose song it is, all of them count together: there may be several with that title.
    */
   @Nullable
   static JsonObject find(LyricsSearch.Query q, Collection<String> countries, double fileS, CoverSearch.Shop shop) throws IOException, InterruptedException {
      List<JsonObject> songs = new ArrayList<>();
      List<String> urls = urls(q, countries);

      for (int i = 0; i < urls.size(); i++) {
         if (i > 0) {
            Thread.sleep(APART_MS);
         }

         String answer = shop.ask(urls.get(i));
         if (answer != null) {
            add(songs, answer);
         }

         JsonObject song = q.firstArtist().isEmpty() && i < urls.size() - 1 ? null : song(q, songs, fileS);
         if (song != null) {
            return song;
         }
      }

      return null;
   }

   private static void add(List<JsonObject> songs, String answer) {
      JsonElement root = JsonParser.parseString(answer);
      if (root.isJsonObject() && root.getAsJsonObject().has("results") && root.getAsJsonObject().get("results").isJsonArray()) {
         Set<String> known = new HashSet<>();
         songs.forEach(song -> known.add(LyricsSearch.str(song, "trackId")));

         for (JsonElement e : root.getAsJsonObject().getAsJsonArray("results")) {
            if (e.isJsonObject() && !known.contains(LyricsSearch.str(e.getAsJsonObject(), "trackId"))) {
               songs.add(e.getAsJsonObject());
            }
         }
      }
   }

   private static List<String> urls(LyricsSearch.Query q, Collection<String> countries) {
      String term = (q.firstArtist() + " " + q.title()).trim();
      String all = "https://itunes.apple.com/search?term=" + URLEncoder.encode(term, StandardCharsets.UTF_8) + "&media=music&entity=song&limit=25";
      List<String> urls = new ArrayList<>(List.of(all));

      for (String country : countries) {
         urls.add(all + "&country=" + country);
      }

      return urls;
   }

   /** Those of the player, besides the American one: by the game's language, like "tr_tr", and by the computer's settings. */
   static Set<String> countries(String language, String system) {
      Set<String> countries = new LinkedHashSet<>();

      for (String one : new String[]{language.substring(language.indexOf(95) + 1), system}) {
         String country = one.toUpperCase(Locale.ROOT);
         if (COUNTRY.matcher(country).matches() && !country.equals("US")) {
            countries.add(country);
         }
      }

      return countries;
   }

   /** fileS: how long the song is; it tells whose song it is if only its title is known. */
   @Nullable
   private static JsonObject song(LyricsSearch.Query q, List<JsonObject> songs, double fileS) {
      String wantTitle = LyricsSearch.norm(q.title());
      String wantArtist = LyricsSearch.norm(q.firstArtist());
      if (wantTitle.isEmpty()) {
         return null;
      }

      boolean unknown = wantArtist.isEmpty();
      if (unknown) {
         List<String> artists = new ArrayList<>();

         for (JsonObject o : songs) {
            if (LyricsSearch.sameSong(q, LyricsSearch.str(o, "trackName"), seconds(o), fileS)) {
               artists.add(LyricsSearch.norm(LyricsSearch.str(o, "artistName")));
            }
         }

         wantArtist = LyricsSearch.agreed(artists, q.altered());
         if (wantArtist == null) {
            return null;
         }
      }

      JsonObject best = null;
      double bestScore = Double.NEGATIVE_INFINITY;

      for (JsonObject o : songs) {
         String name = LyricsSearch.str(o, "trackName");
         String artist = LyricsSearch.norm(LyricsSearch.str(o, "artistName"));
         double score = LyricsSearch.titleScore(LyricsSearch.norm(LyricsSearch.clean(name)), wantTitle);
         if (score <= 0.0
            || LyricsSearch.str(o, "artworkUrl100").isBlank()
            || !artist.contains(wantArtist) && !wantArtist.contains(artist)
            || unknown && !LyricsSearch.sameSong(q, name, seconds(o), fileS)) {
            continue;
         }

         if (LyricsSearch.norm(name).equals(wantTitle)) {
            score += 5.0;
         }

         String about = LyricsSearch.norm(name + " " + LyricsSearch.str(o, "collectionName") + " " + artist);
         if (NOT_ORIGINAL.matcher(about).find()) {
            score -= 15.0;
         }

         if (score > bestScore) {
            best = o;
            bestScore = score;
         }
      }

      return best;
   }

   static String artist(JsonObject song) {
      return LyricsSearch.str(song, "artistName");
   }

   static String picture(JsonObject song) {
      return big(LyricsSearch.str(song, "artworkUrl100"));
   }

   private static double seconds(JsonObject song) {
      return LyricsSearch.number(song, "trackTimeMillis") / 1000.0;
   }

   static String big(String url100) {
      return url100.replace("100x100bb", "600x600bb");
   }

   interface Shop {
      /** What it says to this address, or null. */
      @Nullable
      String ask(String url) throws IOException;
   }
}
