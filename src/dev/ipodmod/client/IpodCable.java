package dev.ipodmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

final class IpodCable {
   private static final float[][] REST = new float[][]{
      {0.6853F, 1.0636F, 0.4980F},
      {0.6866F, 1.0738F, 0.4980F},
      {0.6956F, 1.0790F, 0.4975F},
      {0.7095F, 1.0865F, 0.4965F},
      {0.7240F, 1.0935F, 0.4949F},
      {0.7380F, 1.0989F, 0.4927F},
      {0.7518F, 1.1030F, 0.4898F},
      {0.7660F, 1.1054F, 0.4860F},
      {0.7800F, 1.1059F, 0.4814F},
      {0.7931F, 1.1041F, 0.4762F},
      {0.8046F, 1.1001F, 0.4706F},
      {0.8141F, 1.0940F, 0.4646F},
      {0.8215F, 1.0857F, 0.4584F},
      {0.8270F, 1.0751F, 0.4517F},
      {0.8309F, 1.0615F, 0.4444F},
      {0.8333F, 1.0446F, 0.4365F},
      {0.8347F, 1.0211F, 0.4271F},
      {0.8356F, 0.9903F, 0.4171F},
      {0.8364F, 0.9482F, 0.4076F},
      {0.8375F, 0.8941F, 0.4008F},
      {0.8392F, 0.8290F, 0.3987F},
      {0.8419F, 0.7490F, 0.4016F},
      {0.8456F, 0.6600F, 0.4082F},
      {0.8500F, 0.5658F, 0.4159F},
      {0.8547F, 0.4696F, 0.4220F},
      {0.8595F, 0.3746F, 0.4237F},
      {0.8639F, 0.2843F, 0.4188F},
      {0.8677F, 0.2021F, 0.4060F},
      {0.8705F, 0.1311F, 0.3855F},
      {0.8724F, 0.0702F, 0.3597F},
      {0.8735F, 0.0132F, 0.3308F},
      {0.8741F, -0.0646F, 0.2932F},
      {0.8743F, -0.1702F, 0.2539F},
      {0.8743F, -0.3580F, 0.2066F},
      {0.8742F, -0.6548F, 0.1578F},
      {0.8741F, -1.0517F, 0.1153F},
      {0.8740F, -1.5000F, 0.0800F}
   };
   private static final int N = REST.length;
   private static final float RADIUS = 0.0082F;
   private static final int SIDES = 12;
   /** The cable gets its next ring after it has turned this far (4 degrees), so bends are round and straight parts cost nothing. */
   private static final float RING_TURN = 0.07F;
   private static final int FINE = 48;
   private static final int COLOR = -855310;
   private static final float STIFFNESS = 0.2F;
   private static final float DAMPING = 0.8F;
   private static final float SMOOTHING = 0.35F;
   private static final float TURN_PUSH = 0.0016F;
   private static final float JUMP_PUSH = 0.55F;
   private static final float WALK_PUSH = 0.01F;
   private static final float MAX_OFFSET = 0.35F;
   private static final float[][] off = new float[N][3];
   private static final float[][] offO = new float[N][3];
   private static final float[][] vel = new float[N][3];
   private static final float[] weight = new float[N];
   private static float lastYaw;
   private static float lastPitch;
   private static double lastVy;
   private static boolean primed;
   static boolean frozen;
   /** Which way is down for the cable while the iPod is being turned; null when it is held as usual. */
   @Nullable
   private static Quaternionf hanging;
   private static final int SAMPLES;
   /** Where the rings are: after which point of the path, and how far on the way to the next one. */
   private static final int[] SEG;
   private static final float[] AT;
   private static final float[] COS;
   private static final float[] SIN;
   private static final Vector3f[] PTS;
   private static final Vector3f POINT;
   private static final Vector3f TAN;
   private static final Vector3f SIDE;
   private static final Vector3f PREV_SIDE;
   private static final Vector3f OTHER;
   private static final Vector3f DIR;
   private static final Vector3f POS;
   private static final Vector3f TMP;
   private static final Vector4f TMP4;
   private static final Quaternionf TURN = new Quaternionf();
   private static float[] ringPrev;
   private static float[] ringCur;
   private static final float PLUG_X = 0.6853F;
   private static final float PLUG_Z = 0.498F;
   private static final float PLUG_R = 0.0235F;
   private static final float NECK_R = 0.0126F;
   private static final int PLUG_SIDES = 32;
   private static final int COLLAR = -8026741;
   private static final IpodCable.Plug PLUG;
   /** The plug as it is drawn for other players, by its number of sides. */
   private static final IpodCable.Plug[] PLUGS = new IpodCable.Plug[PLUG_SIDES];
   private static final float[] PLUG_VIEW;

   private IpodCable() {
   }

   static void tick() {
      if (frozen) {
         for (int i = 0; i < N; i++) {
            System.arraycopy(off[i], 0, offO[i], 0, 3);
         }
      } else {
         Player p = Minecraft.m_91087_().f_91074_;

         for (int i = 0; i < N; i++) {
            System.arraycopy(off[i], 0, offO[i], 0, 3);
         }

         if (p == null) {
            primed = false;
         } else {
            float yaw = p.m_146908_();
            float pitch = p.m_146909_();
            double vy = p.m_20184_().f_82480_;
            if (!primed) {
               lastYaw = yaw;
               lastPitch = pitch;
               lastVy = vy;
               primed = true;
            }

            float dYaw = Mth.m_14036_(Mth.m_14177_(yaw - lastYaw), -45.0F, 45.0F);
            float dPitch = Mth.m_14036_(pitch - lastPitch, -45.0F, 45.0F);
            float dVy = (float)Mth.m_14008_(vy - lastVy, -1.0, 1.0);
            lastYaw = yaw;
            lastPitch = pitch;
            lastVy = vy;
            float speed = (float)p.m_20184_().m_165924_();
            float walk = (float)Math.sin(p.f_19787_ * Math.PI * 2.0) * speed * 0.01F * 10.0F;
            float pushX = -dYaw * 0.0016F;
            float pushY = dPitch * 0.0016F - dVy * 0.55F + walk;
            float pushZ = Math.abs(dYaw) * 0.0016F * 0.25F;

            for (int i = 1; i < N; i++) {
               float w = weight[i];
               float[] o = off[i];
               float[] v = vel[i];
               v[0] = v[0] * 0.8F - o[0] * 0.2F + pushX * w;
               v[1] = v[1] * 0.8F - o[1] * 0.2F + pushY * w;
               v[2] = v[2] * 0.8F - o[2] * 0.2F + pushZ * w;

               for (int k = 0; k < 3; k++) {
                  o[k] = Mth.m_14036_(o[k] + v[k], -0.35F, 0.35F);
               }
            }

            for (int i = 1; i < N; i++) {
               float[] a = off[i - 1];
               float[] o = off[i];
               float[] b = off[Math.min(N - 1, i + 1)];

               for (int k = 0; k < 3; k++) {
                  o[k] += ((a[k] + b[k]) * 0.5F - o[k]) * 0.35F;
               }
            }

            off[0][0] = off[0][1] = off[0][2] = 0.0F;
         }
      }
   }

   static void hang(@Nullable Quaternionf turn) {
      hanging = turn;
   }

   private static Vector3f[] vectors(int n) {
      Vector3f[] v = new Vector3f[n];

      for (int i = 0; i < n; i++) {
         v[i] = new Vector3f();
      }

      return v;
   }

   static void render(PoseStack pose, VertexConsumer vc, int light, int overlay, float pt, boolean animated) {
      for (int i = 0; i < N; i++) {
         float ox = 0.0F;
         float oy = 0.0F;
         float oz = 0.0F;
         if (animated) {
            ox = Mth.m_14179_(pt, offO[i][0], off[i][0]);
            oy = Mth.m_14179_(pt, offO[i][1], off[i][1]);
            oz = Mth.m_14179_(pt, offO[i][2], off[i][2]);
         }

         PTS[i].set(REST[i][0] + ox, REST[i][1] + oy, REST[i][2] + oz);
         if (animated && hanging != null && i > 0) {
            // at the plug it goes with the iPod, further on it hangs down
            TURN.identity().slerp(hanging, Math.min(1.0F, 1.6F * weight[i]));
            PTS[i].sub(REST[0][0], REST[0][1], REST[0][2]).rotate(TURN).add(REST[0][0], REST[0][1], REST[0][2]);
         }
      }

      Matrix4f m = pose.m_85850_().m_252922_();
      Matrix3f n = pose.m_85850_().m_252943_();
      float cr = 0.95098037F;
      float cg = 0.95098037F;
      float cb = 0.95098037F;
      float ca = 1.0019608F;

      for (int s = 0; s < SAMPLES; s++) {
         int i = SEG[s];
         catmullRom(PTS[Math.max(0, i - 1)], PTS[i], PTS[i + 1], PTS[Math.min(N - 1, i + 2)], AT[s], POINT);
         tangent(PTS[Math.max(0, i - 1)], PTS[i], PTS[i + 1], PTS[Math.min(N - 1, i + 2)], AT[s], TAN);
         if (s == 0) {
            SIDE.set(TAN).cross(0.0F, 0.0F, 1.0F);
            if (SIDE.lengthSquared() < 1.0E-6F) {
               SIDE.set(1.0F, 0.0F, 0.0F);
            }

            SIDE.normalize();
         } else {
            TMP.set(TAN).mul(PREV_SIDE.dot(TAN));
            SIDE.set(PREV_SIDE).sub(TMP);
            if (SIDE.lengthSquared() < 1.0E-8F) {
               SIDE.set(PREV_SIDE);
            }

            SIDE.normalize();
         }

         OTHER.set(TAN).cross(SIDE).normalize();

         for (int k = 0; k < SIDES; k++) {
            DIR.set(SIDE).mul(COS[k]).add(TMP.set(OTHER).mul(SIN[k]));
            POS.set(DIR).mul(0.0082F).add(POINT);
            m.transform(TMP4.set(POS.x, POS.y, POS.z, 1.0F));
            n.transform(TMP.set(DIR.x, DIR.y, DIR.z));
            int o = k * 6;
            ringCur[o] = TMP4.x;
            ringCur[o + 1] = TMP4.y;
            ringCur[o + 2] = TMP4.z;
            ringCur[o + 3] = TMP.x;
            ringCur[o + 4] = TMP.y;
            ringCur[o + 5] = TMP.z;
         }

         if (s > 0) {
            for (int k = 0; k < SIDES; k++) {
               int k2 = (k + 1) % SIDES;
               put(vc, ringPrev, k, cr, cg, cb, ca, overlay, light);
               put(vc, ringPrev, k2, cr, cg, cb, ca, overlay, light);
               put(vc, ringCur, k2, cr, cg, cb, ca, overlay, light);
               put(vc, ringCur, k, cr, cg, cb, ca, overlay, light);
            }
         }

         PREV_SIDE.set(SIDE);
         float[] swap = ringPrev;
         ringPrev = ringCur;
         ringCur = swap;
      }
   }

   /** arc, taper and top: into how many pieces the three round parts are divided. */
   private static IpodCable.Ring[] plugOutline(int arc, int taper, int top) {
      List<IpodCable.Ring> o = new ArrayList<>();
      // a seat in the body's colour: the body's top is round, so without it the plug would end in a wavy line
      o.add(new IpodCable.Ring(0.985F, 0.0249F, 1.0F, 0.0F, -723726, false));

      for (int k = 0; k <= arc; k++) {
         float a = (float)(Math.PI / 2) * k / (float)arc;
         o.add(new IpodCable.Ring(1.0005F + 0.0015F * Mth.m_14031_(a), 0.0234F + 0.0015F * Mth.m_14089_(a), Mth.m_14089_(a), Mth.m_14031_(a), -723726, true));
      }

      o.add(new IpodCable.Ring(1.002F, 0.0235F, 1.0F, 0.0F, -8026741, false));
      o.add(new IpodCable.Ring(1.0125F, 0.0235F, 1.0F, 0.0F, -8026741, true));
      o.add(new IpodCable.Ring(1.0125F, 0.0235F, 1.0F, 0.0F, -855310, false));
      o.add(new IpodCable.Ring(1.044F, 0.0235F, 1.0F, 0.0F, -855310, true));
      float h = 0.008F;
      float dr = 0.010899999F;

      for (int k = 1; k <= taper; k++) {
         float t = k / (float)taper;
         float r = 0.0235F - dr * (1.0F - (float)Math.cos(Math.PI * t)) / 2.0F;
         float slope = -dr * (float)(Math.PI * Math.sin(Math.PI * t)) / 2.0F;
         float len = (float)Math.sqrt(h * h + slope * slope);
         o.add(new IpodCable.Ring(1.044F + h * t, r, h / len, -slope / len, -855310, true));
      }

      // the neck ends in a round top
      for (int k = 0; k <= top; k++) {
         float a = (float)(Math.PI / 2) * k / (float)top;
         float c = Mth.m_14089_(a);
         float e = Mth.m_14031_(a);
         o.add(new IpodCable.Ring(1.077F + 0.0045F * e, 0.0081F + 0.0045F * c, c, e, -855310, true));
      }

      o.add(new IpodCable.Ring(1.0815F, 0.0F, 0.0F, 1.0F, -855310, true));
      return o.toArray(new IpodCable.Ring[0]);
   }

   private static IpodCable.Plug plug(IpodCable.Ring[] outline, int sides) {
      float[] model = new float[outline.length * (sides + 1) * 6];
      float[] rgb = new float[outline.length * 3];
      float wide = IpodDetail.widen(sides, PLUG_SIDES);

      for (int i = 0; i < outline.length; i++) {
         IpodCable.Ring ring = outline[i];
         float r = ring.r() * wide;

         for (int k = 0; k <= sides; k++) {
            double a = (Math.PI * 2) * k / sides;
            float c = (float)Math.cos(a);
            float s = (float)(-Math.sin(a));
            int o = (i * (sides + 1) + k) * 6;
            model[o] = 0.6853F + c * r;
            model[o + 1] = ring.y();
            model[o + 2] = 0.498F + s * r;
            model[o + 3] = c * ring.nr();
            model[o + 4] = ring.ny();
            model[o + 5] = s * ring.nr();
         }

         int col = ring.color();
         rgb[i * 3] = ((col >> 16 & 0xFF) + 0.5F) / 255.0F;
         rgb[i * 3 + 1] = ((col >> 8 & 0xFF) + 0.5F) / 255.0F;
         rgb[i * 3 + 2] = ((col & 0xFF) + 0.5F) / 255.0F;
      }

      return new IpodCable.Plug(outline, sides, model, rgb);
   }

   static void renderPlug(PoseStack pose, VertexConsumer vc, int light, int overlay) {
      renderPlug(pose, vc, light, overlay, PLUG);
   }

   /** The plug in somebody else's hand; size says how many pixels something of the size 1 has (see IpodDetail). */
   static void renderPlug(PoseStack pose, VertexConsumer vc, int light, int overlay, float size) {
      float pixels = 2.0F * PLUG_R * size;
      if (IpodDetail.seen(pixels)) {
         int sides = IpodDetail.sides(pixels, PLUG_SIDES);
         IpodCable.Plug plug = PLUG;
         if (sides < PLUG_SIDES) {
            plug = PLUGS[sides];
            if (plug == null) {
               plug = plug(sides > 8 ? PLUG.rings() : plugOutline(1, 3, 1), sides);
               PLUGS[sides] = plug;
            }
         }

         renderPlug(pose, vc, light, overlay, plug);
      }
   }

   private static void renderPlug(PoseStack pose, VertexConsumer vc, int light, int overlay, IpodCable.Plug plug) {
      Matrix4f m = pose.m_85850_().m_252922_();
      Matrix3f n = pose.m_85850_().m_252943_();
      float[] model = plug.model();
      float[] rgb = plug.rgb();
      int sides = plug.sides();

      for (int o = 0; o < model.length; o += 6) {
         m.transform(TMP4.set(model[o], model[o + 1], model[o + 2], 1.0F));
         n.transform(TMP.set(model[o + 3], model[o + 4], model[o + 5]));
         PLUG_VIEW[o] = TMP4.x;
         PLUG_VIEW[o + 1] = TMP4.y;
         PLUG_VIEW[o + 2] = TMP4.z;
         PLUG_VIEW[o + 3] = TMP.x;
         PLUG_VIEW[o + 4] = TMP.y;
         PLUG_VIEW[o + 5] = TMP.z;
      }

      float ca = 1.0019608F;

      for (int i = 1; i < plug.rings().length; i++) {
         if (plug.rings()[i].joined()) {
            int ra = (i - 1) * (sides + 1);
            int rb = i * (sides + 1);
            float ar = rgb[(i - 1) * 3];
            float ag = rgb[(i - 1) * 3 + 1];
            float ab = rgb[(i - 1) * 3 + 2];
            float br = rgb[i * 3];
            float bg = rgb[i * 3 + 1];
            float bb = rgb[i * 3 + 2];

            for (int k = 0; k < sides; k++) {
               put(vc, PLUG_VIEW, ra + k, ar, ag, ab, ca, overlay, light);
               put(vc, PLUG_VIEW, ra + k + 1, ar, ag, ab, ca, overlay, light);
               put(vc, PLUG_VIEW, rb + k + 1, br, bg, bb, ca, overlay, light);
               put(vc, PLUG_VIEW, rb + k, br, bg, bb, ca, overlay, light);
            }
         }
      }
   }

   private static void put(VertexConsumer vc, float[] ring, int k, float r, float g, float b, float a, int overlay, int light) {
      int o = k * 6;
      vc.m_5954_(ring[o], ring[o + 1], ring[o + 2], r, g, b, a, 0.5F, 0.5F, overlay, light, ring[o + 3], ring[o + 4], ring[o + 5]);
   }

   private static void catmullRom(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float t, Vector3f dest) {
      float t2 = t * t;
      float t3 = t2 * t;
      dest.set(
         0.5F * (2.0F * p1.x + (-p0.x + p2.x) * t + (2.0F * p0.x - 5.0F * p1.x + 4.0F * p2.x - p3.x) * t2 + (-p0.x + 3.0F * p1.x - 3.0F * p2.x + p3.x) * t3),
         0.5F * (2.0F * p1.y + (-p0.y + p2.y) * t + (2.0F * p0.y - 5.0F * p1.y + 4.0F * p2.y - p3.y) * t2 + (-p0.y + 3.0F * p1.y - 3.0F * p2.y + p3.y) * t3),
         0.5F * (2.0F * p1.z + (-p0.z + p2.z) * t + (2.0F * p0.z - 5.0F * p1.z + 4.0F * p2.z - p3.z) * t2 + (-p0.z + 3.0F * p1.z - 3.0F * p2.z + p3.z) * t3)
      );
   }

   private static void tangent(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float t, Vector3f dest) {
      float b = 2.0F * t;
      float c = 3.0F * t * t;
      dest.set(
         -p0.x + p2.x + (2.0F * p0.x - 5.0F * p1.x + 4.0F * p2.x - p3.x) * b + (-p0.x + 3.0F * p1.x - 3.0F * p2.x + p3.x) * c,
         -p0.y + p2.y + (2.0F * p0.y - 5.0F * p1.y + 4.0F * p2.y - p3.y) * b + (-p0.y + 3.0F * p1.y - 3.0F * p2.y + p3.y) * c,
         -p0.z + p2.z + (2.0F * p0.z - 5.0F * p1.z + 4.0F * p2.z - p3.z) * b + (-p0.z + 3.0F * p1.z - 3.0F * p2.z + p3.z) * c
      ).normalize();
   }

   private static float dist(float[] a, float[] b) {
      float dx = a[0] - b[0];
      float dy = a[1] - b[1];
      float dz = a[2] - b[2];
      return (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   static {
      float total = 0.0F;
      float[] len = new float[N];

      for (int i = 1; i < N; i++) {
         total += dist(REST[i - 1], REST[i]);
         len[i] = total;
      }

      for (int i = 0; i < N; i++) {
         weight[i] = (float)Math.pow(Math.min(1.0F, len[i] / 1.4F), 1.3);
      }

      COS = new float[SIDES];
      SIN = new float[SIDES];
      PTS = vectors(N);
      POINT = new Vector3f();
      TAN = new Vector3f();
      List<float[]> rings = new ArrayList<>();
      Vector3f last = new Vector3f();

      for (int i = 0; i < N; i++) {
         PTS[i].set(REST[i][0], REST[i][1], REST[i][2]);
      }

      for (int i = 0; i < N - 1; i++) {
         for (int k = 0; k < FINE; k++) {
            tangent(PTS[Math.max(0, i - 1)], PTS[i], PTS[i + 1], PTS[Math.min(N - 1, i + 2)], k / (float)FINE, TAN);
            if (k == 0 || TAN.angle(last) >= RING_TURN) {
               rings.add(new float[]{i, k / (float)FINE});
               last.set(TAN);
            }
         }
      }

      rings.add(new float[]{N - 2, 1.0F});
      SAMPLES = rings.size();
      SEG = new int[SAMPLES];
      AT = new float[SAMPLES];

      for (int i = 0; i < SAMPLES; i++) {
         SEG[i] = (int)rings.get(i)[0];
         AT[i] = rings.get(i)[1];
      }

      SIDE = new Vector3f();
      PREV_SIDE = new Vector3f();
      OTHER = new Vector3f();
      DIR = new Vector3f();
      POS = new Vector3f();
      TMP = new Vector3f();
      TMP4 = new Vector4f();
      ringPrev = new float[SIDES * 6];
      ringCur = new float[SIDES * 6];

      for (int k = 0; k < SIDES; k++) {
         double a = (Math.PI * 2) * k / SIDES;
         COS[k] = (float)Math.cos(a);
         SIN[k] = (float)Math.sin(a);
      }

      PLUG = plug(plugOutline(3, 7, 4), PLUG_SIDES);
      PLUG_VIEW = new float[PLUG.model().length];
   }

   private record Plug(IpodCable.Ring[] rings, int sides, float[] model, float[] rgb) {
   }

   private record Ring(float y, float r, float nr, float ny, int color, boolean joined) {
   }
}
