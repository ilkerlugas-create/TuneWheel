package dev.ipodmod.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

final class IpodSettings {
   private static final Logger LOG = LogUtils.getLogger();
   boolean shuffle;
   IpodPlayer.Repeat repeat = IpodPlayer.Repeat.ALL;
   IpodPlayer.Repeat beforeLoop = IpodPlayer.Repeat.ALL;
   boolean autoMix = AutoMix.oldDefault();
   /** Whether a song's words take the place of its cover after a while. */
   boolean lyrics = true;
   /** Whether lyrics and album art may be looked up on the internet. */
   boolean online = true;
   long loopChangedAt;
   private static Map<UUID, IpodSettings> all;

   static IpodSettings of(UUID id) {
      if (all == null) {
         load();
      }

      return all.computeIfAbsent(id, k -> new IpodSettings());
   }

   static IpodSettings viewing() {
      return of(Ipods.viewing());
   }

   boolean looksUpLyrics() {
      return this.lyrics && this.online;
   }

   static void save() {
      if (all != null) {
         JsonObject root = new JsonObject();

         for (Entry<UUID, IpodSettings> e : all.entrySet()) {
            if (Ipods.real(e.getKey())) {
               IpodSettings s = e.getValue();
               JsonObject o = new JsonObject();
               o.addProperty("shuffle", s.shuffle);
               o.addProperty("repeat", s.repeat.name());
               o.addProperty("beforeLoop", s.beforeLoop.name());
               o.addProperty("autoMix", s.autoMix);
               o.addProperty("lyrics", s.lyrics);
               o.addProperty("online", s.online);
               root.add(e.getKey().toString(), o);
            }
         }

         try {
            Files.writeString(file(), root.toString(), StandardCharsets.UTF_8);
         } catch (IOException e) {
            LOG.warn("iPod: couldn't save the iPods' settings: {}", e.toString());
         }
      }
   }

   private static void load() {
      all = new HashMap<>();
      Path f = file();
      if (Files.isRegularFile(f)) {
         try {
            JsonObject root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();

            for (String key : root.keySet()) {
               JsonObject o = root.getAsJsonObject(key);
               IpodSettings s = new IpodSettings();
               if (o.has("shuffle")) {
                  s.shuffle = o.get("shuffle").getAsBoolean();
               }

               if (o.has("repeat")) {
                  s.repeat = repeat(o.get("repeat").getAsString(), s.repeat);
               }

               if (o.has("beforeLoop")) {
                  s.beforeLoop = repeat(o.get("beforeLoop").getAsString(), s.beforeLoop);
               }

               if (o.has("autoMix")) {
                  s.autoMix = o.get("autoMix").getAsBoolean();
               }

               if (o.has("lyrics")) {
                  s.lyrics = o.get("lyrics").getAsBoolean();
               }

               if (o.has("online")) {
                  s.online = o.get("online").getAsBoolean();
               }

               all.put(UUID.fromString(key), s);
            }
         } catch (IOException | RuntimeException e) {
            LOG.warn("iPod: couldn't read the iPods' settings: {}", e.toString());
         }
      }
   }

   private static IpodPlayer.Repeat repeat(String name, IpodPlayer.Repeat fallback) {
      try {
         return IpodPlayer.Repeat.valueOf(name);
      } catch (IllegalArgumentException e) {
         return fallback;
      }
   }

   private static Path file() {
      return FMLPaths.CONFIGDIR.get().resolve("ipodmod-ipods.json");
   }
}
