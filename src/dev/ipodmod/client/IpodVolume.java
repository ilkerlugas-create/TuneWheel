package dev.ipodmod.client;

import com.google.gson.JsonElement;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

final class IpodVolume {
   private static final Logger LOG = LogUtils.getLogger();
   static final int STEPS = 16;
   private static final long SAVE_AFTER = 1000000000L;
   private static final long MUTE_FADE = 150000000L;
   private static final Map<UUID, IpodVolume.State> STATES = new HashMap<>();
   private static int start = -1;
   private static boolean loaded;
   private static boolean dirty;
   private static long dirtyAt;

   private IpodVolume() {
   }

   private static IpodVolume.State state(@Nullable UUID var0) {
      load();
      return STATES.computeIfAbsent(var0 != null ? var0 : Ipods.viewing(), var0x -> new IpodVolume.State(start));
   }

   static int level() {
      return state(null).level;
   }

   static float fraction() {
      return level() / 16.0F;
   }

   static float gain() {
      UUID var0 = IpodPlayer.owner();
      return gain(var0 != null ? var0 : Ipods.viewing());
   }

   static float gain(@Nullable UUID var0) {
      IpodVolume.State var1 = state(var0);
      float var2 = var1.level / 16.0F;
      return var2 * var2 * unmuted(var1);
   }

   /** What the game's own sliders leave of the iPod's sound: the one for everything and the one for jukeboxes. */
   static float game() {
      Options options = Minecraft.m_91087_().f_91066_;
      return options.m_92147_(SoundSource.MASTER) * options.m_92147_(SoundSource.RECORDS);
   }

   /** With the slider for jukeboxes at zero the game drops their sounds, but goes on telling that they play. */
   static boolean dropped() {
      return Minecraft.m_91087_().f_91066_.m_92147_(SoundSource.RECORDS) <= 0.0F;
   }

   static boolean muted() {
      return state(null).muted;
   }

   static boolean mutedFor(UUID id) {
      load();
      IpodVolume.State s = STATES.get(id);
      return s != null && s.muted;
   }

   static long muteChangedAt() {
      return state(null).muteChangedAt;
   }

   static void toggleMute() {
      IpodVolume.State var0 = state(null);
      var0.muted = !var0.muted;
      var0.muteChangedAt = System.nanoTime();
      var0.own = true;
      dirty = true;
      dirtyAt = var0.muteChangedAt;
   }

   private static float unmuted(IpodVolume.State var0) {
      if (var0.muteChangedAt == 0L) {
         return var0.muted ? 0.0F : 1.0F;
      }

      float var1 = Math.min(1.0F, (float)(System.nanoTime() - var0.muteChangedAt) / 1.5E8F);
      return var0.muted ? 1.0F - var1 : var1;
   }

   static long changedAt() {
      return state(null).changedAt;
   }

   static boolean change(int var0) {
      IpodVolume.State var1 = state(null);
      if (var1.muted && var0 > 0) {
         toggleMute();
      }

      int var2 = Math.max(0, Math.min(16, var1.level + var0));
      var1.changedAt = System.nanoTime();
      if (var2 == var1.level) {
         return false;
      }

      var1.level = var2;
      var1.own = true;
      dirty = true;
      dirtyAt = var1.changedAt;
      return true;
   }

   static void tick() {
      if (dirty && System.nanoTime() - dirtyAt > 1000000000L) {
         dirty = false;
         JsonObject json = new JsonObject();

         // a level is enough for most: "id": 8; a muted one is written as "id": {"level": 8, "muted": true}
         for (Entry<UUID, IpodVolume.State> entry : STATES.entrySet()) {
            IpodVolume.State state = entry.getValue();
            if (state.own && !entry.getKey().equals(Ipods.NONE)) {
               String id = entry.getKey().toString();
               if (state.muted) {
                  JsonObject muted = new JsonObject();
                  muted.addProperty("level", state.level);
                  muted.addProperty("muted", true);
                  json.add(id, muted);
               } else {
                  json.addProperty(id, state.level);
               }
            }
         }

         try {
            Files.writeString(file(), json.toString(), StandardCharsets.UTF_8);
         } catch (IOException var3) {
            LOG.warn("iPod: couldn't save the volume: {}", var3.toString());
         }
      }
   }

   private static void load() {
      if (!loaded) {
         loaded = true;
         start = loadShared();
         Path var0 = file();
         if (Files.isRegularFile(var0)) {
            try {
               JsonObject var1 = JsonParser.parseString(Files.readString(var0, StandardCharsets.UTF_8)).getAsJsonObject();

               for (String var3 : var1.keySet()) {
                  JsonElement saved = var1.get(var3);
                  boolean muted = saved.isJsonObject() && saved.getAsJsonObject().get("muted").getAsBoolean();
                  int level = (saved.isJsonObject() ? saved.getAsJsonObject().get("level") : saved).getAsInt();
                  IpodVolume.State var4 = new IpodVolume.State(Math.max(0, Math.min(16, level)));
                  var4.own = true;
                  var4.muted = muted;
                  STATES.put(UUID.fromString(var3), var4);
               }
            } catch (IOException | RuntimeException var5) {
               LOG.warn("iPod: couldn't read the volumes: {}", var5.toString());
            }
         }
      }
   }

   private static int loadShared() {
      Path var0 = FMLPaths.CONFIGDIR.get().resolve("ipodmod-volume.txt");

      try {
         if (Files.isRegularFile(var0)) {
            return Math.max(0, Math.min(16, Integer.parseInt(Files.readString(var0).trim())));
         }
      } catch (IOException | RuntimeException var2) {
         LOG.warn("iPod: couldn't read the volume: {}", var2.toString());
      }

      return 16;
   }

   private static Path file() {
      return FMLPaths.CONFIGDIR.get().resolve("ipodmod-volumes.json");
   }

   private static final class State {
      int level;
      boolean own;
      long changedAt;
      boolean muted;
      long muteChangedAt;

      State(int var1) {
         this.level = var1;
      }
   }
}
