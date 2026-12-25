package dev.ipodmod.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL40;

final class Supersampler {
   static final int FACTOR = 2;
   static final int SAMPLES = 4;
   static boolean enabled = true;
   @Nullable
   private static TextureTarget target;
   private static int msFbo = -1;
   private static int msColor = -1;
   private static int msDepth = -1;
   private static int msWidth;
   private static int msHeight;
   private static boolean msUnavailable;
   private static boolean multisampled;
   private static final Supersampler.Batching BUFFERS = new Supersampler.Batching();
   private static boolean active;
   /** Its pictures take a lot of the graphics card's memory (250 MB at 1920x1080): given back when no iPod is in the hand. */
   private static final long KEEP = 20000000000L;
   private static long usedAt;

   private Supersampler() {
   }

   @Nullable
   static MultiBufferSource begin() {
      if (enabled && !active) {
         try {
            Window w = Minecraft.m_91087_().m_91268_();
            int tw = w.m_85441_() * 2;
            int th = w.m_85442_() * 2;
            if (tw > 0 && th > 0) {
               if (target == null || target.f_83915_ != tw || target.f_83916_ != th) {
                  if (target != null) {
                     target.m_83930_();
                  }

                  target = new TextureTarget(tw, th, true, Minecraft.f_91002_);
                  target.m_83936_(9729);
               }

               multisampled = multisample(tw, th);
               if (multisampled) {
                  GL30.glBindFramebuffer(36160, msFbo);
                  RenderSystem.viewport(0, 0, tw, th);
                  RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
                  RenderSystem.clearDepth(1.0);
                  RenderSystem.clear(16640, Minecraft.f_91002_);
               } else {
                  target.m_83931_(0.0F, 0.0F, 0.0F, 0.0F);
                  target.m_83954_(Minecraft.f_91002_);
                  target.m_83947_(true);
               }

               active = true;
               usedAt = System.nanoTime();
               return BUFFERS;
            } else {
               return null;
            }
         } catch (Throwable t) {
            enabled = false;
            Minecraft.m_91087_().m_91385_().m_83947_(true);
            return null;
         }
      } else {
         return null;
      }
   }

   static void freeUnused() {
      if (target != null && !active && System.nanoTime() - usedAt > KEEP) {
         target.m_83930_();
         target = null;
         freeMultisample();
      }
   }

   static void end() {
      if (active && target != null) {
         active = false;
         RenderTarget main = Minecraft.m_91087_().m_91385_();

         try {
            BUFFERS.endBatch();
            if (multisampled) {
               GL30.glBindFramebuffer(36008, msFbo);
               GL30.glBindFramebuffer(36009, target.f_83920_);
               GL30.glBlitFramebuffer(0, 0, msWidth, msHeight, 0, 0, msWidth, msHeight, 16384, 9728);
            }

            main.m_83947_(true);
            Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
            VertexSorting sorting = RenderSystem.getVertexSorting();
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA);
            target.m_83957_(main.f_83915_, main.f_83916_, false);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.setProjectionMatrix(projection, sorting);
         } catch (Throwable t) {
            enabled = false;
            BUFFERS.discard();
            main.m_83947_(true);
         }
      }
   }

   static boolean isActive() {
      return active;
   }

   static void sampleShaded(Runnable draw) {
      if (active && multisampled) {
         BUFFERS.endBatch();
         GL11.glEnable(35894);
         GL40.glMinSampleShading(1.0F);

         try {
            draw.run();
            BUFFERS.endBatch();
         } finally {
            GL11.glDisable(35894);
         }
      } else {
         draw.run();
      }
   }

   private static boolean multisample(int tw, int th) {
      if (msUnavailable) {
         return false;
      }

      if (msFbo >= 0 && msWidth == tw && msHeight == th) {
         return true;
      }

      freeMultisample();
      int samples = Math.min(4, GL11.glGetInteger(36183));
      if (samples >= 2 && GL.getCapabilities().OpenGL40) {
         msColor = GL30.glGenRenderbuffers();
         GL30.glBindRenderbuffer(36161, msColor);
         GL30.glRenderbufferStorageMultisample(36161, samples, 32856, tw, th);
         msDepth = GL30.glGenRenderbuffers();
         GL30.glBindRenderbuffer(36161, msDepth);
         GL30.glRenderbufferStorageMultisample(36161, samples, 33190, tw, th);
         GL30.glBindRenderbuffer(36161, 0);
         msFbo = GL30.glGenFramebuffers();
         GL30.glBindFramebuffer(36160, msFbo);
         GL30.glFramebufferRenderbuffer(36160, 36064, 36161, msColor);
         GL30.glFramebufferRenderbuffer(36160, 36096, 36161, msDepth);
         boolean complete = GL30.glCheckFramebufferStatus(36160) == 36053;
         Minecraft.m_91087_().m_91385_().m_83947_(true);
         msWidth = tw;
         msHeight = th;
         if (!complete) {
            freeMultisample();
            msUnavailable = true;
         }

         return complete;
      } else {
         msUnavailable = true;
         return false;
      }
   }

   private static void freeMultisample() {
      if (msFbo >= 0) {
         GL30.glDeleteFramebuffers(msFbo);
      }

      if (msColor >= 0) {
         GL30.glDeleteRenderbuffers(msColor);
      }

      if (msDepth >= 0) {
         GL30.glDeleteRenderbuffers(msDepth);
      }

      msFbo = msColor = msDepth = -1;
      msWidth = msHeight = 0;
   }

   static boolean isMultisampled() {
      return msFbo >= 0;
   }

   static final class Batching implements MultiBufferSource {
      private final Map<RenderType, BufferBuilder> pool = new HashMap<>();
      private final Map<RenderType, BufferBuilder> open = new LinkedHashMap<>();
      static boolean batching = true;

      @Override
      public VertexConsumer m_6299_(RenderType type) {
         BufferBuilder b = this.open.get(type);
         if (b == null) {
            if (!batching) {
               this.endBatch();
            }

            b = this.pool.computeIfAbsent(type, t -> new BufferBuilder(t.m_110507_()));
            b.m_166779_(type.m_173186_(), type.m_110508_());
            this.open.put(type, b);
         }

         return b;
      }

      void endBatch() {
         for (Entry<RenderType, BufferBuilder> e : this.open.entrySet()) {
            e.getKey().m_276775_(e.getValue(), RenderSystem.getVertexSorting());
         }

         this.open.clear();
      }

      void discard() {
         for (BufferBuilder b : this.open.values()) {
            b.m_85730_();
         }

         this.open.clear();
      }
   }
}
