package dev.ipodmod.client;

import com.mojang.logging.LogUtils;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;

final class VideoFrames {
   private static final Logger LOG = LogUtils.getLogger();
   static final ResourceLocation TEXTURE = new ResourceLocation("ipodmod", "dynamic/ipod_video_play");
   static final ResourceLocation BLUR = new ResourceLocation("ipodmod", "dynamic/ipod_video_play_blur");
   private static final int LOOKAHEAD = 4;
   private static final int LEVELS = 3;
   private static final long IDLE_STOP_NANOS = 2000000000L;
   @Nullable
   private static Path open;
   @Nullable
   private static Path broken;
   @Nullable
   private static VideoFrames.Decoder decoder;
   @Nullable
   private static RawTexture texture;
   @Nullable
   private static RawTexture blur;
   static int width;
   static int height;
   private static int shown = -1;

   private VideoFrames() {
   }

   static boolean showCurrent() {
      MusicLibrary.Track var0 = IpodPlayer.current();
      return var0 != null && IpodPlayer.source() == Media.VIDEOS ? show(VideoCache.frames(var0.audio()), IpodPlayer.positionMs()) : false;
   }

   static boolean show(Path var0, long var1) {
      if (var0.equals(open) || !var0.equals(broken) && openFile(var0)) {
         VideoFrames.Decoder var3 = decoder;
         if (var3 == null) {
            return false;
         }

         int var4 = (int)Math.max(0L, Math.min(var3.count - 1L, (long)(var1 * var3.fps / 1000.0)));
         var3.want(var4);
         long var5 = System.nanoTime();
         boolean var7 = VideoFrames.Stats.frame(var5);
         if (var4 != shown) {
            VideoFrames.Frame var8 = var3.ready.remove(var4);
            if (var8 != null) {
               texture.upload(var8.pixels);
               blur.upload(var8.blur);
               var8.free();
               if (shown >= 0 && var4 > shown + 1) {
                  VideoFrames.Stats.skipped = VideoFrames.Stats.skipped + (var4 - shown - 1);
               }

               shown = var4;
               var3.shownIndex = var4;
               VideoFrames.Stats.shown++;
               VideoFrames.Stats.upload(System.nanoTime() - var5);
            } else if (shown >= 0 && var7) {
               VideoFrames.Stats.late++;
            }
         }

         return shown >= 0;
      } else {
         return false;
      }
   }

   private static boolean openFile(Path var0) {
      close();

      try (DataInputStream var1 = new DataInputStream(new BufferedInputStream(Files.newInputStream(var0), 65536))) {
         if (var1.readInt() != 1230001713) {
            throw new IOException("not an IPV1 clip");
         }

         int var2 = var1.readInt();
         int var3 = var1.readInt();
         int var4 = var1.readInt();
         double var5 = var1.readInt() / 1000.0;
         long[] var7 = new long[var2];
         int[] var8 = new int[var2];
         long var9 = 20L + 4L * var2;

         for (int var11 = 0; var11 < var2; var11++) {
            var8[var11] = var1.readInt();
            var7[var11] = var9;
            var9 += var8[var11];
         }

         VideoFrames.Decoder var16 = new VideoFrames.Decoder(FileChannel.open(var0, StandardOpenOption.READ), var2, var3, var4, var5, var7, var8);
         width = var3;
         height = var4;
         texture = new RawTexture(var3, var4, LEVELS); // on the iPod itself it is much smaller than in the window
         Minecraft.m_91087_().m_91097_().m_118495_(TEXTURE, texture);
         blur = new RawTexture(Backdrop.size(var3, var16.down), Backdrop.size(var4, var16.down));
         Minecraft.m_91087_().m_91097_().m_118495_(BLUR, blur);
         decoder = var16;
         open = var0;
         shown = -1;
         return true;
      } catch (Exception var15) {
         LOG.warn("iPod video frames unreadable: {}", var0, var15);
         broken = var0;
         close();
         return false;
      }
   }

   static void close() {
      VideoFrames.Decoder var0 = decoder;
      decoder = null;
      if (var0 != null) {
         var0.close();
      }

      if (texture != null) {
         Minecraft.m_91087_().m_91097_().m_118513_(TEXTURE);
         texture = null;
      }

      if (blur != null) {
         Minecraft.m_91087_().m_91097_().m_118513_(BLUR);
         blur = null;
      }

      open = null;
      shown = -1;
   }

   private static final class Decoder {
      final FileChannel channel;
      final int count;
      final int width;
      final int height;
      /** What becomes one point of the blurred picture, so that this is about as large for every video. */
      final int down;
      final double fps;
      final long[] offset;
      final int[] size;
      final ConcurrentHashMap<Integer, VideoFrames.Frame> ready = new ConcurrentHashMap<>();
      volatile int wanted;
      volatile int shownIndex = -1;
      volatile long lastRequest;
      volatile boolean closed;
      @Nullable
      Thread thread;

      Decoder(FileChannel var1, int var2, int var3, int var4, double var5, long[] var7, int[] var8) {
         this.channel = var1;
         this.count = var2;
         this.width = var3;
         this.height = var4;
         this.down = Backdrop.DOWN * Math.max(1, Math.round(Math.max(var3, var4) / 480.0F));
         this.fps = var5;
         this.offset = var7;
         this.size = var8;
      }

      void want(int var1) {
         this.wanted = var1;
         this.lastRequest = System.nanoTime();
         Thread var2 = this.thread;
         if (!this.closed && (var2 == null || !var2.isAlive())) {
            var2 = new Thread(this::run, "iPod video frames");
            var2.setDaemon(true);
            var2.setPriority(4);
            this.thread = var2;
            var2.start();
         }
      }

      private void run() {
         try {
            while (!this.closed && System.nanoTime() - this.lastRequest < 2000000000L) {
               int var1 = this.wanted;
               boolean var2 = false;

               for (int var3 = 0; var3 < 4 && var1 + var3 < this.count; var3++) {
                  int var4 = var1 + var3;
                  if (var4 != this.shownIndex && !this.ready.containsKey(var4)) {
                     long var5 = System.nanoTime();
                     VideoFrames.Frame var7 = this.decode(var4);
                     VideoFrames.Stats.decode(System.nanoTime() - var5);
                     if (var7 != null) {
                        VideoFrames.Frame var8 = this.ready.put(var4, var7);
                        if (var8 != null) {
                           var8.free();
                        }
                     }

                     var2 = true;
                     break;
                  }
               }

               for (Integer var13 : this.ready.keySet()) {
                  if (var13 < var1 || var13 > var1 + 4) {
                     VideoFrames.Frame var14 = this.ready.remove(var13);
                     if (var14 != null) {
                        var14.free();
                     }
                  }
               }

               if (!var2) {
                  LockSupport.parkNanos(2000000L);
               }
            }
         } finally {
            if (this.closed) {
               this.freeAll();
            }
         }
      }

      @Nullable
      private VideoFrames.Frame decode(int var1) {
         ByteBuffer var2 = MemoryUtil.memAlloc(this.size[var1]);

         try {
            long var3 = this.offset[var1];

            while (var2.hasRemaining()) {
               int var5 = this.channel.read(var2, var3);
               if (var5 < 0) {
                  return null;
               }

               var3 += var5;
            }

            var2.flip();

            ByteBuffer var19;
            try (MemoryStack var6 = MemoryStack.stackPush()) {
               IntBuffer var7 = var6.mallocInt(1);
               IntBuffer var8 = var6.mallocInt(1);
               IntBuffer var9 = var6.mallocInt(1);
               var19 = STBImage.stbi_load_from_memory(var2, var7, var8, var9, 4);
               if (var19 != null && (var7.get(0) != this.width || var8.get(0) != this.height)) {
                  STBImage.stbi_image_free(var19);
                  var19 = null;
               }
            }

            return var19 == null ? null : new VideoFrames.Frame(var19, Backdrop.blur(var19, this.width, this.height, this.down));
         } catch (IOException var17) {
            return null;
         } finally {
            MemoryUtil.memFree(var2);
         }
      }

      void close() {
         this.closed = true;

         try {
            this.channel.close();
         } catch (IOException var2) {
         }

         Thread var1 = this.thread;
         if (var1 == null || !var1.isAlive()) {
            this.freeAll();
         }
      }

      private void freeAll() {
         for (Integer var2 : this.ready.keySet()) {
            VideoFrames.Frame var3 = this.ready.remove(var2);
            if (var3 != null) {
               var3.free();
            }
         }
      }
   }

   private record Frame(ByteBuffer pixels, ByteBuffer blur) {
      void free() {
         STBImage.stbi_image_free(this.pixels);
         MemoryUtil.memFree(this.blur);
      }
   }

   static final class Stats {
      private static final long REPORT_NANOS = 10000000000L;
      private static long since;
      private static long lastCall;
      static int shown;
      static int late;
      static int skipped;
      private static int frames;
      private static int slow;
      private static long worstGap;
      private static long worstUpload;
      private static volatile long worstDecode;

      private Stats() {
      }

      static boolean frame(long var0) {
         long var2 = var0 - lastCall;
         boolean var4 = lastCall == 0L || var2 > 1000000L;
         if (lastCall != 0L && var2 > 1000000L && var2 < 2000000000L) {
            frames++;
            worstGap = Math.max(worstGap, var2);
            if (var2 > 50000000L) {
               slow++;
            }
         }

         if (var4) {
            lastCall = var0;
         }

         if (since != 0L && var2 < 2000000000L) {
            if (var0 - since >= 10000000000L) {
               VideoFrames.LOG
                  .info(
                     "iPod video {} s: {} render frames, {} slower than 50 ms (worst {} ms); {} video frames shown, {} late, {} skipped; slowest upload {} ms, slowest decode {} ms",
                     (var0 - since) / 1000000000L,
                     frames,
                     slow,
                     ms(worstGap),
                     shown,
                     late,
                     skipped,
                     ms(worstUpload),
                     ms(worstDecode)
                  );
               reset(var0);
            }
         } else {
            reset(var0);
         }

         return var4;
      }

      static void upload(long var0) {
         worstUpload = Math.max(worstUpload, var0);
      }

      static void decode(long var0) {
         if (var0 > worstDecode) {
            worstDecode = var0;
         }
      }

      private static String ms(long var0) {
         return String.format(Locale.ROOT, "%.1f", var0 / 1000000.0);
      }

      private static void reset(long var0) {
         since = var0;
         frames = 0;
         slow = 0;
         shown = 0;
         late = 0;
         skipped = 0;
         worstGap = 0L;
         worstUpload = 0L;
         worstDecode = 0L;
      }
   }
}
