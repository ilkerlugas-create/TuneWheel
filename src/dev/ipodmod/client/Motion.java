package dev.ipodmod.client;

final class Motion {
   static final long QUICK = 120000000L;
   static final long STANDARD = 260000000L;
   static final long PAGE = 320000000L;
   static final long LEAVE = 180000000L;
   static final long PRESS_IN = 70000000L;
   static final long PRESS_HOLD = 60000000L;
   static final long RELEASE = 220000000L;
   private static final float[] DECELERATE = table(0.2F, 0.0F, 0.0F, 1.0F);
   private static final float[] ACCELERATE = table(0.3F, 0.0F, 1.0F, 1.0F);

   private Motion() {
   }

   static float press(long start) {
      if (start == 0L) {
         return 0.0F;
      } else {
         long t = System.nanoTime() - start;
         if (t < 0L) {
            return 0.0F;
         } else if (t < 70000000L) {
            return decelerate((float)t / 7.0E7F);
         } else {
            t -= 130000000L;
            if (t < 0L) {
               return 1.0F;
            } else {
               return t >= 220000000L ? 0.0F : 1.0F - decelerate((float)t / 2.2E8F);
            }
         }
      }
   }

   static float decelerate(float t) {
      return lookup(DECELERATE, t);
   }

   static float accelerate(float t) {
      return lookup(ACCELERATE, t);
   }

   static float progress(long start, long duration) {
      if (start == 0L) {
         return 1.0F;
      }

      float t = (float)(System.nanoTime() - start) / (float)duration;
      return t <= 0.0F ? 0.0F : Math.min(1.0F, t);
   }

   static int fade(int argb, float a) {
      int alpha = Math.round((argb >>> 24) * Math.max(0.0F, Math.min(1.0F, a)));
      return alpha << 24 | argb & 16777215;
   }

   static float rowOmega(float rows) {
      return 24.0F / (1.0F + 0.07F * Math.max(0.0F, Math.abs(rows) - 1.0F));
   }

   private static float[] table(float x1, float y1, float x2, float y2) {
      float[] out = new float[257];

      for (int i = 0; i <= 256; i++) {
         float x = i / 256.0F;
         float lo = 0.0F;
         float hi = 1.0F;
         float s = x;

         for (int k = 0; k < 30; k++) {
            s = (lo + hi) / 2.0F;
            if (bezier(s, x1, x2) < x) {
               lo = s;
            } else {
               hi = s;
            }
         }

         out[i] = bezier(s, y1, y2);
      }

      out[0] = 0.0F;
      out[256] = 1.0F;
      return out;
   }

   private static float bezier(float s, float p1, float p2) {
      float u = 1.0F - s;
      return 3.0F * u * u * s * p1 + 3.0F * u * s * s * p2 + s * s * s;
   }

   private static float lookup(float[] table, float t) {
      if (t <= 0.0F) {
         return 0.0F;
      }

      if (t >= 1.0F) {
         return 1.0F;
      }

      float f = t * 256.0F;
      int i = (int)f;
      return table[i] + (table[i + 1] - table[i]) * (f - i);
   }

   static final class Spring {
      private float pos;
      private float vel;
      private float target;
      private float omega;
      private long last;

      Spring(float value, float omega) {
         this.pos = this.target = value;
         this.omega = omega;
      }

      float target() {
         return this.target;
      }

      float value() {
         this.step();
         return this.pos;
      }

      boolean moving() {
         this.step();
         return this.pos != this.target;
      }

      void set(float target) {
         this.set(target, this.omega);
      }

      void set(float target, float omega) {
         if (target != this.target) {
            this.step();
            this.target = target;
            this.omega = omega;
         }
      }

      void snap(float value) {
         this.pos = this.target = value;
         this.vel = 0.0F;
         this.last = 0L;
      }

      private void step() {
         long now = System.nanoTime();
         if (this.last != 0L && (this.pos != this.target || this.vel != 0.0F)) {
            float dt = Math.min((float)(now - this.last) / 1.0E9F, 0.1F);
            this.last = now;
            if (!(dt <= 0.0F)) {
               float x0 = this.pos - this.target;
               float c = this.vel + this.omega * x0;
               float e = (float)Math.exp(-this.omega * dt);
               this.pos = this.target + (x0 + c * dt) * e;
               this.vel = (this.vel - this.omega * c * dt) * e;
               if (Math.abs(this.pos - this.target) < 0.001F && Math.abs(this.vel) < 0.01F) {
                  this.pos = this.target;
                  this.vel = 0.0F;
               }
            }
         } else {
            this.last = now;
         }
      }
   }
}
