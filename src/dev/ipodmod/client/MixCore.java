package dev.ipodmod.client;

import java.util.concurrent.Callable;
import java.util.function.Supplier;

final class MixCore {
   static final double OPEN_AHEAD_S = 2.0;
   private final float outRate;
   private final Supplier<MixCore.Transition> wanted;
   private MixCore.Deck main;
   private MixCore.Deck incoming;
   private MixCore.Transition pending;
   private MixCore.Transition mixing;
   private long mixFrame;
   private long mixLength;
   private double stepB;
   private double rampFrom = 1.0;
   private long rampPos;
   private long rampLength;
   private final MixCore.Biquad[] filters = new MixCore.Biquad[]{new MixCore.Biquad(), new MixCore.Biquad(), new MixCore.Biquad(), new MixCore.Biquad()};
   private final float[] a = new float[2];
   private final float[] b = new float[2];
   volatile Exception failure;

   MixCore(Object var1, MixCore.Opened var2, double var3, float var5, Supplier<MixCore.Transition> var6) {
      this.outRate = var5;
      this.wanted = var6;
      this.main = new MixCore.Deck(var1, var2, var3);
   }

   Object playingKey() {
      return this.main.key;
   }

   int render(float[] var1, int var2) {
      for (int var3 = 0; var3 < var2; var3++) {
         if ((var3 & 63) == 0) {
            this.poll();
         }

         if (this.mixing == null && this.incoming != null && this.main.songTimeS() >= this.pending.plan.aStartS()) {
            this.startMix();
         }

         if (this.mixing == null) {
            if (this.main.done()) {
               if (this.incoming != null) {
                  this.incoming.close();
                  this.incoming = null;
                  this.pending.state = -1;
                  this.pending = null;
               }

               return var3;
            }

            this.main.read(this.mainStep(), this.a);
            var1[2 * var3] = this.a[0];
            var1[2 * var3 + 1] = this.a[1];
         } else {
            this.mixFrame(var1, var3);
         }
      }

      return var2;
   }

   void close() {
      this.main.close();
      if (this.incoming != null) {
         this.incoming.close();
      }
   }

   private void poll() {
      MixCore.Transition var1 = this.wanted.get();
      if (this.mixing != null) {
         if (var1 == null) {
            this.incoming.close();
            this.incoming = null;
            this.mixing.state = -1;
            this.mixing = null;
            this.pending = null;
         }
      } else {
         if (this.incoming != null && var1 != this.pending) {
            this.incoming.close();
            this.incoming = null;
            if (this.pending.state == 1) {
               this.pending.state = -1;
            }

            this.pending = null;
         }

         if (this.incoming == null && var1 != null && var1.state == 0 && var1.from.equals(this.main.key) && this.rampPos >= this.rampLength) {
            double var2 = this.main.songTimeS();
            if (var2 > var1.plan.aStartS() + 0.05) {
               var1.state = -1;
            } else if (!(var2 < var1.plan.aStartS() - 2.0)) {
               try {
                  this.incoming = new MixCore.Deck(var1.to, var1.opener.call(), var1.plan.bStartS());
                  this.pending = var1;
                  var1.state = 1;
               } catch (Exception var5) {
                  var1.state = -1;
                  this.failure = var5;
               }
            }
         }
      }
   }

   private void startMix() {
      this.mixing = this.pending;
      this.mixFrame = 0L;
      this.mixLength = Math.max(1L, Math.round(this.mixing.plan.lengthS() * this.outRate));
      this.stepB = this.mixing.plan.rate() * this.incoming.inRate / this.outRate;

      for (MixCore.Biquad var4 : this.filters) {
         var4.reset();
      }

      this.mixing.state = 2;
   }

   private void mixFrame(float[] var1, int var2) {
      Beats.Plan var3 = this.mixing.plan;
      double var4 = (double)this.mixFrame / this.mixLength;
      this.main.read(this.mainStep(), this.a);
      this.incoming.read(this.stepB, this.b);
      double var6;
      double var8;
      if (var3.vocal()) {
         double var10 = Math.max(0.05, Math.min(0.95, var3.handoff()));
         var8 = Math.sin((Math.PI / 2) * clamp(var4 / var10));
         var6 = Math.cos((Math.PI / 2) * clamp((var4 - var10) / (1.0 - var10)));
         if ((this.mixFrame & 31L) == 0L) {
            double var12 = Math.min(0.05, 0.5 * Math.min(var10, 1.0 - var10));
            double var14 = var4 < var10 - var12 ? 20.0 : (var4 < var10 + var12 ? 20.0 * Math.pow(15.0, (var4 - var10 + var12) / (2.0 * var12)) : 300.0);
            double var16 = var4 < var10 - var12
               ? 300.0
               : (var4 < var10 + var12 ? 300.0 * Math.pow(0.06666666666666667, (var4 - var10 + var12) / (2.0 * var12)) : 20.0);
            this.filters[0].highPass(var14, this.outRate);
            this.filters[1].highPass(var14, this.outRate);
            this.filters[2].highPass(var16, this.outRate);
            this.filters[3].highPass(var16, this.outRate);
         }

         double var21 = Math.min(0.05, 0.5 * Math.min(var10, 1.0 - var10));
         double var24 = clamp((var4 - (var10 - 2.0 * var21)) / var21);
         double var26 = 1.0 - clamp((var4 - (var10 + 2.0 * var21)) / var21);

         for (int var18 = 0; var18 < 2; var18++) {
            this.a[var18] = (float)(this.a[var18] * (1.0 - var24) + this.filters[var18].process(this.a[var18]) * var24);
            this.b[var18] = (float)(this.b[var18] * (1.0 - var26) + this.filters[2 + var18].process(this.b[var18]) * var26);
         }
      } else if (var3.matched()) {
         var8 = Math.sin((Math.PI / 2) * clamp(var4 / 0.6));
         var6 = Math.cos((Math.PI / 2) * clamp((var4 - 0.4) / 0.6));
         if ((this.mixFrame & 31L) == 0L) {
            double var19 = var4 < 0.45 ? 20.0 : (var4 < 0.55 ? 20.0 * Math.pow(15.0, (var4 - 0.45) / 0.1) : 300.0);
            double var22 = var4 < 0.45 ? 300.0 : (var4 < 0.55 ? 300.0 * Math.pow(0.06666666666666667, (var4 - 0.45) / 0.1) : 20.0);
            this.filters[0].highPass(var19, this.outRate);
            this.filters[1].highPass(var19, this.outRate);
            this.filters[2].highPass(var22, this.outRate);
            this.filters[3].highPass(var22, this.outRate);
         }

         double var20 = clamp((var4 - 0.4) / 0.05);
         double var23 = 1.0 - clamp((var4 - 0.6) / 0.05);

         for (int var25 = 0; var25 < 2; var25++) {
            this.a[var25] = (float)(this.a[var25] * (1.0 - var20) + this.filters[var25].process(this.a[var25]) * var20);
            this.b[var25] = (float)(this.b[var25] * (1.0 - var23) + this.filters[2 + var25].process(this.b[var25]) * var23);
         }
      } else {
         var6 = Math.cos((Math.PI / 2) * var4);
         var8 = Math.sin((Math.PI / 2) * var4);
      }

      var1[2 * var2] = soft(this.a[0] * var6 + this.b[0] * var8);
      var1[2 * var2 + 1] = soft(this.a[1] * var6 + this.b[1] * var8);
      if (++this.mixFrame >= this.mixLength) {
         this.main.close();
         this.main = this.incoming;
         this.incoming = null;
         this.rampFrom = var3.rate();
         this.rampLength = var3.rampS() > 0.0 && var3.rate() != 1.0 ? Math.round(var3.rampS() * this.outRate) : 0L;
         this.rampPos = 0L;
         this.mixing.state = 3;
         this.mixing = null;
         this.pending = null;
      }
   }

   private double mainStep() {
      double var1 = 1.0;
      if (this.rampPos < this.rampLength) {
         var1 = this.rampFrom + (1.0 - this.rampFrom) * this.rampPos / this.rampLength;
         this.rampPos++;
      } else if (this.rampLength > 0L) {
         this.rampLength = 0L;
      }

      return var1 * this.main.inRate / this.outRate;
   }

   private static float soft(double var0) {
      double var2 = Math.abs(var0);
      return var2 <= 0.9 ? (float)var0 : (float)(Math.signum(var0) * (0.9 + 0.1 * Math.tanh((var2 - 0.9) / 0.1)));
   }

   private static double clamp(double var0) {
      return var0 < 0.0 ? 0.0 : (var0 > 1.0 ? 1.0 : var0);
   }

   static final class Biquad {
      private double b0 = 1.0;
      private double b1;
      private double b2;
      private double a1;
      private double a2;
      private double x1;
      private double x2;
      private double y1;
      private double y2;

      void highPass(double var1, double var3) {
         double var5 = (Math.PI * 2) * var1 / var3;
         double var7 = Math.cos(var5);
         double var9 = Math.sin(var5) / 1.4142;
         double var11 = 1.0 + var9;
         this.b0 = (1.0 + var7) / 2.0 / var11;
         this.b1 = -(1.0 + var7) / var11;
         this.b2 = this.b0;
         this.a1 = -2.0 * var7 / var11;
         this.a2 = (1.0 - var9) / var11;
      }

      double process(double var1) {
         double var3 = this.b0 * var1 + this.b1 * this.x1 + this.b2 * this.x2 - this.a1 * this.y1 - this.a2 * this.y2;
         this.x2 = this.x1;
         this.x1 = var1;
         this.y2 = this.y1;
         this.y1 = var3;
         return var3;
      }

      void reset() {
         this.x1 = this.x2 = this.y1 = this.y2 = 0.0;
      }
   }

   static final class Deck {
      final Object key;
      final Beats.Pcm pcm;
      final double inRate;
      final double startS;
      private final int ch;
      private short[] buf;
      private int at;
      private boolean ended;
      private long read;
      private long total = Long.MAX_VALUE;
      private float l0;
      private float r0;
      private float l1;
      private float r1;
      private long whole;
      private double frac;
      private final float[] scratch = new float[2];

      Deck(Object var1, MixCore.Opened var2, double var3) {
         this.key = var1;
         this.pcm = var2.pcm();
         this.inRate = var2.pcm().rate();
         this.ch = Math.max(1, var2.pcm().channels());
         this.startS = var3;
         long var5 = Math.max(0L, Math.round((var3 - var2.atS()) * this.inRate));
         float[] var7 = new float[2];
         long var8 = 0L;

         while (var8 < var5 && this.next(var7)) {
            var8++;
         }

         this.read = 0L;
         if (this.total != Long.MAX_VALUE) {
            this.total = 0L;
         }

         this.next(var7);
         this.l0 = var7[0];
         this.r0 = var7[1];
         this.next(var7);
         this.l1 = var7[0];
         this.r1 = var7[1];
      }

      double songTimeS() {
         return this.startS + (this.whole + this.frac) / this.inRate;
      }

      boolean done() {
         return this.whole >= this.total;
      }

      void read(double var1, float[] var3) {
         float var4 = (float)this.frac;
         var3[0] = this.l0 + (this.l1 - this.l0) * var4;
         var3[1] = this.r0 + (this.r1 - this.r0) * var4;
         this.frac += var1;
         if (this.frac >= 1.0) {
            for (float[] var5 = this.scratch; this.frac >= 1.0; this.r1 = var5[1]) {
               this.frac--;
               this.whole++;
               this.l0 = this.l1;
               this.r0 = this.r1;
               this.next(var5);
               this.l1 = var5[0];
            }
         }
      }

      private boolean next(float[] var1) {
         while (!this.ended && (this.buf == null || this.at + this.ch > this.buf.length)) {
            try {
               this.buf = this.pcm.next();
            } catch (Exception var3) {
               this.buf = null;
            }

            this.at = 0;
            if (this.buf == null) {
               this.ended = true;
               this.total = this.read;
            }
         }

         if (this.ended) {
            var1[0] = var1[1] = 0.0F;
            return false;
         } else {
            var1[0] = this.buf[this.at] / 32768.0F;
            var1[1] = this.ch > 1 ? this.buf[this.at + 1] / 32768.0F : var1[0];
            this.at = this.at + this.ch;
            this.read++;
            return true;
         }
      }

      void close() {
         this.pcm.close();
      }
   }

   record Opened(Beats.Pcm pcm, double atS) {
   }

   static final class Transition {
      static final int WAITING = 0;
      static final int OPENED = 1;
      static final int MIXING = 2;
      static final int DONE = 3;
      static final int FAILED = -1;
      final Object from;
      final Object to;
      final Beats.Plan plan;
      final Callable<MixCore.Opened> opener;
      volatile int state;

      Transition(Object var1, Object var2, Beats.Plan var3, Callable<MixCore.Opened> var4) {
         this.from = var1;
         this.to = var2;
         this.plan = var3;
         this.opener = var4;
      }

      MixCore.Transition again() {
         return new MixCore.Transition(this.from, this.to, this.plan, this.opener);
      }
   }
}
