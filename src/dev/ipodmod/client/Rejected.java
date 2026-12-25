package dev.ipodmod.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Covers and lyrics that don't belong to their song, as somebody has said on the iPod. Their files stay where they are, so that it
 * can be taken back; they just aren't used, and nothing is looked for on the internet in their place. Another file with the same
 * name counts again.
 */
final class Rejected {
   private static final Logger LOG = LogUtils.getLogger();
   /** By the song's place in the music folder: size and time of the files that aren't its own. */
   private static final Map<What, Map<String, Set<String>>> ALL = new EnumMap<>(What.class);

   private Rejected() {
   }

   /** Whether this very file was turned down for the song; for the picture inside of a song it is the song itself. */
   static boolean is(What what, Path song, Path file) {
      Map<String, Set<String>> songs = ALL.get(what);
      if (songs.isEmpty()) {
         return false;
      }

      Set<String> files = songs.get(name(song));
      return files != null && files.contains(stamp(file));
   }

   /** Whether anything was turned down for the song. */
   static boolean any(What what, Path song) {
      Map<String, Set<String>> songs = ALL.get(what);
      return !songs.isEmpty() && songs.containsKey(name(song));
   }

   static void add(What what, Path song, Path file) {
      ALL.get(what).computeIfAbsent(name(song), n -> ConcurrentHashMap.newKeySet()).add(stamp(file));
      save();
   }

   static void takeBack(What what, Path song) {
      if (ALL.get(what).remove(name(song)) != null) {
         save();
      }
   }

   private static String name(Path song) {
      return Media.MUSIC.inside(song).replace('\\', '/');
   }

   private static String stamp(Path file) {
      try {
         BasicFileAttributes about = Files.readAttributes(file, BasicFileAttributes.class);
         return about.size() + "|" + about.lastModifiedTime().toMillis();
      } catch (IOException e) {
         return "";
      }
   }

   private static Path file() {
      return FMLPaths.CONFIGDIR.get().resolve("ipodmod-rejected.json");
   }

   private static void save() {
      JsonObject root = new JsonObject();
      ALL.forEach((what, songs) -> {
         JsonObject o = new JsonObject();
         songs.forEach((song, files) -> {
            JsonArray a = new JsonArray();
            files.forEach(a::add);
            o.add(song, a);
         });
         root.add(what.key(), o);
      });

      try {
         Files.writeString(file(), root.toString(), StandardCharsets.UTF_8);
      } catch (IOException e) {
         LOG.warn("iPod: couldn't save which covers and lyrics are wrong: {}", e.toString());
      }
   }

   private static void load() {
      try {
         JsonObject root = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject();

         for (What what : What.values()) {
            JsonObject songs = root.getAsJsonObject(what.key());
            if (songs != null) {
               for (String song : songs.keySet()) {
                  Set<String> files = ConcurrentHashMap.newKeySet();

                  for (JsonElement file : songs.getAsJsonArray(song)) {
                     files.add(file.getAsString());
                  }

                  ALL.get(what).put(song, files);
               }
            }
         }
      } catch (IOException | RuntimeException e) {
         LOG.warn("iPod: couldn't read which covers and lyrics are wrong: {}", e.toString());
      }
   }

   static {
      for (What what : What.values()) {
         ALL.put(what, new ConcurrentHashMap<>());
      }

      if (Files.isRegularFile(file())) {
         load();
      }
   }

   enum What {
      COVER,
      LYRICS;

      String key() {
         return this.name().toLowerCase(Locale.ROOT);
      }

      /** The song's own, if it has any that wasn't turned down. */
      @Nullable
      Path of(MusicLibrary.Track song) {
         return this == COVER ? song.cover() : song.lrc();
      }
   }
}
