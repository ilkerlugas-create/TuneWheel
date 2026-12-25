package dev.ipodmod.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

final class MenuMusic {
   private static final Logger LOG = LogUtils.getLogger();
   private static final ResourceLocation LIST = new ResourceLocation("ipodmod", "menu_music/tracks.json");
   private static final float LEVEL = 0.6F;
   private static final int WAIT_TICKS = 15;
   private static final float FADE_IN_MS = 1500.0F;
   private static final float FADE_OUT_MS = 600.0F;
   @Nullable
   private static List<MenuMusic.Track> tracks;
   private static final Map<UUID, MenuMusic.State> STATES = new HashMap<>();
   private static final int[] LEVELS = new int[]{100, 75, 50, 25, 0};
   private static final Map<UUID, Integer> IPOD_LEVELS = new HashMap<>();
   private static boolean levelsLoaded;
   @Nullable
   private static UUID playingFor;
   @Nullable
   private static MenuMusic.Instance sound;
   private static long startedNanos;
   private static long lastNanos;
   private static float fade;
   private static int waited;

   private MenuMusic() {
   }

   static void tick() {
      Minecraft var0 = Minecraft.m_91087_();
      long var1 = System.nanoTime();
      float var3 = lastNanos == 0L ? 0.0F : (float)(var1 - lastNanos) / 1000000.0F;
      lastNanos = var1;
      if (!var0.m_91104_()) {
         if (sound != null && playingFor != null) {
            state(playingFor).positionMs += (long)var3;
         }

         UUID var4 = Ipods.viewing();
         boolean var5 = sound == null || var4.equals(playingFor);
         if (wanted(var0) && var5) {
            if (sound == null) {
               if (++waited < 15) {
                  return;
               }

               start(var0, var4);
            } else if (var1 - startedNanos > 1000000000L && !var0.m_91106_().m_120403_(sound)) {
               stopSound(var0);
               next(var4);
               start(var0, var4);
            }

            fade = Math.min(1.0F, fade + var3 / 1500.0F);
         } else {
            waited = 0;
            if (sound != null) {
               fade = Math.max(0.0F, fade - var3 / 600.0F);
               if (fade <= 0.0F) {
                  stopSound(var0);
               }
            }
         }
      }
   }

   private static boolean wanted(Minecraft var0) {
      return var0.f_91074_ != null
         && IpodControls.holdingIpod()
         && IpodPower.isOn()
         && !IpodPlayer.anyPlaying()
         && !IpodPlayer.anyScrubbing()
         && !WebPlayer.anyPlaying()
         && IpodUi.current().kind != IpodUi.Kind.WEB
         && IpodUi.current().kind != IpodUi.Kind.NOW_PLAYING
         && !IpodUi.inMediaCategory()
         && level(Ipods.viewing()) > 0
         && IpodVolume.game() > 0.0F
         && !tracks().isEmpty();
   }

   static int level() {
      return level(Ipods.viewing());
   }

   private static int level(UUID var0) {
      loadLevels();
      return IPOD_LEVELS.getOrDefault(var0, 100);
   }

   static void cycleLevel() {
      UUID var0 = Ipods.viewing();
      int var1 = level(var0);
      int var2 = LEVELS[0];

      for (int var3 = 0; var3 < LEVELS.length; var3++) {
         if (LEVELS[var3] == var1) {
            var2 = LEVELS[(var3 + 1) % LEVELS.length];
         }
      }

      if (var2 == 100) {
         IPOD_LEVELS.remove(var0);
      } else {
         IPOD_LEVELS.put(var0, var2);
      }

      saveLevels();
   }

   private static Path levelFile() {
      return FMLPaths.CONFIGDIR.get().resolve("ipodmod-menu-music.json");
   }

   private static void loadLevels() {
      if (!levelsLoaded) {
         levelsLoaded = true;
         Path var0 = levelFile();
         if (Files.isRegularFile(var0)) {
            try {
               JsonObject var1 = JsonParser.parseString(Files.readString(var0, StandardCharsets.UTF_8)).getAsJsonObject();

               for (String var3 : var1.keySet()) {
                  IPOD_LEVELS.put(UUID.fromString(var3), Math.max(0, Math.min(100, var1.get(var3).getAsInt())));
               }
            } catch (IOException | RuntimeException var4) {
               LOG.warn("iPod menu music: couldn't read the levels: {}", var4.toString());
            }
         }
      }
   }

   private static void saveLevels() {
      JsonObject var0 = new JsonObject();

      for (Entry var2 : IPOD_LEVELS.entrySet()) {
         if (!((UUID)var2.getKey()).equals(Ipods.NONE)) {
            var0.addProperty(((UUID)var2.getKey()).toString(), (Number)var2.getValue());
         }
      }

      try {
         Files.writeString(levelFile(), var0.toString(), StandardCharsets.UTF_8);
      } catch (IOException var3) {
         LOG.warn("iPod menu music: couldn't save the levels: {}", var3.toString());
      }
   }

   private static MenuMusic.State state(UUID var0) {
      return STATES.computeIfAbsent(var0, var0x -> new MenuMusic.State());
   }

   private static void start(Minecraft var0, UUID var1) {
      MenuMusic.State var2 = state(var1);
      if (var2.index < 0) {
         next(var1);
      }

      MenuMusic.Track var3 = tracks().get(var2.index);
      Resource var4 = var0.m_91098_().m_213713_(var3.file()).orElse(null);
      if (var4 == null) {
         LOG.warn("iPod menu music: {} not found", var3.file());
         next(var1);
      } else {
         var0.m_91397_().m_120186_();
         sound = new MenuMusic.Instance(var4, var3.gain(), var2.positionMs);
         playingFor = var1;
         startedNanos = System.nanoTime();
         var0.m_91106_().m_120367_(sound);
      }
   }

   private static void stopSound(Minecraft var0) {
      if (sound != null) {
         var0.m_91106_().m_120399_(sound);
         sound = null;
      }
   }

   private static void next(UUID var0) {
      MenuMusic.State var1 = state(var0);
      int var2 = tracks().size();
      HashSet var3 = new HashSet();

      for (Entry var5 : STATES.entrySet()) {
         if (!((UUID)var5.getKey()).equals(var0) && ((MenuMusic.State)var5.getValue()).index >= 0) {
            var3.add(((MenuMusic.State)var5.getValue()).index);
         }
      }

      for (int var6 = 0; var6 < 2; var6++) {
         if (var1.bag.isEmpty() || var6 == 1) {
            reshuffle(var1, var2);
         }

         for (int var7 = 0; var7 < var1.bag.size(); var7++) {
            if (!var3.contains(var1.bag.get(var7))) {
               var1.index = var1.bag.remove(var7);
               var1.positionMs = 0L;
               return;
            }
         }
      }

      var1.index = var1.bag.remove(0);
      var1.positionMs = 0L;
   }

   private static void reshuffle(MenuMusic.State var0, int var1) {
      var0.bag.clear();

      for (int var2 = 0; var2 < var1; var2++) {
         var0.bag.add(var2);
      }

      Collections.shuffle(var0.bag);
      if (var1 > 1 && var0.bag.get(0) == var0.index) {
         Collections.swap(var0.bag, 0, 1 + (int)(Math.random() * (var1 - 1)));
      }
   }

   static void stop() {
      stopSound(Minecraft.m_91087_());
      fade = 0.0F;
      waited = 0;
   }

   static boolean isPlaying() {
      return sound != null;
   }

   static String state() {
      return sound == null
         ? "silent"
         : String.format(
            Locale.ROOT,
            "%s at %d ms, level %.2f, active %b",
            tracks().get(state(playingFor).index).file().m_135815_(),
            state(playingFor).positionMs,
            volume(),
            Minecraft.m_91087_().m_91106_().m_120403_(sound)
         );
   }

   private static float volume() {
      float var0 = playingFor == null ? 1.0F : level(playingFor) / 100.0F;
      return 0.6F * fade * fade * IpodVolume.gain(playingFor) * var0;
   }

   static List<MenuMusic.Track> tracks() {
      if (tracks == null) {
         ArrayList var0 = new ArrayList();

         try (InputStreamReader var1 = new InputStreamReader(Minecraft.m_91087_().m_91098_().m_215595_(LIST), StandardCharsets.UTF_8)) {
            JsonObject var2 = JsonParser.parseReader(var1).getAsJsonObject();

            for (JsonElement var4 : var2.getAsJsonArray("tracks")) {
               JsonObject var5 = var4.getAsJsonObject();
               var0.add(
                  new MenuMusic.Track(
                     new ResourceLocation("ipodmod", "menu_music/" + var5.get("file").getAsString()), var5.has("gain") ? var5.get("gain").getAsFloat() : 1.0F
                  )
               );
            }
         } catch (Exception var8) {
            LOG.warn("iPod menu music: can't read {}: {}", LIST, var8.toString());
         }

         tracks = var0;
      }

      return tracks;
   }

   private static final class Instance extends AbstractTickableSoundInstance {
      private final Resource resource;
      private final float gain;
      private final long startMs;

      Instance(Resource var1, float var2, long var3) {
         super(SoundEvent.m_262824_(IpodSoundInstance.TRACK), SoundSource.RECORDS, SoundInstance.m_235150_());
         this.resource = var1;
         this.gain = var2;
         this.startMs = var3;
         this.f_119582_ = true;
         this.f_119580_ = Attenuation.NONE;
         this.f_119578_ = false;
         this.f_119573_ = MenuMusic.volume();
         this.f_119574_ = 1.0F;
      }

      @Override
      public boolean m_7784_() {
         return true;
      }

      @Override
      public void m_7788_() {
         this.f_119573_ = MenuMusic.volume();
      }

      @Override
      public CompletableFuture<AudioStream> getStream(SoundBufferLibrary var1, Sound var2, boolean var3) {
         return CompletableFuture.supplyAsync(() -> {
            try {
               BufferedInputStream var1x = new BufferedInputStream(this.resource.m_215507_());
               Mp3AudioStream var2x = new Mp3AudioStream(var1x, this.gain);
               var2x.skip(this.startMs);
               return var2x;
            } catch (IOException var3x) {
               throw new CompletionException(var3x);
            }
         }, Util.m_183991_());
      }
   }

   private static final class State {
      final List<Integer> bag = new ArrayList<>();
      int index = -1;
      long positionMs;
   }

   record Track(ResourceLocation file, float gain) {
   }
}
