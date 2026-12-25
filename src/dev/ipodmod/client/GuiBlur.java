package dev.ipodmod.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL14;

final class GuiBlur {
   private static final float RADIUS = 6.0F;
   private static TextureTarget half;
   private static TextureTarget quarter;
   private static TextureTarget quarter2;
   private static PostPass[] passes;
   private static boolean failed;
   private static int forW;
   private static int forH;

   private GuiBlur() {
   }

   static boolean available() {
      return !failed;
   }

   static void draw(GuiGraphics g, int guiW, int guiH, float alpha) {
      if (!failed && !(alpha <= 0.004F)) {
         Minecraft mc = Minecraft.m_91087_();
         RenderTarget main = mc.m_91385_();
         g.m_280262_();
         int filter = main.f_83922_;

         try {
            prepare(mc, main);
            main.m_83936_(9729);

            for (PostPass p : passes) {
               p.m_110065_(0.0F);
            }
         } catch (Exception e) {
            failed = true;
            LogUtils.getLogger().warn("iPod: no blur behind the song list", e);
         } finally {
            main.m_83936_(filter);
         }

         main.m_83947_(true);
         if (!failed) {
            Matrix4f m = g.m_280168_().m_85850_().m_252922_();
            RenderSystem.setShader(GameRenderer::m_172817_);
            RenderSystem.setShaderTexture(0, quarter.m_83975_());
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(SourceFactor.CONSTANT_ALPHA, DestFactor.ONE_MINUS_CONSTANT_ALPHA, SourceFactor.ZERO, DestFactor.ONE);
            GL14.glBlendColor(0.0F, 0.0F, 0.0F, Math.min(1.0F, alpha));
            RenderSystem.disableDepthTest();
            BufferBuilder b = Tesselator.m_85913_().m_85915_();
            b.m_166779_(Mode.QUADS, DefaultVertexFormat.f_85817_);
            b.m_252986_(m, 0.0F, 0.0F, 0.0F).m_7421_(0.0F, 1.0F).m_5752_();
            b.m_252986_(m, 0.0F, guiH, 0.0F).m_7421_(0.0F, 0.0F).m_5752_();
            b.m_252986_(m, guiW, guiH, 0.0F).m_7421_(1.0F, 0.0F).m_5752_();
            b.m_252986_(m, guiW, 0.0F, 0.0F).m_7421_(1.0F, 1.0F).m_5752_();
            BufferUploader.m_231202_(b.m_231175_());
            GL14.glBlendColor(0.0F, 0.0F, 0.0F, 0.0F);
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
         }
      }
   }

   private static void prepare(Minecraft mc, RenderTarget main) throws Exception {
      int w = main.f_83915_;
      int h = main.f_83916_;
      if (passes == null) {
         half = new TextureTarget(Math.max(1, w / 2), Math.max(1, h / 2), false, Minecraft.f_91002_);
         quarter = new TextureTarget(Math.max(1, w / 4), Math.max(1, h / 4), false, Minecraft.f_91002_);
         quarter2 = new TextureTarget(Math.max(1, w / 4), Math.max(1, h / 4), false, Minecraft.f_91002_);
         ResourceManager rm = mc.m_91098_();
         passes = new PostPass[]{
            new PostPass(rm, "blur", main, half),
            new PostPass(rm, "blur", half, quarter),
            new PostPass(rm, "blur", quarter, quarter2),
            new PostPass(rm, "blur", quarter2, quarter),
            new PostPass(rm, "blur", quarter, quarter2),
            new PostPass(rm, "blur", quarter2, quarter)
         };

         for (int i = 0; i < passes.length; i++) {
            boolean across = i % 2 == 0;
            passes[i].m_110074_().m_108960_("BlurDir").m_7971_(across ? 1.0F : 0.0F, across ? 0.0F : 1.0F);
            passes[i].m_110074_().m_108960_("Radius").m_5985_(i < 2 ? 1.0F : 6.0F);
         }

         forW = -1;
      }

      if (w != forW || h != forH) {
         forW = w;
         forH = h;
         half.m_83941_(Math.max(1, w / 2), Math.max(1, h / 2), Minecraft.f_91002_);
         quarter.m_83941_(Math.max(1, w / 4), Math.max(1, h / 4), Minecraft.f_91002_);
         quarter2.m_83941_(Math.max(1, w / 4), Math.max(1, h / 4), Minecraft.f_91002_);

         for (TextureTarget t : new TextureTarget[]{half, quarter, quarter2}) {
            t.m_83931_(0.0F, 0.0F, 0.0F, 1.0F);
            t.m_83936_(9729);
         }

         for (PostPass p : passes) {
            p.m_253214_(new Matrix4f().setOrtho(0.0F, p.f_110053_.f_83915_, 0.0F, p.f_110053_.f_83916_, 0.1F, 1000.0F));
         }
      }
   }
}
