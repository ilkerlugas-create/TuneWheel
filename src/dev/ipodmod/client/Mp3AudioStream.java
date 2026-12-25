package dev.ipodmod.client;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.sound.sampled.AudioFormat;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.BitstreamException;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.sounds.AudioStream;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;

final class Mp3AudioStream implements AudioStream {
   private static final int PRIME_FRAMES = 3;
   private static final int MAX_BAD_FRAMES = 32;
   private final InputStream in;
   private final Bitstream bits;
   private final Decoder decoder = new Decoder();
   private final AudioFormat format;
   private final float gain;
   @Nullable
   private short[] first;
   private boolean ended;

   Mp3AudioStream(InputStream in) throws IOException {
      this(in, 1.0F);
   }

   Mp3AudioStream(InputStream in, float gain) throws IOException {
      this.in = in;
      this.gain = gain;
      this.bits = new Bitstream(in);
      SampleBuffer f = this.nextFrame();
      if (f == null) {
         this.close();
         throw new IOException("not an MP3 file");
      }

      this.format = new AudioFormat(f.getSampleFrequency(), 16, f.getChannelCount(), true, ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN);
      this.first = copy(f);
   }

   @Override
   public AudioFormat m_6206_() {
      return this.format;
   }

   @Nullable
   @Override
   public ByteBuffer m_7118_(int size) throws IOException {
      int want = Math.max(size / 2, 1);
      short[] pcm = new short[want + 4608];
      int n = 0;
      if (this.first != null) {
         System.arraycopy(this.first, 0, pcm, 0, this.first.length);
         n = this.first.length;
         this.first = null;
      }

      while (n < want) {
         SampleBuffer f = this.nextFrame();
         if (f == null) {
            break;
         }

         int len = f.getBufferLength();
         if (n + len > pcm.length) {
            pcm = Arrays.copyOf(pcm, Math.max(pcm.length * 2, n + len));
         }

         System.arraycopy(f.getBuffer(), 0, pcm, n, len);
         n += len;
      }

      if (n == 0) {
         return null;
      }

      if (this.gain != 1.0F) {
         for (int i = 0; i < n; i++) {
            pcm[i] = (short)Math.max(-32768, Math.min(32767, Math.round(pcm[i] * this.gain)));
         }
      }

      ByteBuffer out = BufferUtils.createByteBuffer(n * 2);
      out.asShortBuffer().put(pcm, 0, n);
      return out;
   }

   void skip(long ms) throws IOException {
      if (ms > 0L) {
         double at = this.first == null ? 0.0 : 1000.0 * this.first.length / this.format.getChannels() / this.format.getSampleRate();
         this.first = null;

         while (at < ms && !this.ended) {
            Header h = this.header();
            if (h == null) {
               break;
            }

            double d = frameMs(h);

            try {
               if (at + d * 3.0 >= ms) {
                  this.decoder.decodeFrame(h, this.bits);
               }
            } catch (Exception var12) {
            } finally {
               this.bits.closeFrame();
            }

            at += d;
         }
      }
   }

   double skipBefore(double s) {
      double at = 0.0;
      if (this.first != null) {
         double d = (double)this.first.length / this.format.getChannels() / this.format.getSampleRate();
         if (d > s) {
            return 0.0;
         }

         at = d;
         this.first = null;
      }

      while (!this.ended) {
         Header h = this.header();
         if (h == null) {
            break;
         }

         double d = frameMs(h) / 1000.0;
         if (at + d > s) {
            try {
               SampleBuffer f = (SampleBuffer)this.decoder.decodeFrame(h, this.bits);
               if (f.getBufferLength() > 0) {
                  this.first = copy(f);
               }
            } catch (Exception var19) {
            } finally {
               this.bits.closeFrame();
            }

            return this.first != null ? at : at + d;
         }

         try {
            if (at + d * 4.0 > s) {
               this.decoder.decodeFrame(h, this.bits);
            }
         } catch (Exception var21) {
         } finally {
            this.bits.closeFrame();
         }

         at += d;
      }

      return at;
   }

   @Override
   public void close() throws IOException {
      this.ended = true;

      try {
         this.bits.close();
      } catch (BitstreamException e) {
         this.in.close();
      }
   }

   @Nullable
   private SampleBuffer nextFrame() {
      int bad = 0;

      while (bad < 32 && !this.ended) {
         Header h = this.header();
         if (h == null) {
            return null;
         }

         try {
            SampleBuffer f = (SampleBuffer)this.decoder.decodeFrame(h, this.bits);
            if (f.getBufferLength() > 0) {
               return f;
            }
         } catch (Exception e) {
            bad++;
         } finally {
            this.bits.closeFrame();
         }
      }

      this.ended = true;
      return null;
   }

   @Nullable
   private Header header() {
      try {
         Header h = this.bits.readFrame();
         if (h == null) {
            this.ended = true;
         }

         return h;
      } catch (BitstreamException e) {
         this.ended = true;
         return null;
      }
   }

   private static short[] copy(SampleBuffer f) {
      return Arrays.copyOf(f.getBuffer(), f.getBufferLength());
   }

   private static double frameMs(Header h) {
      int samples = h.layer() == 1 ? 384 : (h.layer() != 2 && h.version() != 1 ? 576 : 1152);
      return 1000.0 * samples / h.frequency();
   }

   /** The file from behind the tag at its start: to the decoder, the picture in there can look like sound. */
   static InputStream open(Path file) throws IOException {
      InputStream in = new BufferedInputStream(Files.newInputStream(file), 32768);

      try {
         while (true) {
            in.mark(10);
            byte[] head = in.readNBytes(10);
            long tag = head.length < 10 ? 0L : Tags.id3Size(head);
            if (tag == 0L) {
               in.reset();
               return in;
            }

            in.skipNBytes(tag - 10L);
         }
      } catch (IOException e) {
         in.close();
         throw e;
      }
   }

   static long durationMs(Path file) {
      try (InputStream in = open(file)) {
         Bitstream b = new Bitstream(in);
         double ms = 0.0;

         Header h;
         while ((h = b.readFrame()) != null) {
            ms += frameMs(h);
            b.closeFrame();
         }

         return Math.round(ms);
      } catch (Exception e) {
         return 0L;
      }
   }
}
