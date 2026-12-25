package dev.ipodmod.client;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import net.minecraft.client.sounds.AudioStream;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;

/** A .wav file, read with what Java has for it, as 16 bit mono or stereo. */
final class WavAudioStream implements AudioStream {
   private final AudioInputStream in;
   private final int channels;
   private final AudioFormat format;
   private final double startS;

   WavAudioStream(Path file, double fromS) throws IOException {
      InputStream raw = new BufferedInputStream(Files.newInputStream(file), 65536);

      try {
         AudioInputStream wav = AudioSystem.getAudioInputStream(raw);
         AudioFormat f = wav.getFormat();
         long frames = Math.max(0L, (long)(fromS * f.getSampleRate()));
         long left = frames * f.getFrameSize();

         while (left > 0L) {
            long skipped = wav.skip(left);
            if (skipped <= 0L) {
               break;
            }

            left -= skipped;
         }

         this.startS = (frames - left / f.getFrameSize()) / (double)f.getSampleRate();
         this.channels = f.getChannels();
         AudioFormat plain = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, f.getSampleRate(), 16, this.channels, this.channels * 2, f.getSampleRate(), false);
         this.in = f.matches(plain) ? wav : AudioSystem.getAudioInputStream(plain, wav);
         this.format = new AudioFormat(f.getSampleRate(), 16, Math.min(2, this.channels), true, ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN);
      } catch (UnsupportedAudioFileException | IllegalArgumentException e) {
         raw.close();
         throw new IOException("a kind of .wav that Java can't read", e);
      } catch (IOException | RuntimeException e) {
         raw.close();
         throw e;
      }
   }

   /** The time in the file at which it begins. */
   double startS() {
      return this.startS;
   }

   @Override
   public AudioFormat m_6206_() {
      return this.format;
   }

   @Nullable
   @Override
   public ByteBuffer m_7118_(int size) throws IOException {
      int heard = this.format.getChannels();
      byte[] b = new byte[Math.max(1, size / (2 * heard)) * 2 * this.channels];
      int n = 0;

      while (n < b.length) {
         int got = this.in.read(b, n, b.length - n);
         if (got <= 0) {
            break;
         }

         n += got;
      }

      int frames = n / (2 * this.channels);
      if (frames == 0) {
         return null;
      }

      ByteBuffer out = BufferUtils.createByteBuffer(frames * 2 * heard);

      for (int i = 0; i < frames; i++) {
         for (int c = 0; c < heard; c++) { // of more than two channels the first two: front left and right
            int at = (i * this.channels + c) * 2;
            out.putShort((short)(b[at] & 255 | b[at + 1] << 8));
         }
      }

      out.flip();
      return out;
   }

   @Override
   public void close() throws IOException {
      this.in.close();
   }
}
