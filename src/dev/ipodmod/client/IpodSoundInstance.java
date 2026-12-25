package dev.ipodmod.client;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javax.sound.sampled.AudioFormat;
import net.minecraft.Util;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;

public class IpodSoundInstance extends AbstractTickableSoundInstance {
   public static final ResourceLocation TRACK = new ResourceLocation("ipodmod", "track");
   private final Path file;
   private final long startMs;
   private volatile long startedNanos;
   private volatile int reads;
   private volatile boolean ended;
   private volatile boolean over;
   @Nullable
   private volatile MixCore.Transition transition;

   public long startedNanos() {
      return this.startedNanos;
   }

   public IpodSoundInstance(Path file, long startMs) {
      super(SoundEvent.m_262824_(TRACK), SoundSource.RECORDS, SoundInstance.m_235150_());
      this.file = file;
      this.startMs = startMs;
      this.f_119582_ = true;
      this.f_119580_ = Attenuation.NONE;
      this.f_119578_ = false;
      this.f_119573_ = IpodVolume.gain();
      this.f_119574_ = 1.0F;
      this.f_119575_ = 0.0;
      this.f_119576_ = 0.0;
      this.f_119577_ = 0.0;
   }

   @Override
   public void m_7788_() {
      this.f_119573_ = IpodVolume.gain();
   }

   @Override
   public boolean m_7784_() {
      return true;
   }

   /** Stopped before the file was open: the game would still play it then, so there is nothing left to read. */
   void end() {
      this.ended = true;
   }

   /** It was read to its end. A sound that stops without that was stopped by the game. */
   boolean over() {
      return this.over;
   }

   void transition(@Nullable MixCore.Transition t) {
      this.transition = t;
   }

   @Nullable
   MixCore.Transition transition() {
      return this.transition;
   }

   @Override
   public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
      return CompletableFuture.supplyAsync(() -> {
         try {
            double from = this.startMs / 1000.0;
            MixCore.Opened song = AutoMix.open(this.file, from);
            float rate = song.pcm().rate();
            MixCore core = new MixCore(this.file, song, from, rate, () -> this.transition);
            return this.watched(new IpodSoundInstance.MixStream(core, rate));
         } catch (IOException e) {
            throw new CompletionException(e);
         }
      }, Util.m_183991_());
   }

   private AudioStream watched(final AudioStream s) {
      return new AudioStream() {
         @Override
         public AudioFormat m_6206_() {
            return s.m_6206_();
         }

         @Override
         public ByteBuffer m_7118_(int size) throws IOException {
            if (IpodSoundInstance.this.ended) {
               return null;
            }

            ByteBuffer b = s.m_7118_(size);
            if (b == null) {
               IpodSoundInstance.this.over = true;
            }

            if (IpodSoundInstance.this.reads < 4) {
               IpodSoundInstance.this.reads++;
               IpodSoundInstance.this.startedNanos = System.nanoTime();
            }

            return b;
         }

         @Override
         public void close() throws IOException {
            s.close();
         }
      };
   }

   private static final class MixStream implements AudioStream {
      private final MixCore core;
      private final AudioFormat format;
      private float[] buf = new float[0];

      MixStream(MixCore core, float rate) {
         this.core = core;
         this.format = new AudioFormat(rate, 16, 2, true, ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN);
      }

      @Override
      public AudioFormat m_6206_() {
         return this.format;
      }

      @Nullable
      @Override
      public ByteBuffer m_7118_(int size) {
         int frames = Math.max(1, size / 4);
         if (this.buf.length < frames * 2) {
            this.buf = new float[frames * 2];
         }

         int n = this.core.render(this.buf, frames);
         if (n <= 0) {
            return null;
         }

         ByteBuffer out = BufferUtils.createByteBuffer(n * 4);
         ShortBuffer s = out.asShortBuffer();

         for (int i = 0; i < n * 2; i++) {
            float v = this.buf[i];
            s.put((short)Math.round((v > 1.0F ? 1.0F : (v < -1.0F ? -1.0F : v)) * 32767.0F));
         }

         return out;
      }

      @Override
      public void close() {
         this.core.close();
      }
   }
}
