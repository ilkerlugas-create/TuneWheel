package dev.ipodmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * The stickers on an iPod: one picture of the front below the screen, laid over the body and the wheel so that it follows
 * their round edges. The picture is made by araclar/sticker/StickerYap.java, the shapes are those of araclar/model_yap.py.
 */
final class IpodStickers {
   private static final ResourceLocation SHEET = new ResourceLocation("ipodmod", "textures/stickers/front.png");
   private static final ResourceLocation ITEM = new ResourceLocation("ipodmod", "textures/stickers/item.png");
   // (these are not in textures/item: the game would put them on the one picture with its blocks, and make those coarser)
   /** What the picture shows of the iPod's front. */
   private static final float X0 = 0.19F;
   private static final float X1 = 0.81F;
   private static final float Y0 = 0.15F;
   private static final float Y1 = 0.56F;
   /** So far above the surface. */
   private static final float LIFT = 0.0008F;
   /** With fewer pixels for the whole iPod there is nothing to be seen of them. */
   private static final float LEAST = 10.0F;
   private static final float FINE = 150.0F;
   /** Across the body: x, z, and the normal's x and z. */
   private static final float[][] BODY = body(0.0055F, 0.0085F, 0.0115F, 0.015F, 0.02F, 0.029F);
   private static final float[][] BODY_FAR = body(0.0085F, 0.029F);
   /** Out from the wheel's middle: the radius, z, and the normal's part to the outside and to the front. */
   private static final float[][] WHEEL = wheel(0.0F, 0.55F, 0.8F, 0.93F, 1.0F);
   private static final float[][] WHEEL_FAR = wheel(0.0F, 1.0F);
   private static final int AROUND = 48;
   private static final int AROUND_FAR = 16;

   private IpodStickers() {
   }

   /** Reads the picture, so that it is there when an iPod with stickers is taken out. */
   static void prepare() {
      SmoothTexture.soon(SHEET);
   }

   /** size: how many pixels the iPod has, see IpodDetail. */
   static void draw(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float size) {
      if (size < LEAST) {
         return;
      }

      ResourceLocation texture = SmoothTexture.soon(SHEET);
      if (texture == null) {
         return; // it is just being read
      }

      Matrix4f m = pose.m_85850_().m_252922_();
      Matrix3f n = pose.m_85850_().m_252943_();
      VertexConsumer vc = buffers.m_6299_(IpodRenderTypes.sticker(texture));
      boolean fine = size >= FINE;
      float[][] body = fine ? BODY : BODY_FAR;

      for (int i = 0; i + 1 < body.length; i++) {
         float[] a = body[i];
         float[] b = body[i + 1];
         vertex(vc, m, n, a[0], Y0, a[1], a[2], 0.0F, a[3], light, overlay);
         vertex(vc, m, n, b[0], Y0, b[1], b[2], 0.0F, b[3], light, overlay);
         vertex(vc, m, n, b[0], Y1, b[1], b[2], 0.0F, b[3], light, overlay);
         vertex(vc, m, n, a[0], Y1, a[1], a[2], 0.0F, a[3], light, overlay);
      }

      float[][] wheel = fine ? WHEEL : WHEEL_FAR;
      int around = fine ? AROUND : AROUND_FAR;

      for (int s = 0; s < around; s++) {
         float a = (float)(Math.PI * 2) * s / around;
         float b = (float)(Math.PI * 2) * (s + 1) / around;
         float ca = (float)Math.cos(a);
         float sa = (float)Math.sin(a);
         float cb = (float)Math.cos(b);
         float sb = (float)Math.sin(b);
         if (IpodModelFit.WHEEL_Y + IpodModelFit.WHEEL_R * Math.min(sa, sb) < Y0) {
            // the picture ends above the wheel's lower edge: only its flat part, down to there
            float[] in = wheel[0];
            float ra = down(wheel[1][0], sa);
            float rb = down(wheel[1][0], sb);
            round(vc, m, n, in, ca, sa, light, overlay);
            round(vc, m, n, new float[]{ra, in[1], in[2], in[3]}, ca, sa, light, overlay);
            round(vc, m, n, new float[]{rb, in[1], in[2], in[3]}, cb, sb, light, overlay);
            round(vc, m, n, in, cb, sb, light, overlay);
            continue;
         }

         for (int i = 0; i + 1 < wheel.length; i++) {
            float[] in = wheel[i];
            float[] out = wheel[i + 1];
            round(vc, m, n, in, ca, sa, light, overlay);
            round(vc, m, n, out, ca, sa, light, overlay);
            round(vc, m, n, out, cb, sb, light, overlay);
            round(vc, m, n, in, cb, sb, light, overlay);
         }
      }
   }

   /** How far out from the wheel's middle in this direction the picture reaches. */
   private static float down(float radius, float sin) {
      return sin < 0.0F ? Math.min(radius, (IpodModelFit.WHEEL_Y - Y0) / -sin) : radius;
   }

   /** The set of stickers as an item. */
   static void drawItem(PoseStack pose, MultiBufferSource buffers, boolean inventory, int light, int overlay) {
      if (inventory) {
         IpodIcon.render(pose, buffers, ITEM);
         return;
      }

      Matrix4f m = pose.m_85850_().m_252922_();
      Matrix3f n = pose.m_85850_().m_252943_();
      VertexConsumer vc = buffers.m_6299_(IpodRenderTypes.sticker(SmoothTexture.now(ITEM)));

      for (int side = 1; side >= -1; side -= 2) {
         float z = 0.5F + side * LIFT;

         for (int i = 0; i < 4; i++) {
            int k = side > 0 ? i : 3 - i;
            float x = k == 1 || k == 2 ? 1.0F : 0.0F;
            float y = k >= 2 ? 1.0F : 0.0F;
            put(vc, m, n, x, y, z, x, 1.0F - y, 0.0F, 0.0F, side, light, overlay);
         }
      }
   }

   private static void round(VertexConsumer vc, Matrix4f m, Matrix3f n, float[] at, float cos, float sin, int light, int overlay) {
      vertex(vc, m, n, IpodModelFit.WHEEL_X + at[0] * cos, IpodModelFit.WHEEL_Y + at[0] * sin, at[1], at[2] * cos, at[2] * sin, at[3], light, overlay);
   }

   private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float nx, float ny, float nz, int light, int overlay) {
      put(vc, m, n, x, y, z + LIFT, (x - X0) / (X1 - X0), (Y1 - y) / (Y1 - Y0), nx, ny, nz, light, overlay);
   }

   private static void put(
      VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v, float nx, float ny, float nz, int light, int overlay
   ) {
      vc.m_252986_(m, x, y, z).m_6122_(255, 255, 255, 255).m_7421_(u, v).m_86008_(overlay).m_85969_(light).m_252939_(n, nx, ny, nz).m_5752_();
   }

   /** The body's front with its round edges, at these distances from the side. */
   private static float[][] body(float... in) {
      float side = 0.3098F;
      float wide = 0.029F;
      float deep = 0.0145F;
      float front = 0.5285F;
      double soft = 2.3;
      float[][] c = new float[in.length * 2][];

      for (int i = 0; i < in.length; i++) {
         float[] e = edge(1.0F - in[i] / wide, wide, deep, soft);
         c[i] = new float[]{0.5F - side + in[i], front - e[0], -e[1], e[2]};
         c[c.length - 1 - i] = new float[]{0.5F + side - in[i], front - e[0], e[1], e[2]};
      }

      return c;
   }

   /** The wheel from its middle to its edge; at: how far along the round edge, from 0 to 1. */
   private static float[][] wheel(float... at) {
      float wide = 0.01F;
      float deep = 0.0044F;
      float[][] c = new float[at.length + 1][];
      c[0] = new float[]{0.077F, IpodModelFit.WHEEL_FRONT_Z, 0.0F, 1.0F};

      for (int i = 0; i < at.length; i++) {
         float[] e = edge(at[i], wide, deep, 2.2);
         c[i + 1] = new float[]{IpodModelFit.WHEEL_R - wide * (1.0F - at[i]), IpodModelFit.WHEEL_FRONT_Z - e[0], e[1], e[2]};
      }

      return c;
   }

   /** A superellipse: how far down it is there, and the normal to the outside and to the front. */
   private static float[] edge(float a, float wide, float deep, double soft) {
      double b = Math.pow(1.0 - Math.pow(a, soft), 1.0 / soft);
      double out = Math.pow(a, soft - 1.0) / wide;
      double up = Math.pow(b, soft - 1.0) / deep;
      double length = Math.hypot(out, up);
      return new float[]{(float)(deep * (1.0 - b)), (float)(out / length), (float)(up / length)};
   }
}