package dev.ipodmod.client;

import com.mojang.blaze3d.audio.OggAudioStream;
import com.mojang.logging.LogUtils;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ShortBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.AudioStream;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

final class AutoMix {
   private static final Logger LOG = LogUtils.getLogger();
   private static final Map<Path, CompletableFuture<Beats.Analysis>> HEARD = new ConcurrentHashMap<>();
   private static final ExecutorService EAR = Executors.newSingleThreadExecutor(var0 -> {
      Thread var1 = new Thread(var0, "iPod AutoMix");
      var1.setDaemon(true);
      var1.setPriority(1);
      return var1;
   });
   @Nullable
   private static Boolean oldDefault;

   private AutoMix() {
   }

   static boolean oldDefault() {
      if (oldDefault == null) {
         try {
            Path var0 = file();
            oldDefault = !Files.isRegularFile(var0) || !Files.readString(var0, StandardCharsets.UTF_8).trim().equalsIgnoreCase("off");
         } catch (IOException | RuntimeException var1) {
            oldDefault = true;
         }
      }

      return oldDefault;
   }

   static boolean enabled() {
      return IpodSettings.viewing().autoMix;
   }

   static void toggle() {
      IpodSettings var0 = IpodSettings.viewing();
      var0.autoMix = !var0.autoMix;
      IpodSettings.save();
      IpodPlayer.settingsChanged();
   }

   @Nullable
   static Beats.Analysis analysis(Path var0) {
      CompletableFuture var1 = HEARD.computeIfAbsent(
         var0,
         var0x -> CompletableFuture.supplyAsync(
            () -> {
               long var1x = System.nanoTime();

               try {
                  Beats.Analysis var3 = Beats.analyze(open(var0x, 0.0).pcm());
                  LOG.info(
                     "iPod AutoMix: listened to {} in {} ms: {}",
                     var0x.getFileName(),
                     (System.nanoTime() - var1x) / 1000000L,
                     var3 == null ? "no music to mix" : var3.describe()
                  );
                  return var3;
               } catch (Exception var4) {
                  LOG.warn("iPod AutoMix: couldn't listen to {}: {}", var0x.getFileName(), var4.toString());
                  return null;
               }
            },
            EAR
         )
      );
      return var1.isDone() ? (Beats.Analysis)var1.getNow(null) : null;
   }

   static double[] vocals(MusicLibrary.Track var0, @Nullable Beats.Analysis var1) {
      double var2 = var1 != null ? var1.vocalInS() : Double.NaN;
      double var4 = var1 != null ? var1.vocalOutS() : Double.NaN;
      Path var6 = var0.lrc() != null ? var0.lrc() : LyricsFinder.saved(var0.audio());
      if (var6 != null) {
         List var7 = Lyrics.load(var6).lines();
         int var8 = -1;
         int var9 = -1;

         for (int var10 = 0; var10 < var7.size(); var10++) {
            Lyrics.Line var11 = (Lyrics.Line)var7.get(var10);
            boolean var12 = var11.timeMs() < 1000L && var11.text().contains(" - ");
            if (!var12 && sung(var11.text())) {
               if (var8 < 0) {
                  var8 = var10;
               }

               var9 = var10;
            }
         }

         if (var8 >= 0) {
            var2 = ((Lyrics.Line)var7.get(var8)).timeMs() / 1000.0;
            double[] var20 = new double[var7.size()];
            int var21 = 0;

            for (int var22 = var8; var22 < var9; var22++) {
               double var13 = (((Lyrics.Line)var7.get(var22 + 1)).timeMs() - ((Lyrics.Line)var7.get(var22)).timeMs()) / 1000.0;
               if (var13 > 0.5 && var13 < 12.0) {
                  var20[var21++] = var13;
               }
            }

            double var23 = 4.0;
            if (var21 > 0) {
               double[] var14 = Arrays.copyOf(var20, var21);
               Arrays.sort(var14);
               var23 = var14[var21 / 2];
            }

            double var24 = ((Lyrics.Line)var7.get(var9)).timeMs() / 1000.0;
            double var16 = var24 + Math.max(2.0, Math.min(6.0, var23));
            if (var9 + 1 < var7.size()) {
               double var18 = ((Lyrics.Line)var7.get(var9 + 1)).timeMs() / 1000.0;
               if (var18 > var24 + 0.5) {
                  var16 = Math.min(var16, var18);
               }
            }

            var4 = var16;
         }
      }

      return new double[]{var2, var4};
   }

   private static boolean sung(String var0) {
      for (int var1 = 0; var1 < var0.length(); var1++) {
         if (Character.isLetter(var0.charAt(var1))) {
            return true;
         }
      }

      return false;
   }

   static boolean unmixable(Path var0) {
      CompletableFuture var1 = HEARD.get(var0);
      return var1 != null && var1.isDone() && var1.getNow(null) == null;
   }

   static MixCore.Opened open(Path file, double var1) throws IOException {
      Path var0 = SoundCache.playable(file);
      if (var0 == null) {
         throw new IOException("not made playable yet");
      }

      String type = MusicLibrary.ending(var0);
      if (type.equals("wav")) {
         WavAudioStream wav = new WavAudioStream(var0, Math.max(0.0, var1));
         return new MixCore.Opened(pcm(wav), wav.startS());
      }

      if (var1 > 20.0 && type.equals("ogg")) {
         OggSeek.Start near = OggSeek.near(var0, var1);
         if (near != null) {
            try {
               return new MixCore.Opened(pcm(new OggAudioStream(near.in())), near.atS());
            } catch (IOException | RuntimeException e) {
               near.in().close(); // then from the beginning, as ever
            }
         }
      }

      InputStream var3 = type.equals("mp3") ? Mp3AudioStream.open(var0) : new BufferedInputStream(Files.newInputStream(var0));

      try {
         if (type.equals("mp3")) {
            Mp3AudioStream var4 = new Mp3AudioStream(var3);
            double var5 = var4.skipBefore(Math.max(0.0, var1));
            return new MixCore.Opened(pcm(var4), var5);
         } else {
            return new MixCore.Opened(pcm(new OggAudioStream(var3)), 0.0);
         }
      } catch (IOException | RuntimeException var7) {
         var3.close();
         throw var7;
      }
   }

   static Beats.Pcm pcm(final AudioStream var0) {
      final AudioFormat var1 = var0.m_6206_();
      return new Beats.Pcm() {
         @Override
         public float rate() {
            return var1.getSampleRate();
         }

         @Override
         public int channels() {
            return var1.getChannels();
         }

         @Override
         public short[] next() throws IOException {
            ByteBuffer var1x = var0.m_7118_(32768);
            if (var1x != null && var1x.hasRemaining()) {
               ShortBuffer var2 = var1x.asShortBuffer();
               short[] var3 = new short[var2.remaining()];
               var2.get(var3);
               return var3;
            } else {
               return null;
            }
         }

         @Override
         public void close() {
            try {
               var0.close();
            } catch (IOException var2) {
            }
         }
      };
   }

   private static Path file() {
      return FMLPaths.CONFIGDIR.get().resolve("ipodmod-automix.txt");
   }
}
