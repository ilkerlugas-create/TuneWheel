package dev.ipodmod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

final class GuiGlass {
   private static float px = 0.5F;
   private static float[] xs = new float[96];
   private static float[] ys = new float[96];
   private static float[] ox = new float[96];
   private static float[] oy = new float[96];
   private static int n;
   private static float cx;
   private static float cy;

   private GuiGlass() {
   }

   static void rect(GuiGraphics g, float x0, float y0, float x1, float y1, float r, int argb) {
      rect(g, x0, y0, x1, y1, r, argb, argb);
   }

   static void rect(GuiGraphics g, float x0, float y0, float x1, float y1, float r, int top, int bottom) {
      if ((top | bottom) >>> 24 != 0 && !(x1 <= x0) && !(y1 <= y0)) {
         roundRect(x0, y0, x1, y1, r);
         fill(g, top, bottom, y0, y1);
      }
   }

   static void stroke(GuiGraphics g, float x0, float y0, float x1, float y1, float r, int top, int bottom) {
      if ((top | bottom) >>> 24 != 0 && !(x1 <= x0) && !(y1 <= y0)) {
         roundRect(x0, y0, x1, y1, r);
         edge(g, top, bottom, y0, y1);
      }
   }

   static void shadow(GuiGraphics g, float x0, float y0, float x1, float y1, float r, float spread, int argb) {
      if (argb >>> 24 != 0) {
         roundRect(x0, y0, x1, y1, r);
         halo(g, argb, spread);
      }
   }

   static void circle(GuiGraphics g, float x, float y, float r, int argb) {
      if (argb >>> 24 != 0 && !(r <= 0.0F)) {
         n = 0;
         int seg = Mth.m_14045_((int)Math.ceil((Math.PI * 2) * r / px / 5.0), 16, 72);

         for (int i = 0; i < seg; i++) {
            double a = (Math.PI * 2) * i / seg;
            add(x + r * (float)Math.cos(a), y + r * (float)Math.sin(a));
         }

         fill(g, argb, argb, y - r, y + r);
      }
   }

   static void poly(GuiGraphics g, int argb, float... pts) {
      if (argb >>> 24 != 0) {
         n = 0;

         for (int i = 0; i + 1 < pts.length; i += 2) {
            add(pts[i], pts[i + 1]);
         }

         fill(g, argb, argb, 0.0F, 1.0F);
      }
   }

   static void hairline(GuiGraphics g, float x0, float x1, float y, int argb) {
      if (argb >>> 24 != 0 && !(x1 <= x0)) {
         Matrix4f m = g.m_280168_().m_85850_().m_252922_();
         begin(g);
         BufferBuilder b = Tesselator.m_85913_().m_85915_();
         b.m_166779_(Mode.TRIANGLES, DefaultVertexFormat.f_85815_);
         int a = argb >>> 24;
         int r = argb >> 16 & 0xFF;
         int gr = argb >> 8 & 0xFF;
         int bl = argb & 0xFF;
         b.m_252986_(m, x0, y, 0.0F).m_6122_(r, gr, bl, a).m_5752_();
         b.m_252986_(m, x0, y + px, 0.0F).m_6122_(r, gr, bl, a).m_5752_();
         b.m_252986_(m, x1, y + px, 0.0F).m_6122_(r, gr, bl, a).m_5752_();
         b.m_252986_(m, x0, y, 0.0F).m_6122_(r, gr, bl, a).m_5752_();
         b.m_252986_(m, x1, y + px, 0.0F).m_6122_(r, gr, bl, a).m_5752_();
         b.m_252986_(m, x1, y, 0.0F).m_6122_(r, gr, bl, a).m_5752_();
         BufferUploader.m_231202_(b.m_231175_());
         end();
      }
   }

   static void image(
      GuiGraphics g, ResourceLocation texture, float x0, float y0, float x1, float y1, float r, float u0, float v0, float u1, float v1, float alpha
   ) {
      if (!(alpha <= 0.004F) && !(x1 <= x0) && !(y1 <= y0)) {
         roundRect(x0, y0, x1, y1, r);
         miters();
         Matrix4f m = g.m_280168_().m_85850_().m_252922_();
         begin(g);
         RenderSystem.setShader(GameRenderer::m_172820_);
         RenderSystem.setShaderTexture(0, texture);
         BufferBuilder b = Tesselator.m_85913_().m_85915_();
         b.m_166779_(Mode.TRIANGLES, DefaultVertexFormat.f_85819_);
         int a = Math.round(255.0F * Mth.m_14036_(alpha, 0.0F, 1.0F));
         float h = px / 2.0F;
         float su = (u1 - u0) / (x1 - x0);
         float sv = (v1 - v0) / (y1 - y0);

         for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float ix = xs[i] - ox[i] * h;
            float iy = ys[i] - oy[i] * h;
            float jx = xs[j] - ox[j] * h;
            float jy = ys[j] - oy[j] * h;
            float qx = xs[i] + ox[i] * h;
            float qy = ys[i] + oy[i] * h;
            float kx = xs[j] + ox[j] * h;
            float ky = ys[j] + oy[j] * h;
            texVertex(b, m, cx, cy, x0, y0, u0, v0, su, sv, a);
            texVertex(b, m, ix, iy, x0, y0, u0, v0, su, sv, a);
            texVertex(b, m, jx, jy, x0, y0, u0, v0, su, sv, a);
            texVertex(b, m, ix, iy, x0, y0, u0, v0, su, sv, a);
            texVertex(b, m, qx, qy, x0, y0, u0, v0, su, sv, 0);
            texVertex(b, m, kx, ky, x0, y0, u0, v0, su, sv, 0);
            texVertex(b, m, ix, iy, x0, y0, u0, v0, su, sv, a);
            texVertex(b, m, kx, ky, x0, y0, u0, v0, su, sv, 0);
            texVertex(b, m, jx, jy, x0, y0, u0, v0, su, sv, a);
         }

         BufferUploader.m_231202_(b.m_231175_());
         end();
      }
   }

   private static void texVertex(BufferBuilder b, Matrix4f m, float x, float y, float x0, float y0, float u0, float v0, float su, float sv, int a) {
      b.m_252986_(m, x, y, 0.0F).m_7421_(u0 + (x - x0) * su, v0 + (y - y0) * sv).m_6122_(255, 255, 255, a).m_5752_();
   }

   static boolean smoothText() {
      return IpodFont.ok();
   }

   static float textWidth(String s, float em, boolean bold) {
      return IpodFont.advance(s, bold, false) * em / IpodFont.px(false);
   }

   static void text(GuiGraphics g, String s, float x, float baseline, float em, boolean bold, int argb) {
      if (argb >>> 24 != 0 && !s.isEmpty()) {
         IpodFont.begin();
         int count = s.codePointCount(0, s.length());
         IpodFont.Glyph[] glyphs = new IpodFont.Glyph[count];
         int i = 0;

         for (int k = 0; i < s.length(); k++) {
            int cp = s.codePointAt(i);
            glyphs[k] = IpodFont.glyph(cp, bold, false);
            i += Character.charCount(cp);
         }

         IpodFont.flush();
         Matrix4f m = g.m_280168_().m_85850_().m_252922_();
         begin(g);
         RenderSystem.setShader(GameRenderer::m_172820_);
         RenderSystem.setShaderTexture(0, IpodFont.ATLAS);
         BufferBuilder b = Tesselator.m_85913_().m_85915_();
         b.m_166779_(Mode.QUADS, DefaultVertexFormat.f_85819_);
         int a = argb >>> 24;
         int r = argb >> 16 & 0xFF;
         int gr = argb >> 8 & 0xFF;
         int bl = argb & 0xFF;
         float k = em / IpodFont.px(false);
         float pen = x;

         for (IpodFont.Glyph gl : glyphs) {
            if (!gl.blank()) {
               float x0 = pen + gl.x() * k;
               float y0 = baseline + gl.y() * k;
               float x1 = x0 + gl.w() * k;
               float y1 = y0 + gl.h() * k;
               b.m_252986_(m, x0, y0, 0.0F).m_7421_(gl.u0(), gl.v0()).m_6122_(r, gr, bl, a).m_5752_();
               b.m_252986_(m, x0, y1, 0.0F).m_7421_(gl.u0(), gl.v1()).m_6122_(r, gr, bl, a).m_5752_();
               b.m_252986_(m, x1, y1, 0.0F).m_7421_(gl.u1(), gl.v1()).m_6122_(r, gr, bl, a).m_5752_();
               b.m_252986_(m, x1, y0, 0.0F).m_7421_(gl.u1(), gl.v0()).m_6122_(r, gr, bl, a).m_5752_();
            }

            pen += gl.advance() * k;
         }

         BufferUploader.m_231202_(b.m_231175_());
         end();
      }
   }

   private static void roundRect(float x0, float y0, float x1, float y1, float r) {
      n = 0;
      r = Math.max(0.0F, Math.min(r, Math.min(x1 - x0, y1 - y0) / 2.0F));
      int seg = r <= 0.0F ? 0 : Mth.m_14045_((int)Math.ceil(r / px / 2.5F) + 2, 3, 16);
      corner(x1 - r, y0 + r, r, -90.0F, 0.0F, seg);
      corner(x1 - r, y1 - r, r, 0.0F, 90.0F, seg);
      corner(x0 + r, y1 - r, r, 90.0F, 180.0F, seg);
      corner(x0 + r, y0 + r, r, 180.0F, 270.0F, seg);
   }

   private static void corner(float x, float y, float r, float a0, float a1, int seg) {
      if (seg == 0) {
         add(x, y);
      } else {
         for (int i = 0; i <= seg; i++) {
            double a = Math.toRadians(a0 + (a1 - a0) * i / seg);
            add(x + r * (float)Math.cos(a), y + r * (float)Math.sin(a));
         }
      }
   }

   private static void add(float x, float y) {
      if (n <= 0 || !(Math.abs(x - xs[n - 1]) < 1.0E-4F) || !(Math.abs(y - ys[n - 1]) < 1.0E-4F)) {
         if (n == xs.length) {
            xs = Arrays.copyOf(xs, n * 2);
            ys = Arrays.copyOf(ys, n * 2);
            ox = Arrays.copyOf(ox, n * 2);
            oy = Arrays.copyOf(oy, n * 2);
         }

         xs[n] = x;
         ys[n] = y;
         n++;
      }
   }

   private static void miters() {
      if (n > 1 && Math.abs(xs[0] - xs[n - 1]) < 1.0E-4F && Math.abs(ys[0] - ys[n - 1]) < 1.0E-4F) {
         n--;
      }

      cx = 0.0F;
      cy = 0.0F;

      for (int i = 0; i < n; i++) {
         cx = cx + xs[i];
         cy = cy + ys[i];
      }

      cx = cx / n;
      cy = cy / n;

      for (int i = 0; i < n; i++) {
         int h = (i + n - 1) % n;
         int j = (i + 1) % n;
         float ax = ys[i] - ys[h];
         float ay = xs[h] - xs[i];
         float la = (float)Math.sqrt(ax * ax + ay * ay);
         float bx = ys[j] - ys[i];
         float by = xs[i] - xs[j];
         float lb = (float)Math.sqrt(bx * bx + by * by);
         if (la < 1.0E-6F) {
            ax = bx;
            ay = by;
            la = lb;
         }

         if (lb < 1.0E-6F) {
            bx = ax;
            by = ay;
            lb = la;
         }

         if (la < 1.0E-6F) {
            ox[i] = 0.0F;
            oy[i] = 0.0F;
         } else {
            ax /= la;
            ay /= la;
            bx /= lb;
            by /= lb;
            if (ax * ((xs[h] + xs[i]) / 2.0F - cx) + ay * ((ys[h] + ys[i]) / 2.0F - cy) < 0.0F) {
               ax = -ax;
               ay = -ay;
            }

            if (bx * ((xs[i] + xs[j]) / 2.0F - cx) + by * ((ys[i] + ys[j]) / 2.0F - cy) < 0.0F) {
               bx = -bx;
               by = -by;
            }

            float d = Math.max(0.25F, 1.0F + ax * bx + ay * by);
            ox[i] = (ax + bx) / d;
            oy[i] = (ay + by) / d;
         }
      }
   }

   private static void fill(GuiGraphics g, int top, int bottom, float y0, float y1) {
      miters();
      if (n >= 3) {
         Matrix4f m = g.m_280168_().m_85850_().m_252922_();
         begin(g);
         BufferBuilder b = Tesselator.m_85913_().m_85915_();
         b.m_166779_(Mode.TRIANGLES, DefaultVertexFormat.f_85815_);
         float h = px / 2.0F;

         for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float ix = xs[i] - ox[i] * h;
            float iy = ys[i] - oy[i] * h;
            float jx = xs[j] - ox[j] * h;
            float jy = ys[j] - oy[j] * h;
            float qx = xs[i] + ox[i] * h;
            float qy = ys[i] + oy[i] * h;
            float kx = xs[j] + ox[j] * h;
            float ky = ys[j] + oy[j] * h;
            vertex(b, m, cx, cy, top, bottom, y0, y1, 1.0F);
            vertex(b, m, ix, iy, top, bottom, y0, y1, 1.0F);
            vertex(b, m, jx, jy, top, bottom, y0, y1, 1.0F);
            vertex(b, m, ix, iy, top, bottom, y0, y1, 1.0F);
            vertex(b, m, qx, qy, top, bottom, y0, y1, 0.0F);
            vertex(b, m, kx, ky, top, bottom, y0, y1, 0.0F);
            vertex(b, m, ix, iy, top, bottom, y0, y1, 1.0F);
            vertex(b, m, kx, ky, top, bottom, y0, y1, 0.0F);
            vertex(b, m, jx, jy, top, bottom, y0, y1, 1.0F);
         }

         BufferUploader.m_231202_(b.m_231175_());
         end();
      }
   }

   private static void edge(GuiGraphics g, int top, int bottom, float y0, float y1) {
      miters();
      if (n >= 3) {
         Matrix4f m = g.m_280168_().m_85850_().m_252922_();
         begin(g);
         BufferBuilder b = Tesselator.m_85913_().m_85915_();
         b.m_166779_(Mode.TRIANGLES, DefaultVertexFormat.f_85815_);

         for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;

            for (int side = -1; side <= 1; side += 2) {
               float ax = xs[i] + side * ox[i] * px;
               float ay = ys[i] + side * oy[i] * px;
               float bx = xs[j] + side * ox[j] * px;
               float by = ys[j] + side * oy[j] * px;
               vertex(b, m, xs[i], ys[i], top, bottom, y0, y1, 1.0F);
               vertex(b, m, ax, ay, top, bottom, y0, y1, 0.0F);
               vertex(b, m, bx, by, top, bottom, y0, y1, 0.0F);
               vertex(b, m, xs[i], ys[i], top, bottom, y0, y1, 1.0F);
               vertex(b, m, bx, by, top, bottom, y0, y1, 0.0F);
               vertex(b, m, xs[j], ys[j], top, bottom, y0, y1, 1.0F);
            }
         }

         BufferUploader.m_231202_(b.m_231175_());
         end();
      }
   }

   private static void halo(GuiGraphics g, int argb, float spread) {
      miters();
      if (n >= 3) {
         Matrix4f m = g.m_280168_().m_85850_().m_252922_();
         begin(g);
         BufferBuilder b = Tesselator.m_85913_().m_85915_();
         b.m_166779_(Mode.TRIANGLES, DefaultVertexFormat.f_85815_);
         int steps = 4;

         for (int s = 0; s < 4; s++) {
            float d0 = spread * s / 4.0F;
            float d1 = spread * (s + 1) / 4.0F;
            float a0 = falloff(s / 4.0F);
            float a1 = falloff((s + 1) / 4.0F);

            for (int i = 0; i < n; i++) {
               int j = (i + 1) % n;
               float ix = xs[i] + ox[i] * d0;
               float iy = ys[i] + oy[i] * d0;
               float jx = xs[j] + ox[j] * d0;
               float jy = ys[j] + oy[j] * d0;
               float qx = xs[i] + ox[i] * d1;
               float qy = ys[i] + oy[i] * d1;
               float kx = xs[j] + ox[j] * d1;
               float ky = ys[j] + oy[j] * d1;
               vertex(b, m, ix, iy, argb, argb, 0.0F, 1.0F, a0);
               vertex(b, m, qx, qy, argb, argb, 0.0F, 1.0F, a1);
               vertex(b, m, kx, ky, argb, argb, 0.0F, 1.0F, a1);
               vertex(b, m, ix, iy, argb, argb, 0.0F, 1.0F, a0);
               vertex(b, m, kx, ky, argb, argb, 0.0F, 1.0F, a1);
               vertex(b, m, jx, jy, argb, argb, 0.0F, 1.0F, a0);
            }
         }

         BufferUploader.m_231202_(b.m_231175_());
         end();
      }
   }

   private static float falloff(float t) {
      float u = 1.0F - t;
      return u * u;
   }

   private static void vertex(BufferBuilder b, Matrix4f m, float x, float y, int top, int bottom, float y0, float y1, float alpha) {
      float t = y1 > y0 ? Mth.m_14036_((y - y0) / (y1 - y0), 0.0F, 1.0F) : 0.0F;
      int a = Math.round(Mth.m_14179_(t, top >>> 24, bottom >>> 24) * alpha);
      int r = Math.round(Mth.m_14179_(t, top >> 16 & 0xFF, bottom >> 16 & 0xFF));
      int gr = Math.round(Mth.m_14179_(t, top >> 8 & 0xFF, bottom >> 8 & 0xFF));
      int bl = Math.round(Mth.m_14179_(t, top & 0xFF, bottom & 0xFF));
      b.m_252986_(m, x, y, 0.0F).m_6122_(r, gr, bl, a).m_5752_();
   }

   private static void begin(GuiGraphics g) {
      g.m_280262_();
      px = (float)(1.0 / Math.max(1.0, Minecraft.m_91087_().m_91268_().m_85449_()));
      RenderSystem.setShader(GameRenderer::m_172811_);
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      RenderSystem.disableCull();
      RenderSystem.disableDepthTest();
   }

   private static void end() {
      RenderSystem.enableCull();
      RenderSystem.enableDepthTest();
   }

   static int mix(int a, int b, float t) {
      t = Mth.m_14036_(t, 0.0F, 1.0F);
      int out = 0;

      for (int s = 0; s < 32; s += 8) {
         int ca = a >>> s & 0xFF;
         int cb = b >>> s & 0xFF;
         out |= Math.round(ca + (cb - ca) * t) << s;
      }

      return out;
   }
}
