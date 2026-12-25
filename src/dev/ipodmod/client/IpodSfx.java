package dev.ipodmod.client;

import com.mojang.logging.LogUtils;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;
import org.slf4j.Logger;

final class IpodSfx {
   private static final Logger LOG = LogUtils.getLogger();
   private static final ResourceLocation EVENT = new ResourceLocation("ipodmod", "sfx");
   private static final Map<IpodSfx.Sfx, IpodSfx.Pcm> LOADED = new EnumMap<>(IpodSfx.Sfx.class);
   private static boolean failed;
   @Nullable
   static IpodSfx.Sfx last;
   static int plays;

   private IpodSfx() {
   }

   static void play(IpodSfx.Sfx sfx) {
      last = sfx;
      plays++;
      if (!IpodVolume.muted()) {
         IpodSfx.Pcm pcm = pcm(sfx);
         if (pcm != null) {
            Minecraft.m_91087_().m_91106_().m_120367_(new IpodSfx.Instance(pcm, sfx.volume));
         }
      }
   }

   static String report() {
      StringBuilder sb = new StringBuilder();

      for (IpodSfx.Sfx s : IpodSfx.Sfx.values()) {
         IpodSfx.Pcm p = pcm(s);
         if (p == null) {
            return sb + s.file + ": unavailable";
         }

         AudioFormat f = p.format();
         sb.append(
            String.format(
               Locale.ROOT,
               "%s %.0f Hz %d ch %d bit %.0f ms; ",
               s.file,
               f.getSampleRate(),
               f.getChannels(),
               f.getSampleSizeInBits(),
               p.data().length * 1000.0 / (f.getSampleRate() * f.getChannels() * f.getSampleSizeInBits() / 8.0F)
            )
         );
      }

      return sb.toString();
   }

   @Nullable
   private static IpodSfx.Pcm pcm(IpodSfx.Sfx sfx) {
      if (failed) {
         return null;
      }

      IpodSfx.Pcm p = LOADED.get(sfx);
      if (p != null) {
         return p;
      }

      ResourceLocation file = new ResourceLocation("ipodmod", "sfx/" + sfx.file + ".wav");

      try {
         Optional<Resource> res = Minecraft.m_91087_().m_91098_().m_213713_(file);
         if (res.isEmpty()) {
            throw new IllegalStateException("missing " + file);
         }

         byte[] bytes;
         try (InputStream in = res.get().m_215507_()) {
            bytes = in.readAllBytes();
         }

         p = readWav(bytes);
         LOADED.put(sfx, p);
         return p;
      } catch (Exception e) {
         LOG.warn("iPod click sounds unavailable", e);
         failed = true;
         return null;
      }
   }

   private static IpodSfx.Pcm readWav(byte[] bytes) {
      ByteBuffer b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
      if (b.getInt(0) == 1179011410 && b.getInt(8) == 1163280727) {
         int pos = 12;
         int channels = 0;
         int rate = 0;
         int bits = 0;
         byte[] data = null;

         while (pos + 8 <= b.limit()) {
            int id = b.getInt(pos);
            int len = b.getInt(pos + 4);
            int body = pos + 8;
            if (id == 544501094) {
               if ((b.getShort(body) & '\uffff') != 1) {
                  throw new IllegalArgumentException("not integer PCM");
               }

               channels = b.getShort(body + 2);
               rate = b.getInt(body + 4);
               bits = b.getShort(body + 14);
            } else if (id == 1635017060) {
               int n = Math.min(len, b.limit() - body);
               data = new byte[n];
               b.get(body, data);
            }

            pos = body + len + (len & 1);
         }

         if (data != null && rate != 0 && (bits == 8 || bits == 16) && channels >= 1 && channels <= 2) {
            return new IpodSfx.Pcm(new AudioFormat(rate, bits, channels, bits == 16, false), data);
         } else {
            throw new IllegalArgumentException("unsupported WAVE format");
         }
      } else {
         throw new IllegalArgumentException("not a WAVE file");
      }
   }

   private static final class Instance extends AbstractSoundInstance {
      private final IpodSfx.Pcm pcm;

      Instance(IpodSfx.Pcm pcm, float volume) {
         super(IpodSfx.EVENT, SoundSource.MASTER, SoundInstance.m_235150_());
         this.pcm = pcm;
         this.f_119582_ = true;
         this.f_119580_ = Attenuation.NONE;
         this.f_119578_ = false;
         this.f_119573_ = volume;
         this.f_119574_ = 1.0F;
      }

      @Override
      public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
         return CompletableFuture.completedFuture(new AudioStream() {
            private boolean done;

            @Override
            public AudioFormat m_6206_() {
               return Instance.this.pcm.format();
            }

            @Nullable
            @Override
            public ByteBuffer m_7118_(int size) {
               if (this.done) {
                  return null;
               }

               this.done = true;
               ByteBuffer out = BufferUtils.createByteBuffer(Instance.this.pcm.data().length);
               out.put(Instance.this.pcm.data()).flip();
               return out;
            }

            @Override
            public void close() {
            }
         });
      }
   }

   private record Pcm(AudioFormat format, byte[] data) {
   }

   enum Sfx {
      TICK("wheel_tick", 0.7F),
      BUTTON("button_click", 0.7F),
      POWER("power_off", 0.7F);

      final String file;
      final float volume;

      Sfx(String file, float volume) {
         this.file = file;
         this.volume = volume;
      }
   }
}
