package dev.ipodmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

final class IpodEarphones {
   private static final float GROUND = 0.4665F;
   private static final float CABLE_R = 0.012F;
   private static final float BRANCH_R = 0.0105F;
   private static final float REST = 0.4785F;
   private static final int SUBDIV = 6;
   /** A cable gets its next ring after it has turned this far (5 degrees). */
   private static final float RING_TURN = (float)Math.cos(0.0873F);
   static final int WHITE = -855310;
   static final int BUD = -526344;
   static final int GRILLE = -7566190;
   static final int SPLITTER = -1381652;
   private static final Vector4f P = new Vector4f();
   private static final Vector3f N = new Vector3f();
   // (used again for every cable: this is drawn for each player with an iPod, in every frame)
   private static final Vector3f TAN = new Vector3f();
   private static final Vector3f LAST = new Vector3f();
   private static final Vector3f SIDE = new Vector3f();
   private static final Vector3f OTHER = new Vector3f();
   private static float[] curve = new float[256];
   private static float[] rings = new float[1024];
   private static final float[][] COS = new float[33][];
   private static final float[][] SIN = new float[33][];
   private static final float[] MESH = build();

   private IpodEarphones() {
   }

   static void render(PoseStack pose, MultiBufferSource buffers, int light) {
      VertexConsumer vc = buffers.m_6299_(RenderType.m_110446_(IpodDisplay.white()));
      IpodCable.renderPlug(pose, vc, light, OverlayTexture.f_118083_);
      emit(pose.m_85850_(), vc, MESH, MESH.length, light);
   }

   /** Quads with four corners each, and a place (3), a normal (3) and a colour (3) for every corner. */
   static final class Quads {
      static final int CORNER = 9;
      float[] data = new float[4096 * CORNER];
      int length;

      void clear() {
         this.length = 0;
      }

      private void corner(float[] v, int o, float r, float g, float b) {
         if (this.length + CORNER > this.data.length) {
            this.data = Arrays.copyOf(this.data, this.data.length * 2);
         }

         System.arraycopy(v, o, this.data, this.length, 6);
         this.data[this.length + 6] = r;
         this.data[this.length + 7] = g;
         this.data[this.length + 8] = b;
         this.length += CORNER;
      }

      /** The corners are given by where they start in v: a place and a normal each. */
      void quad(int color, float[] v, int p0, int p1, int p2, int p3) {
         float ax = v[p2] - v[p0];
         float ay = v[p2 + 1] - v[p0 + 1];
         float az = v[p2 + 2] - v[p0 + 2];
         float bx = v[p3] - v[p1];
         float by = v[p3 + 1] - v[p1 + 1];
         float bz = v[p3 + 2] - v[p1 + 2];
         float cx = ay * bz - az * by;
         float cy = az * bx - ax * bz;
         float cz = ax * by - ay * bx;
         float nx = v[p0 + 3] + v[p1 + 3] + v[p2 + 3] + v[p3 + 3];
         float ny = v[p0 + 4] + v[p1 + 4] + v[p2 + 4] + v[p3 + 4];
         float nz = v[p0 + 5] + v[p1 + 5] + v[p2 + 5] + v[p3 + 5];
         float r = (color >> 16 & 0xFF) / 255.0F;
         float g = (color >> 8 & 0xFF) / 255.0F;
         float b = (color & 0xFF) / 255.0F;
         boolean flip = cx * nx + cy * ny + cz * nz < 0.0F;
         this.corner(v, flip ? p3 : p0, r, g, b);
         this.corner(v, flip ? p2 : p1, r, g, b);
         this.corner(v, flip ? p1 : p2, r, g, b);
         this.corner(v, flip ? p0 : p3, r, g, b);
      }

      /** Moves everything from a corner on. */
      void place(int from, Matrix4f m) {
         float[] d = this.data;

         for (int o = from; o < this.length; o += CORNER) {
            m.transformPosition(N.set(d[o], d[o + 1], d[o + 2]));
            d[o] = N.x;
            d[o + 1] = N.y;
            d[o + 2] = N.z;
            m.transformDirection(N.set(d[o + 3], d[o + 4], d[o + 5]));
            d[o + 3] = N.x;
            d[o + 4] = N.y;
            d[o + 5] = N.z;
         }
      }
   }

   static void box(Vector3f c, Vector3f hx, Vector3f hy, Vector3f hz, int color, Quads quads) {
      float[] v = rings;

      for (int a = 0; a < 3; a++) {
         Vector3f f = a == 0 ? hx : (a == 1 ? hy : hz);
         Vector3f u = a == 0 ? hy : (a == 1 ? hz : hx);
         Vector3f w = a == 0 ? hz : (a == 1 ? hx : hy);
         N.set(f).normalize();

         for (int sgn = -1; sgn <= 1; sgn += 2) {
            for (int k = 0; k < 4; k++) {
               int su = k == 1 || k == 2 ? 1 : -1;
               int sw = k >= 2 ? 1 : -1;
               int o = k * 6;
               v[o] = f.x * sgn + c.x + su * u.x + sw * w.x;
               v[o + 1] = f.y * sgn + c.y + su * u.y + sw * w.y;
               v[o + 2] = f.z * sgn + c.z + su * u.z + sw * w.z;
               v[o + 3] = N.x * sgn;
               v[o + 4] = N.y * sgn;
               v[o + 5] = N.z * sgn;
            }

            quads.quad(color, v, 0, 6, 12, 18);
         }
      }
   }

   static void emit(Pose p, VertexConsumer vc, Quads quads, int light) {
      emit(p, vc, quads.data, quads.length, light);
   }

   private static void emit(Pose p, VertexConsumer vc, float[] d, int length, int light) {
      Matrix4f m = p.m_252922_();
      Matrix3f n = p.m_252943_();

      for (int o = 0; o < length; o += Quads.CORNER) {
         m.transform(P.set(d[o], d[o + 1], d[o + 2], 1.0F));
         n.transform(N.set(d[o + 3], d[o + 4], d[o + 5]));
         vc.m_5954_(P.x, P.y, P.z, d[o + 6], d[o + 7], d[o + 8], 1.0F, 0.5F, 0.5F, OverlayTexture.f_118083_, light, N.x, N.y, N.z);
      }
   }

   private static float[] build() {
      Quads quads = new Quads();
      List<Vector3f> main = new ArrayList<>();
      main.add(v(0.6853F, 1.07F, 0.498F));
      main.add(v(0.6853F, 1.1F, 0.497F));
      main.add(v(0.688F, 1.15F, 0.491F));
      main.add(v(0.715F, 1.212F, 0.484F));
      main.add(v(0.79F, 1.258F, 0.4785F));
      main.add(v(0.91F, 1.268F, 0.4785F));
      main.add(v(1.05F, 1.232F, 0.4785F));
      main.add(v(1.22F, 1.18F, 0.4785F));
      int steps = 38;

      for (int k = 0; k <= steps; k++) {
         float f = (float)k / steps;
         double a = Math.toRadians(90 - 20 * k);
         float r = 0.4F + 0.06F * f;
         float cx = 1.7F + 0.06F * f;
         float cy = 0.74F - 0.04F * f;
         main.add(v(cx + r * (float)Math.cos(a), cy + r * (float)Math.sin(a), 0.4785F + 0.028800001F * f));
      }

      float splitZ = 0.4875F;
      main.add(v(2.2F, 0.86F, 0.5001F));
      main.add(v(2.31F, 0.715F, 0.4857F));
      main.add(v(2.4F, 0.7F, splitZ));
      main.add(v(2.47F, 0.7F, splitZ));
      soften(main, 6);
      tube(main, 0.012F, -855310, 12, IpodDetail.FULL, quads);
      Vector3f along = v(1.0F, 0.0F, 0.0F);
      lathe(
         v(2.415F, 0.7F, splitZ),
         along,
         new float[][]{{0.0F, 0.011F}, {0.006F, 0.018F}, {0.016F, 0.021F}, {0.054F, 0.021F}, {0.064F, 0.018F}, {0.07F, 0.011F}},
         -1381652,
         -1,
         16,
         quads
      );
      float budZ = 0.48650002F;
      List<Vector3f> a = List.of(
         v(2.465F, 0.704F, splitZ), v(2.54F, 0.735F, 0.4805F), v(2.68F, 0.805F, 0.47700003F), v(2.84F, 0.865F, 0.47700003F), v(2.92F, 0.885F, budZ)
      );
      List<Vector3f> b = List.of(
         v(2.465F, 0.696F, splitZ), v(2.55F, 0.665F, 0.4805F), v(2.7F, 0.6F, 0.47700003F), v(2.86F, 0.545F, 0.47700003F), v(2.95F, 0.525F, budZ)
      );
      tube(a, 0.0105F, -855310, 12, IpodDetail.FULL, quads);
      tube(b, 0.0105F, -855310, 12, IpodDetail.FULL, quads);
      bud(a.get(a.size() - 1), new Vector3f(a.get(4)).sub(a.get(3)), quads);
      bud(b.get(b.size() - 1), new Vector3f(b.get(4)).sub(b.get(3)), quads);
      return Arrays.copyOf(quads.data, quads.length);
   }

   private static void bud(Vector3f base, Vector3f dir, Quads quads) {
      Vector3f axis = new Vector3f(dir.x, dir.y, 0.0F).normalize();
      axis.z = 0.32F;
      axis.normalize();
      List<float[]> profile = new ArrayList<>();
      profile.add(new float[]{0.0F, 0.0F});
      profile.add(new float[]{0.0F, 0.014F});
      profile.add(new float[]{0.025F, 0.016F});
      profile.add(new float[]{0.055F, 0.019F});
      profile.add(new float[]{0.078F, 0.024F});
      float centre = 0.135F;
      float ha = 0.05F;
      float hr = 0.064F;
      int grilleFrom = -1;
      int[] angles = new int[]{150, 135, 120, 105, 90, 75, 60, 47, 36, 26, 17, 9, 0};

      for (int deg : angles) {
         double p = Math.toRadians(deg);
         if (deg <= 36 && grilleFrom < 0) {
            grilleFrom = profile.size();
         }

         profile.add(new float[]{centre + ha * (float)Math.cos(p), hr * (float)Math.sin(p)});
      }

      lathe(base, axis, profile.toArray(new float[0][]), -526344, grilleFrom, 28, quads);
   }

   private static Vector3f v(float x, float y, float z) {
      return new Vector3f(x, y, z);
   }

   /** Evens out how a cable bends: each point moves towards the line between its neighbours; both ends stay. */
   private static void soften(List<Vector3f> pts, int times) {
      for (int t = 0; t < times; t++) {
         List<Vector3f> old = new ArrayList<>();

         for (Vector3f p : pts) {
            old.add(new Vector3f(p));
         }

         for (int i = 2; i < pts.size() - 2; i++) {
            Vector3f a = old.get(i - 1);
            Vector3f b = old.get(i + 1);
            float la = a.distance(old.get(i));
            float lb = b.distance(old.get(i));
            Vector3f between = new Vector3f(a).mul(lb).add(new Vector3f(b).mul(la)).div(la + lb);
            pts.get(i).lerp(between, 0.5F);
         }
      }
   }

   private static float[] cos(int sides) {
      if (COS[sides] == null) {
         float[] c = new float[sides];
         float[] s = new float[sides];

         for (int k = 0; k < sides; k++) {
            double ang = (Math.PI * 2) * k / sides;
            c[k] = (float)Math.cos(ang);
            s[k] = (float)Math.sin(ang);
         }

         SIN[sides] = s;
         COS[sides] = c;
      }

      return COS[sides];
   }

   /** A cable through the points; size says how many pixels something of the size 1 has (see IpodDetail). */
   static void tube(List<Vector3f> pts, float radius, int color, int sides, float size, Quads quads) {
      int count = (pts.size() - 1) * SUBDIV + 1;
      if (curve.length < count * 3) {
         curve = new float[count * 3];
      }

      if (rings.length < sides * 12) {
         rings = new float[sides * 12];
      }

      float[] c = curve;
      float[] ring = rings;

      for (int i = 0; i < pts.size() - 1; i++) {
         Vector3f p0 = pts.get(Math.max(0, i - 1));
         Vector3f p1 = pts.get(i);
         Vector3f p2 = pts.get(i + 1);
         Vector3f p3 = pts.get(Math.min(pts.size() - 1, i + 2));

         for (int s = 0; s < SUBDIV; s++) {
            catmullRom(p0, p1, p2, p3, s / (float)SUBDIV, N);
            put(c, (i * SUBDIV + s) * 3, N);
         }
      }

      put(c, (count - 1) * 3, pts.get(pts.size() - 1));
      float[] cos = cos(sides);
      float[] sin = SIN[sides];
      int now = 0;
      int lastRing = -1;

      for (int s = 0; s < count; s++) {
         int from = Math.max(0, s - 1) * 3;
         int to = Math.min(count - 1, s + 1) * 3;
         int at = s * 3;
         TAN.set(c[to], c[to + 1], c[to + 2]).sub(c[from], c[from + 1], c[from + 2]).normalize();
         if (lastRing >= 0 && s < count - 1 && !IpodDetail.bends(size, distanceSquared(c, lastRing * 3, at), TAN.dot(LAST), RING_TURN)) {
            continue;
         }

         LAST.set(TAN);
         if (lastRing < 0) {
            SIDE.set(TAN).cross(0.0F, 0.0F, 1.0F);
            if (SIDE.lengthSquared() < 1.0E-6F) {
               SIDE.set(1.0F, 0.0F, 0.0F);
            }
         } else {
            float along = SIDE.dot(TAN);
            SIDE.sub(TAN.x * along, TAN.y * along, TAN.z * along);
         }

         SIDE.normalize();
         OTHER.set(TAN).cross(SIDE).normalize();

         for (int k = 0; k < sides; k++) {
            float dx = SIDE.x * cos[k] + OTHER.x * sin[k];
            float dy = SIDE.y * cos[k] + OTHER.y * sin[k];
            float dz = SIDE.z * cos[k] + OTHER.z * sin[k];
            int o = now + k * 6;
            ring[o] = dx * radius + c[at];
            ring[o + 1] = dy * radius + c[at + 1];
            ring[o + 2] = dz * radius + c[at + 2];
            ring[o + 3] = dx;
            ring[o + 4] = dy;
            ring[o + 5] = dz;
         }

         int before = sides * 6 - now;
         if (lastRing >= 0) {
            for (int k = 0; k < sides; k++) {
               int k2 = (k + 1) % sides;
               quads.quad(color, ring, before + k * 6, before + k2 * 6, now + k2 * 6, now + k * 6);
            }
         }

         lastRing = s;
         now = before;
      }
   }

   private static void put(float[] to, int o, Vector3f v) {
      to[o] = v.x;
      to[o + 1] = v.y;
      to[o + 2] = v.z;
   }

   private static float distanceSquared(float[] v, int a, int b) {
      return Vector3f.distanceSquared(v[a], v[a + 1], v[a + 2], v[b], v[b + 1], v[b + 2]);
   }

   static void lathe(Vector3f base, Vector3f axis, float[][] profile, int color, int tintFrom, int sides, Quads quads) {
      SIDE.set(axis).cross(0.0F, 0.0F, 1.0F);
      if (SIDE.lengthSquared() < 1.0E-6F) {
         SIDE.set(1.0F, 0.0F, 0.0F);
      }

      SIDE.normalize();
      OTHER.set(axis).cross(SIDE).normalize();
      int n = profile.length;
      if (rings.length < n * sides * 6) {
         rings = new float[n * sides * 6];
      }

      float[] ring = rings;
      float[] cos = cos(sides);
      float[] sin = SIN[sides];

      for (int i = 0; i < n; i++) {
         float[] a = profile[Math.max(0, i - 1)];
         float[] b = profile[Math.min(n - 1, i + 1)];
         float dd = b[0] - a[0];
         float dr = b[1] - a[1];
         float len = (float)Math.sqrt(dd * dd + dr * dr);
         float nr = len < 1.0E-6F ? 1.0F : dd / len;
         float na = len < 1.0E-6F ? 0.0F : -dr / len;
         if (profile[i][1] <= 0.0F) {
            nr = 0.0F;
            na = i == 0 ? -1.0F : 1.0F;
         }

         float along = profile[i][0];
         float r = profile[i][1];

         for (int k = 0; k < sides; k++) {
            float dx = SIDE.x * cos[k] + OTHER.x * sin[k];
            float dy = SIDE.y * cos[k] + OTHER.y * sin[k];
            float dz = SIDE.z * cos[k] + OTHER.z * sin[k];
            int o = (i * sides + k) * 6;
            ring[o] = axis.x * along + base.x + dx * r;
            ring[o + 1] = axis.y * along + base.y + dy * r;
            ring[o + 2] = axis.z * along + base.z + dz * r;
            put(ring, o + 3, N.set(dx * nr + axis.x * na, dy * nr + axis.y * na, dz * nr + axis.z * na).normalize());
         }
      }

      for (int i = 1; i < n; i++) {
         int c = tintFrom >= 0 && i > tintFrom ? -7566190 : color;
         int a = (i - 1) * sides * 6;
         int b = i * sides * 6;

         for (int k = 0; k < sides; k++) {
            int k2 = (k + 1) % sides;
            quads.quad(c, ring, a + k * 6, a + k2 * 6, b + k2 * 6, b + k * 6);
         }
      }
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
}
