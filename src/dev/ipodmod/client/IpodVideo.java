package dev.ipodmod.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.logging.LogUtils;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;

final class IpodVideo {
   private static final Logger LOG = LogUtils.getLogger();
   static final ResourceLocation TEXTURE = new ResourceLocation("ipodmod", "dynamic/ipod_video");
   static final ResourceLocation BLUR = new ResourceLocation("ipodmod", "dynamic/ipod_video_blur");
   private static final ResourceLocation CLIP = new ResourceLocation("ipodmod", "video/menu_loop.ipv");
   private static final int LOOKAHEAD = 4;
   private static final long IDLE_STOP_NANOS = 2000000000L;
   private static final long UNUSED_CLOSE_NANOS = 5000000000L;
   private static final int BLUR_DOWN = 4;
   private static final int[] BLUR_RADII = new int[]{4, 4, 3};
   private static final Map<String, IpodVideo.Clip> CLIPS = new HashMap<>();
   @Nullable
   private static IpodVideo.Clip last;
   private static int made;
   private static long sweptAt;
   static boolean frozen;
   private static int uploads;
   private static int late;
   private static long decodeNanos;
   private static long decodes;

   private IpodVideo() {
   }

   @Nullable
   static ResourceLocation frame() {
      Backgrounds.Source var0 = Backgrounds.clipFor(Ipods.viewing());
      String var1 = var0 == null ? "" : var0.key();
      IpodVideo.Clip var2 = CLIPS.get(var1);
      if (var2 == null) {
         var2 = var1.isEmpty()
            ? new IpodVideo.Clip(null, TEXTURE, BLUR)
            : new IpodVideo.Clip(
               var0, new ResourceLocation("ipodmod", "dynamic/ipod_video_" + made), new ResourceLocation("ipodmod", "dynamic/ipod_video_" + made + "_blur")
            );
         made++;
         CLIPS.put(var1, var2);
      }

      long var3 = System.nanoTime();
      ResourceLocation var5 = var2.frame(var3);
      if (var5 == null && !var2.failed && last != null && last != var2 && !last.closed && last.shown >= 0) {
         // the new one is still being read: until then the one before stays
         last.usedAt = var3;
         var5 = last.textureId;
      } else {
         last = var2;
      }

      if (var3 - sweptAt > 1000000000L) {
         sweptAt = var3;
         Iterator var6 = CLIPS.values().iterator();

         while (var6.hasNext()) {
            IpodVideo.Clip var7 = (IpodVideo.Clip)var6.next();
            if (var7 != var2 && var3 - var7.usedAt > 5000000000L) {
               var7.close();
               var6.remove();
            }
         }
      }

      return var5;
   }

   private static InputStream open(ResourceLocation var0) throws IOException {
      Optional var1 = Minecraft.m_91087_().m_91098_().m_213713_(var0);
      if (var1.isEmpty()) {
         throw new FileNotFoundException(var0.toString());
      } else {
         return ((Resource)var1.get()).m_215507_();
      }
   }

   @Nullable
   static ResourceLocation blur() {
      return last != null ? last.blur() : null;
   }

   static String stats() {
      return String.format(
         Locale.ROOT, "video: %d frames shown, %d late, decode+blur %.2f ms avg", uploads, late, decodes == 0L ? 0.0 : decodeNanos / 1000000.0 / decodes
      );
   }

   static void resetStats() {
      late = 0;
      uploads = 0;
      decodes = 0L;
      decodeNanos = 0L;
   }

   private static void upload(IpodVideo.FrameTexture var0, ByteBuffer var1, int var2, int var3) {
      var0.m_117966_();
      GlStateManager._pixelStore(3314, 0);
      GlStateManager._pixelStore(3316, 0);
      GlStateManager._pixelStore(3315, 0);
      GlStateManager._pixelStore(3317, 4);
      GlStateManager._texSubImage2D(3553, 0, 0, 0, var2, var3, 6408, 5121, MemoryUtil.memAddress(var1));
   }

   private static void blurRows(float[] var0, float[] var1, int var2, int var3, int var4) {
      float var5 = 1.0F / (2 * var4 + 1);

      for (int var6 = 0; var6 < var3; var6++) {
         int var7 = var6 * var2;
         float var8 = 0.0F;

         for (int var9 = -var4; var9 <= var4; var9++) {
            var8 += var0[var7 + Mth.m_14045_(var9, 0, var2 - 1)];
         }

         for (int var10 = 0; var10 < var2; var10++) {
            var1[var7 + var10] = var8 * var5;
            var8 += var0[var7 + Math.min(var2 - 1, var10 + var4 + 1)] - var0[var7 + Math.max(0, var10 - var4)];
         }
      }
   }

   /** Row by row, all columns at once: the same sums as going down one column after the other, but in the order of the memory. */
   private static void blurColumns(float[] var0, float[] var1, float[] sums, int var2, int var3, int var4) {
      float var5 = 1.0F / (2 * var4 + 1);
      Arrays.fill(sums, 0, var2, 0.0F);

      for (int var8 = -var4; var8 <= var4; var8++) {
         int row = Mth.m_14045_(var8, 0, var3 - 1) * var2;

         for (int var6 = 0; var6 < var2; var6++) {
            sums[var6] += var0[row + var6];
         }
      }

      for (int var9 = 0; var9 < var3; var9++) {
         int row = var9 * var2;
         int in = Math.min(var3 - 1, var9 + var4 + 1) * var2;
         int out = Math.max(0, var9 - var4) * var2;

         for (int var6 = 0; var6 < var2; var6++) {
            var1[row + var6] = sums[var6] * var5;
            sums[var6] += var0[in + var6] - var0[out + var6];
         }
      }
   }

   private static final class Clip {
      @Nullable
      private Backgrounds.Source source;
      private final ResourceLocation textureId;
      private final ResourceLocation blurId;
      /** The file has been read (by the decoder, so that the game never waits for it). */
      private volatile boolean loaded;
      private volatile boolean failed;
      private int count;
      private int width;
      private int height;
      private int blurW;
      private int blurH;
      private double fps;
      @Nullable
      private volatile ByteBuffer data;
      private int[] offset;
      private int[] size;
      @Nullable
      private IpodVideo.FrameTexture texture;
      @Nullable
      private IpodVideo.FrameTexture blurTexture;
      private long clockNanos;
      private long lastFrameNanos;
      private int shown = -1;
      long usedAt;
      private volatile int wanted;
      private volatile long lastRequestNanos;
      private volatile boolean closed;
      @Nullable
      private Thread decoder;
      private final ConcurrentHashMap<Integer, IpodVideo.Frame> ready = new ConcurrentHashMap<>();
      /** Red, green, blue, and one to blur into; only the decoder uses them, for one frame after the other. */
      private float[][] planes;
      private float[] sums;

      Clip(@Nullable Backgrounds.Source var1, ResourceLocation var2, ResourceLocation var3) {
         this.source = var1;
         this.textureId = var2;
         this.blurId = var3;
      }

      @Nullable
      ResourceLocation frame(long var1) {
         this.usedAt = var1;
         if (this.failed) {
            return null;
         }

         this.lastRequestNanos = var1;
         if (!this.loaded) {
            this.startDecoder();
            return null;
         }

         if (this.texture == null) {
            this.makeTextures();
         }

         if (this.shown < 0) {
            this.clockNanos = 0L; // it starts with its first picture, however long that takes
         } else if (!IpodVideo.frozen && var1 != this.lastFrameNanos) {
            this.clockNanos = this.clockNanos + Math.min(var1 - this.lastFrameNanos, 100000000L);
         }

         this.lastFrameNanos = var1;
         int var3 = (int)((long)(this.clockNanos * this.fps / 1.0E9) % this.count);
         this.wanted = var3;
         this.startDecoder();
         if (var3 != this.shown) {
            IpodVideo.Frame var4 = this.ready.remove(var3);
            if (var4 != null) {
               IpodVideo.upload(this.texture, var4.pixels(), this.width, this.height);
               IpodVideo.upload(this.blurTexture, var4.blur(), this.blurW, this.blurH);
               var4.free();
               this.shown = var3;
               IpodVideo.uploads++;
            } else {
               IpodVideo.late++;
            }
         }

         return this.shown >= 0 ? this.textureId : null;
      }

      @Nullable
      ResourceLocation blur() {
         return this.shown >= 0 ? this.blurId : null;
      }

      void close() {
         this.closed = true;
         Thread var1 = this.decoder;
         boolean var2 = true;
         if (var1 != null) {
            try {
               var1.join(500L);
            } catch (InterruptedException var4) {
               Thread.currentThread().interrupt();
            }

            var2 = !var1.isAlive();
         }

         this.decoder = null;
         this.freeReady();
         synchronized (this) {
            if (this.data != null && var2) {
               MemoryUtil.memFree(this.data);
            }

            this.data = null;
         }

         TextureManager var3 = Minecraft.m_91087_().m_91097_();
         if (this.texture != null) {
            var3.m_118513_(this.textureId);
            this.texture = null;
         }

         if (this.blurTexture != null) {
            var3.m_118513_(this.blurId);
            this.blurTexture = null;
         }
      }

      private boolean load() {
         if (this.source != null) {
            try (InputStream var11 = this.source.file() != null ? Files.newInputStream(this.source.file()) : IpodVideo.open(this.source.resource())) {
               this.read(var11);
               return true;
            } catch (Exception var10) {
               IpodVideo.LOG.warn("iPod background {} unavailable, using the built-in one", this.source, var10);
               this.source = null;
            }
         }

         try (InputStream var2 = IpodVideo.open(IpodVideo.CLIP)) {
            this.read(var2);
            return true;
         } catch (Exception var8) {
            IpodVideo.LOG.warn("iPod menu video unavailable", var8);
            return false;
         }
      }

      private void read(InputStream var1) throws Exception {
         DataInputStream var2 = new DataInputStream(new BufferedInputStream(var1, 65536));
         if (var2.readInt() != 1230001713) {
            throw new IllegalStateException("not an IPV1 clip");
         }

         int var3 = var2.readInt();
         int var4 = var2.readInt();
         int var5 = var2.readInt();
         double var6 = var2.readInt() / 1000.0;
         if (var3 > 0 && var4 > 0 && var5 > 0 && !(var6 <= 0.0)) {
            int[] var8 = new int[var3];
            int[] var9 = new int[var3];
            int var10 = 0;

            for (int var11 = 0; var11 < var3; var11++) {
               var9[var11] = var2.readInt();
               var8[var11] = var10;
               var10 += var9[var11];
            }

            ByteBuffer var16 = MemoryUtil.memAlloc(var10);

            try {
               byte[] var12 = new byte[65536];
               int var13 = var10;

               while (var13 > 0) {
                  int var14 = var2.read(var12, 0, Math.min(var12.length, var13));
                  if (var14 < 0) {
                     throw new IllegalStateException("clip cut short");
                  }

                  var16.put(var12, 0, var14);
                  var13 -= var14;
               }

               var16.flip();
            } catch (Exception var15) {
               MemoryUtil.memFree(var16);
               throw var15;
            }

            this.count = var3;
            this.width = var4;
            this.height = var5;
            this.fps = var6;
            this.offset = var8;
            this.size = var9;
            this.blurW = (this.width + 4 - 1) / 4;
            this.blurH = (this.height + 4 - 1) / 4;
            this.planes = new float[4][this.blurW * this.blurH];
            this.sums = new float[this.blurW];

            synchronized (this) {
               if (this.closed) {
                  MemoryUtil.memFree(var16);
               } else {
                  this.data = var16;
               }
            }
         } else {
            throw new IllegalStateException("empty clip");
         }
      }

      private void makeTextures() {
         this.texture = new IpodVideo.FrameTexture(this.width, this.height);
         this.blurTexture = new IpodVideo.FrameTexture(this.blurW, this.blurH);
         Minecraft.m_91087_().m_91097_().m_118495_(this.textureId, this.texture);
         Minecraft.m_91087_().m_91097_().m_118495_(this.blurId, this.blurTexture);
      }

      @Nullable
      private IpodVideo.Frame decode(int var1) {
         ByteBuffer var2 = this.data;
         if (var2 == null) {
            return null;
         }

         long var3 = System.nanoTime();
         ByteBuffer var5 = MemoryUtil.memSlice(var2, this.offset[var1], this.size[var1]);

         ByteBuffer var6;
         try (MemoryStack var7 = MemoryStack.stackPush()) {
            IntBuffer var8 = var7.mallocInt(1);
            IntBuffer var9 = var7.mallocInt(1);
            IntBuffer var10 = var7.mallocInt(1);
            var6 = STBImage.stbi_load_from_memory(var5, var8, var9, var10, 4);
            if (var6 != null && (var8.get(0) != this.width || var9.get(0) != this.height)) {
               STBImage.stbi_image_free(var6);
               var6 = null;
            }
         }

         if (var6 == null) {
            return null;
         }

         ByteBuffer var13 = this.blurred(var6);
         IpodVideo.decodeNanos = IpodVideo.decodeNanos + (System.nanoTime() - var3);
         IpodVideo.decodes++;
         return new IpodVideo.Frame(var6, var13);
      }

      private ByteBuffer blurred(ByteBuffer var1) {
         int var2 = this.blurW;
         int var3 = this.blurH;
         int var4 = this.width;
         int var5 = this.height;
         float[] var6 = this.planes[0];
         float[] var7 = this.planes[1];
         float[] var8 = this.planes[2];
         float[] var21 = this.planes[3];
         long from = MemoryUtil.memAddress(var1);

         for (int var9 = 0; var9 < var3; var9++) {
            int var10 = var9 * 4;
            int var11 = Math.min(var5, var10 + 4);

            for (int var12 = 0; var12 < var2; var12++) {
               int var13 = var12 * 4;
               int var14 = Math.min(var4, var13 + 4);
               int var15 = 0;
               int var16 = 0;
               int var17 = 0;

               for (int var18 = var10; var18 < var11; var18++) {
                  long at = from + (var18 * var4 + var13) * 4L;

                  for (int var20 = var13; var20 < var14; var20++) {
                     int rgba = MemoryUtil.memGetInt(at);
                     var15 += rgba & 255;
                     var16 += rgba >> 8 & 255;
                     var17 += rgba >> 16 & 255;
                     at += 4L;
                  }
               }

               float var32 = (var11 - var10) * (var14 - var13);
               int var33 = var9 * var2 + var12;
               var6[var33] = var15 / var32;
               var7[var33] = var16 / var32;
               var8[var33] = var17 / var32;
            }
         }

         for (int c = 0; c < 3; c++) {
            for (int var31 : IpodVideo.BLUR_RADII) {
               IpodVideo.blurRows(this.planes[c], var21, var2, var3, var31);
               IpodVideo.blurColumns(var21, this.planes[c], this.sums, var2, var3, var31);
            }
         }

         ByteBuffer var23 = MemoryUtil.memAlloc(var2 * var3 * 4);
         long to = MemoryUtil.memAddress(var23);

         for (int var25 = 0; var25 < var2 * var3; var25++) {
            int rgba = Math.round(var6[var25]) & 255 | (Math.round(var7[var25]) & 255) << 8 | (Math.round(var8[var25]) & 255) << 16 | 0xFF000000;
            MemoryUtil.memPutInt(to + var25 * 4L, rgba);
         }

         return var23;
      }

      private void startDecoder() {
         Thread var1 = this.decoder;
         if (!this.closed && (var1 == null || !var1.isAlive())) {
            var1 = new Thread(this::decodeLoop, "iPod video decoder");
            var1.setDaemon(true);
            var1.setPriority(4);
            this.decoder = var1;
            var1.start();
         }
      }

      private void decodeLoop() {
         try {
            if (!this.loaded) {
               if (!this.load()) {
                  this.failed = true;
                  return;
               }

               this.loaded = true;
            }

            while (!this.closed && System.nanoTime() - this.lastRequestNanos < 2000000000L) {
               int var1 = this.wanted;
               int var2 = this.count;
               boolean var3 = false;
               int var4 = 0;

               while (true) {
                  if (var4 < 4) {
                     int var5 = (var1 + var4) % var2;
                     if (this.ready.containsKey(var5)) {
                        var4++;
                        continue;
                     }

                     IpodVideo.Frame var6 = this.decode(var5);
                     if (var6 != null) {
                        if (this.closed) {
                           var6.free();
                           return;
                        }

                        IpodVideo.Frame var7 = this.ready.put(var5, var6);
                        if (var7 != null) {
                           var7.free();
                        }
                     }

                     var3 = true;
                  }

                  for (Integer var12 : this.ready.keySet()) {
                     if (Math.floorMod(var12 - var1, var2) >= 4) {
                        IpodVideo.Frame var13 = this.ready.remove(var12);
                        if (var13 != null) {
                           var13.free();
                        }
                     }
                  }

                  if (!var3) {
                     LockSupport.parkNanos(2000000L);
                  }
                  break;
               }
            }
         } finally {
            this.freeReady();
         }
      }

      private void freeReady() {
         for (Integer var2 : this.ready.keySet()) {
            IpodVideo.Frame var3 = this.ready.remove(var2);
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

   private static final class FrameTexture extends AbstractTexture {
      FrameTexture(int var1, int var2) {
         TextureUtil.prepareImage(this.m_117963_(), 0, var1, var2);
      }

      @Override
      public void m_6704_(ResourceManager var1) {
      }
   }
}
