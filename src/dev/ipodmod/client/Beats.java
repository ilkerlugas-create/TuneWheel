package dev.ipodmod.client;

import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;

final class Beats {
   static final double HOP_S = 0.0116;
   static final double SURE = 1.9;
   static final double MATCH = 0.035;
   private static final int BINS = 48;

   private Beats() {
   }

   static Beats.Analysis analyze(Beats.Pcm var0) throws IOException {
      float var1 = var0.rate();
      int var2 = Math.max(1, var0.channels());
      int var3 = Math.max(64, Math.round(var1 * 0.0116F));
      double var4 = (double)var3 / var1;
      double var6 = 1.0 - Math.exp(-942.4777960769379 / var1);
      double var8 = 1.0 - Math.exp(-12566.370614359172 / var1);
      double var10 = 1.0 - Math.exp(-1570.7963267948965 / var1);
      double var12 = 1.0 - Math.exp(-21991.14857512855 / var1);
      double var14 = 0.0;
      double var16 = 0.0;
      double var18 = 0.0;
      double var20 = 0.0;
      double var22 = 0.0;
      double var24 = 0.0;
      double var26 = 0.0;
      double var28 = 0.0;
      double var30 = 0.0;
      double var32 = 0.0;
      Beats.Floats var34 = new Beats.Floats();
      Beats.Floats var35 = new Beats.Floats();
      double var36 = 0.0;
      double var38 = 0.0;
      double var40 = 0.0;
      double var42 = 0.0;
      double var44 = 0.0;
      double var46 = 0.0;
      double var48 = 0.0;
      double var50 = 0.0;
      Beats.Floats var52 = new Beats.Floats();
      Beats.Floats var53 = new Beats.Floats();
      Beats.Floats var54 = new Beats.Floats();
      Beats.Floats var55 = new Beats.Floats();
      long var56 = 0L;
      int var58 = 0;

      short[] var59;
      try {
         while ((var59 = var0.next()) != null) {
            for (int var60 = 0; var60 + var2 <= var59.length; var60 += var2) {
               double var61 = (var2 == 1 ? var59[var60] : (var59[var60] + var59[var60 + 1]) * 0.5) / 32768.0;
               var36 += var6 * (var61 - var36);
               var38 += var6 * (var36 - var38);
               var40 += var8 * (var61 - var40);
               var42 += var8 * (var40 - var42);
               double var63 = var38;
               double var65 = var42 - var38;
               double var67 = var61 - var42;
               var44 += var63 * var63;
               var46 += var65 * var65;
               var48 += var67 * var67;
               var50 += var61 * var61;
               if (var2 > 1) {
                  double var69 = (var59[var60] - var59[var60 + 1]) * 0.5 / 32768.0;
                  var14 += var10 * (var61 - var14);
                  var16 += var10 * (var14 - var16);
                  var18 += var12 * (var61 - var18);
                  var20 += var12 * (var18 - var20);
                  var22 += var10 * (var69 - var22);
                  var24 += var10 * (var22 - var24);
                  var26 += var12 * (var69 - var26);
                  var28 += var12 * (var26 - var28);
                  double var71 = var20 - var16;
                  double var73 = var28 - var24;
                  var30 += var71 * var71;
                  var32 += var73 * var73;
               }

               var56++;
               if (++var58 == var3) {
                  var52.add(var44 / var3);
                  var53.add(var46 / var3);
                  var54.add(var48 / var3);
                  var55.add(var50 / var3);
                  var34.add(var30 / var3);
                  var35.add(var32 / var3);
                  var30 = 0.0;
                  var32 = 0.0;
                  var50 = 0.0;
                  var48 = 0.0;
                  var46 = 0.0;
                  var44 = 0.0;
                  var58 = 0;
               }
            }
         }
      } finally {
         var0.close();
      }

      int var107 = var55.size;
      double var108 = (double)var56 / var1;
      if (var107 < 400) {
         return null;
      }

      double[] var109 = new double[var107];

      for (int var64 = 0; var64 < var107; var64++) {
         var109[var64] = 10.0 * Math.log10(var55.v[var64] + 1.0E-12);
      }

      double[] var110 = smoothDb(var55.v, var107, (int)Math.round(0.1 / var4));
      double[] var111 = smoothDb(var55.v, var107, (int)Math.round(2.0 / var4));
      double var66 = median(var111, -70.0);
      if (Double.isNaN(var66)) {
         return null;
      }

      int var68 = 0;
      int var112 = var107 - 1;

      while (var68 < var107 && var110[var68] < var66 - 30.0) {
         var68++;
      }

      while (var112 > var68 && var110[var112] < var66 - 30.0) {
         var112--;
      }

      if (var112 - var68 < 400) {
         return null;
      }

      int var70 = var112;

      while (var70 > var68 && var111[var70] < var66 - 8.0) {
         var70--;
      }

      double var113 = var68 * var4;
      double var114 = (var112 + 1) * var4;
      double var75 = (var70 + 1) * var4;
      double[] var77 = var2 > 1 ? vocals(var34.v, var35.v, var107, var4, var68, var112, var108) : new double[]{Double.NaN, Double.NaN};
      double[] var78 = new double[var107];
      double[] var79 = new double[var107];

      for (int var80 = 1; var80 < var107; var80++) {
         if (!(var109[var80] < var66 - 35.0)) {
            double var81 = Math.max(0.0, Math.log(var52.v[var80] + 1.0E-9) - Math.log(var52.v[var80 - 1] + 1.0E-9));
            double var83 = Math.max(0.0, Math.log(var53.v[var80] + 1.0E-9) - Math.log(var53.v[var80 - 1] + 1.0E-9));
            double var85 = Math.max(0.0, Math.log(var54.v[var80] + 1.0E-9) - Math.log(var54.v[var80 - 1] + 1.0E-9));
            var78[var80] = 1.2 * var81 + var83 + 0.8 * var85;
            var79[var80] = var81;
         }
      }

      double[] var115 = detrend(var78, 10);
      double[] var116 = detrend(var79, 10);
      double var82 = tempo(var115, var68, var112, var4);
      if (var82 <= 0.0) {
         return new Beats.Analysis(var108, var113, var114, var75, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, var77[0], var77[1]);
      }

      double[] var84 = fold(var115, var68, var112, var82, 0.02, 81);
      var82 = var84[0];
      int var118 = Math.min(var112, var68 + (int)Math.round(20.0 / var4));
      int var86 = Math.max(var68, var70 - (int)Math.round(30.0 / var4));
      double[] var87 = local(var115, var116, var68, var118, var82);
      double[] var88 = local(var115, var116, var86, var70, var82);
      double var89 = var87[0];
      double var91 = var87[1];
      double var93 = Math.ceil((var68 - 0.5 - var91) / var89);
      double var95 = var91 + var93 * var89;
      if (((long)var93 & 1L) != (long)var87[3]) {
         var95 += var89;
      }

      double var97 = var88[0];
      double var99 = var88[1];
      double var101 = Math.floor((var70 - var99) / var97);
      double var103 = var99 + var101 * var97;
      if (((long)var101 & 1L) != (long)var88[3]) {
         var103 -= var97;
      }

      return new Beats.Analysis(
         var108, var113, var114, var75, (var95 + 0.5) * var4, var89 * var4, var87[2], (var103 + 0.5) * var4, var97 * var4, var88[2], var77[0], var77[1]
      );
   }

   private static double[] vocals(double[] var0, double[] var1, int var2, double var3, int var5, int var6, double var7) {
      double[] var9 = new double[]{Double.NaN, Double.NaN};
      int var10 = Math.max(1, (int)Math.round(0.25 / var3));
      double[] var11 = smoothDb(var0, var2, var10);
      double[] var12 = smoothDb(var1, var2, var10);
      double[] var13 = new double[var2];

      for (int var14 = 0; var14 < var2; var14++) {
         var13[var14] = var11[var14] - var12[var14];
      }

      double[] var38 = Arrays.copyOfRange(var11, var5, var6 + 1);
      double[] var15 = Arrays.copyOfRange(var13, var5, var6 + 1);
      double var16 = median(var38, -90.0);
      double[] var18 = (double[])var15.clone();
      Arrays.sort(var18);
      double var19 = var18.length == 0 ? Double.NaN : var18[(int)(var18.length * 0.15)];
      double var21 = var18.length == 0 ? Double.NaN : var18[(int)(var18.length * 0.85)];
      if (!Double.isNaN(var16) && !Double.isNaN(var19)) {
         if (!(var19 > 25.0) && !(var21 - var19 < 4.0)) {
            double var23 = var19 + Math.max(3.0, 0.4 * (var21 - var19));
            boolean[] var25 = new boolean[var2];
            int var26 = 0;

            for (int var27 = var5; var27 <= var6; var27++) {
               var25[var27] = var13[var27] > var23 && var11[var27] > var16 - 6.0;
               if (var25[var27]) {
                  var26++;
               }
            }

            int var39 = var6 - var5 + 1;
            if (!(var26 < var39 * 0.08) && !(var26 > var39 * 0.92)) {
               int var28 = (int)Math.round(1.5 / var3);
               int var29 = (int)Math.round(0.3 / var3);
               double var30 = Double.NaN;
               double var32 = Double.NaN;
               int var34 = var5;

               while (var34 <= var6) {
                  if (!var25[var34]) {
                     var34++;
                  } else {
                     int var35 = var34;
                     int var36 = var34;

                     for (int var37 = 0; var34 <= var6 && var37 <= var29; var34++) {
                        if (var25[var34]) {
                           var36 = var34;
                           var37 = 0;
                        } else {
                           var37++;
                        }
                     }

                     if (var36 - var35 + 1 >= var28) {
                        if (Double.isNaN(var30)) {
                           var30 = var35 * var3;
                        }

                        var32 = (var36 + 1) * var3;
                     }
                  }
               }

               if (Double.isNaN(var30) || var30 > 0.5 * var7) {
                  var30 = Double.NaN;
               }

               if (Double.isNaN(var32) || var32 < 0.5 * var7) {
                  var32 = Double.NaN;
               }

               return new double[]{var30, var32};
            } else {
               return var9;
            }
         } else {
            return var9;
         }
      } else {
         return var9;
      }
   }

   private static double tempo(double[] var0, int var1, int var2, double var3) {
      int var5 = (int)Math.floor(0.3 / var3);
      int var6 = (int)Math.ceil(1.0909090909090908 / var3);
      if (var2 - var1 < var6 * 4) {
         return 0.0;
      }

      double[] var7 = new double[var6 + 2];

      for (int var8 = var5 - 1; var8 <= var6 + 1; var8++) {
         double var9 = 0.0;

         for (int var11 = var1; var11 + var8 <= var2; var11++) {
            var9 += var0[var11] * var0[var11 + var8];
         }

         var7[var8] = var9 / (var2 - var1 - var8);
      }

      int var19 = -1;
      double var20 = 0.0;

      for (int var21 = var5; var21 <= var6; var21++) {
         if (!(var7[var21] < var7[var21 - 1]) && !(var7[var21] < var7[var21 + 1])) {
            double var12 = 60.0 / (var21 * var3);
            double var14 = Math.log(var12 / 115.0) / Math.log(2.0) / 0.9;
            double var16 = var7[var21] * Math.exp(-0.5 * var14 * var14);
            if (var16 > var20) {
               var20 = var16;
               var19 = var21;
            }
         }
      }

      if (var19 < 0) {
         return 0.0;
      }

      double var22 = var7[var19 - 1];
      double var13 = var7[var19];
      double var15 = var7[var19 + 1];
      double var17 = var22 - 2.0 * var13 + var15;
      return var19 + (var17 < 0.0 ? 0.5 * (var22 - var15) / var17 : 0.0);
   }

   private static double[] fold(double[] var0, int var1, int var2, double var3, double var5, int var7) {
      double[] var8 = new double[]{var3, 0.0, 0.0};
      double[] var9 = new double[48];

      for (int var10 = 0; var10 < var7; var10++) {
         double var11 = var7 == 1 ? var3 : var3 * (1.0 - var5 + 2.0 * var5 * var10 / (var7 - 1));
         Arrays.fill(var9, 0.0);

         for (int var13 = var1; var13 <= var2; var13++) {
            if (!(var0[var13] <= 0.0)) {
               double var14 = var13 / var11 % 1.0 * 48.0;
               int var16 = (int)var14;
               double var17 = var14 - var16;
               var9[var16 % 48] = var9[var16 % 48] + var0[var13] * (1.0 - var17);
               var9[(var16 + 1) % 48] = var9[(var16 + 1) % 48] + var0[var13] * var17;
            }
         }

         double var33 = 0.0;
         double var15 = -1.0;
         int var34 = 0;
         double[] var18 = new double[48];

         for (int var19 = 0; var19 < 48; var19++) {
            var18[var19] = 0.25 * var9[(var19 + 48 - 1) % 48] + 0.5 * var9[var19] + 0.25 * var9[(var19 + 1) % 48];
            var33 += var18[var19];
         }

         for (int var35 = 0; var35 < 48; var35++) {
            if (var18[var35] > var15) {
               var15 = var18[var35];
               var34 = var35;
            }
         }

         double var36 = var33 / 48.0;
         double var21 = var36 > 0.0 ? var15 / var36 : 0.0;
         if (var21 > var8[2]) {
            double var23 = var18[(var34 + 48 - 1) % 48];
            double var25 = var18[var34];
            double var27 = var18[(var34 + 1) % 48];
            double var29 = var23 - 2.0 * var25 + var27;
            double var31 = var34 + (var29 < 0.0 ? 0.5 * (var23 - var27) / var29 : 0.0);
            var8 = new double[]{var11, (var31 / 48.0 % 1.0 + 1.0) % 1.0 * var11, var21};
         }
      }

      return var8;
   }

   private static double[] local(double[] var0, double[] var1, int var2, int var3, double var4) {
      double[] var6 = fold(var0, var2, var3, var4, 0.006, 13);
      double var7 = var6[0];
      double var9 = var6[1];
      double var11 = 0.0;
      double var13 = 0.0;
      long var15 = (long)Math.ceil((var2 - var9) / var7);

      for (long var17 = var15; var9 + var17 * var7 <= var3; var17++) {
         int var19 = (int)Math.round(var9 + var17 * var7);
         double var20 = 0.0;

         for (int var22 = -1; var22 <= 1; var22++) {
            if (var19 + var22 >= 0 && var19 + var22 < var1.length) {
               var20 = Math.max(var20, var1[var19 + var22]);
            }
         }

         if ((var17 & 1L) == 0L) {
            var11 += var20;
         } else {
            var13 += var20;
         }
      }

      return new double[]{var7, var9, var6[2], var13 > var11 ? 1.0 : 0.0};
   }

   static Beats.Plan plan(Beats.Analysis var0, Beats.Analysis var1) {
      return plan(var0, var1, Double.NaN, Double.NaN);
   }

   static Beats.Plan plan(Beats.Analysis var0, Beats.Analysis var1, double var2, double var4) {
      if (var0 != null && var1 != null) {
         if (!Double.isNaN(var2) && !Double.isNaN(var4)) {
            Beats.Plan var6 = vocalPlan(var0, var1, var2, var4);
            if (var6 != null) {
               return var6;
            }
         }

         return beatPlan(var0, var1);
      } else {
         return null;
      }
   }

   private static double matchRate(Beats.Analysis var0, Beats.Analysis var1) {
      boolean var2 = var0.outroConf() >= 1.9 && var1.introConf() >= 1.9 && var0.outroPeriodS() > 0.0 && var1.introPeriodS() > 0.0;
      if (!var2) {
         return 0.0;
      }

      double var3 = 0.0;

      for (double var8 : new double[]{1.0, 2.0, 0.5}) {
         double var10 = var1.introPeriodS() * var8 / var0.outroPeriodS();
         if (var3 == 0.0 || Math.abs(Math.log(var10)) < Math.abs(Math.log(var3))) {
            var3 = var10;
         }
      }

      return Math.abs(var3 - 1.0) <= 0.035 ? var3 : 0.0;
   }

   private static Beats.Plan vocalPlan(Beats.Analysis var0, Beats.Analysis var1, double var2, double var4) {
      double var6 = Math.max(20.0, 0.4 * var0.durationS());
      if (!(var2 < var6) && !(var2 > var0.durationS()) && !(var2 < 0.5 * var0.durationS())) {
         double var8 = Math.max(0.0, var1.audibleStartS() - 0.05);
         if (!(var4 < var8) && !(var4 > var1.durationS() - 30.0) && !(var4 > 0.5 * var1.durationS())) {
            double var10 = matchRate(var0, var1);
            if (var10 > 0.0) {
               double var12 = var0.outroPeriodS();
               double var14 = var1.introPeriodS();
               double var16 = 2.0 * var12;
               double var18 = var0.outroBeatS() + Math.ceil((var2 - 0.25 * var12 - var0.outroBeatS()) / var16) * var16;
               double var20 = 2.0 * var14;
               double var22 = var1.introBeatS() + Math.round((var4 - var1.introBeatS()) / var20) * var20;
               if (var22 - var4 > 0.5 * var14) {
                  var22 -= var20;
               }

               int var24 = 0;

               for (int var28 : new int[]{32, 16, 8, 4, 2}) {
                  double var29 = var28 * var12;
                  if (var29 <= 16.0 && var22 - var10 * var29 >= var8 && var18 - var29 >= var6) {
                     var24 = var28;
                     break;
                  }
               }

               if (var24 > 0 && var22 >= 0.0) {
                  int var39 = 8;

                  while (var39 > 2 && var18 + var39 * var12 > var0.audibleEndS() + var12) {
                     var39 /= 2;
                  }

                  double var40 = var24 * var12;
                  double var41 = (var24 + var39) * var12;
                  double var30 = var18 - var40;
                  double var32 = var22 - var10 * var40;
                  if (var32 + var10 * var41 <= var1.durationS() - 5.0) {
                     return new Beats.Plan(var30, var32, var10, var41, true, var10 != 1.0 ? 8.0 : 0.0, var40 / var41, true);
                  }
               }
            }

            double var34 = Math.min(8.0, Math.max(0.5, var4 - var8));
            double var36 = Math.max(0.0, var4 - var34);
            var34 = Math.max(0.25, var4 - var36);
            if (var2 - var34 < var6) {
               var34 = var2 - var6;
               if (var34 < 0.5) {
                  return null;
               }

               var36 = var4 - var34;
            }

            double var37 = Math.min(3.0, Math.max(0.75, var0.audibleEndS() - var2));
            double var38 = var34 + var37;
            return var36 + var38 > var1.durationS() - 5.0 ? null : new Beats.Plan(var2 - var34, var36, 1.0, var38, false, 0.0, var34 / var38, true);
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private static Beats.Plan beatPlan(Beats.Analysis var0, Beats.Analysis var1) {
      if (var0 != null && var1 != null) {
         boolean var2 = var0.outroConf() >= 1.9 && var1.introConf() >= 1.9 && var0.outroPeriodS() > 0.0 && var1.introPeriodS() > 0.0;
         double var3 = 1.0;
         boolean var5 = false;
         if (var2) {
            double var6 = var0.outroPeriodS();
            double var8 = var1.introPeriodS();
            double var10 = 0.0;

            for (double var15 : new double[]{1.0, 2.0, 0.5}) {
               double var17 = var8 * var15 / var6;
               if (var10 == 0.0 || Math.abs(Math.log(var17)) < Math.abs(Math.log(var10))) {
                  var10 = var17;
               }
            }

            if (Math.abs(var10 - 1.0) <= 0.035) {
               var3 = var10;
               var5 = true;
            }
         }

         double var21;
         double var23;
         double var24;
         if (var5) {
            double var25 = var0.outroPeriodS();
            double var26 = var1.introPeriodS();
            int var16 = 16;
            if (var16 * var25 > 12.0) {
               var16 = 8;
            } else if (var16 * var25 < 5.5) {
               var16 = 32;
            }

            var24 = var16 * var25;
            double var27 = Math.min(var0.bodyEndS() - 0.55 * var24, var0.audibleEndS() - 0.95 * var24);
            var21 = var0.outroBeatS() + Math.round((var27 - var0.outroBeatS()) / (2.0 * var25)) * 2L * var25;
            double var19 = 2.0 * var26;
            var23 = var1.introBeatS() - Math.ceil((var1.introBeatS() - var1.audibleStartS() - 0.02) / var19) * var19;
            if (var23 < 0.0) {
               var23 += var19;
            }
         } else {
            var24 = 6.0;
            var21 = Math.min(var0.bodyEndS() - 0.5 * var24, var0.audibleEndS() - var24);
            var23 = Math.max(0.0, var1.audibleStartS() - 0.05);
         }

         var21 = Math.max(var21, var0.audibleEndS() - 45.0);
         if (!(var21 < Math.max(20.0, 0.4 * var0.durationS())) && !(var21 + 0.5 * var24 > var0.durationS())) {
            return var23 + var3 * var24 > var1.durationS() - 5.0
               ? null
               : new Beats.Plan(var21, var23, var3, var24, var5, var5 && var3 != 1.0 ? 8.0 : 0.0, 0.5, false);
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   static double nextSongTime(Beats.Plan var0, double var1) {
      double var3 = var0.rate();
      double var5 = var0.lengthS();
      double var7 = var0.rampS();
      if (var1 <= var5) {
         return var0.bStartS() + var3 * var1;
      } else {
         double var9 = var1 - var5;
         if (var7 <= 0.0) {
            return var0.bStartS() + var3 * var5 + var9;
         } else {
            return var9 <= var7
               ? var0.bStartS() + var3 * var5 + var3 * var9 + (1.0 - var3) * var9 * var9 / (2.0 * var7)
               : var0.bStartS() + var3 * var5 + (var3 + 1.0) / 2.0 * var7 + (var9 - var7);
         }
      }
   }

   private static double[] smoothDb(double[] var0, int var1, int var2) {
      double[] var3 = new double[var1];
      double[] var4 = new double[var1 + 1];

      for (int var5 = 0; var5 < var1; var5++) {
         var4[var5 + 1] = var4[var5] + var0[var5];
      }

      for (int var8 = 0; var8 < var1; var8++) {
         int var6 = Math.max(0, var8 - var2);
         int var7 = Math.min(var1, var8 + var2 + 1);
         var3[var8] = 10.0 * Math.log10((var4[var7] - var4[var6]) / (var7 - var6) + 1.0E-12);
      }

      return var3;
   }

   private static double median(double[] var0, double var1) {
      double[] var3 = Arrays.stream(var0).filter(var2 -> var2 > var1).sorted().toArray();
      return var3.length == 0 ? Double.NaN : var3[var3.length / 2];
   }

   private static double[] detrend(double[] var0, int var1) {
      int var2 = var0.length;
      double[] var3 = new double[var2 + 1];
      double[] var4 = new double[var2];

      for (int var5 = 0; var5 < var2; var5++) {
         var3[var5 + 1] = var3[var5] + var0[var5];
      }

      for (int var8 = 0; var8 < var2; var8++) {
         int var6 = Math.max(0, var8 - var1);
         int var7 = Math.min(var2, var8 + var1 + 1);
         var4[var8] = Math.max(0.0, var0[var8] - (var3[var7] - var3[var6]) / (var7 - var6));
      }

      return var4;
   }

   record Analysis(
      double durationS,
      double audibleStartS,
      double audibleEndS,
      double bodyEndS,
      double introBeatS,
      double introPeriodS,
      double introConf,
      double outroBeatS,
      double outroPeriodS,
      double outroConf,
      double vocalInS,
      double vocalOutS
   ) {
      String describe() {
         return String.format(
            Locale.ROOT,
            "%.1f s, sound %.2f-%.2f s, body to %.1f s; intro %.1f BPM (sure %.2f) kick at %.3f s; outro %.1f BPM (sure %.2f) kick at %.3f s; vocals %.1f-%.1f s",
            this.durationS,
            this.audibleStartS,
            this.audibleEndS,
            this.bodyEndS,
            bpm(this.introPeriodS),
            this.introConf,
            this.introBeatS,
            bpm(this.outroPeriodS),
            this.outroConf,
            this.outroBeatS,
            this.vocalInS,
            this.vocalOutS
         );
      }

      private static double bpm(double var0) {
         return var0 > 0.0 ? 60.0 / var0 : 0.0;
      }
   }

   private static final class Floats {
      double[] v = new double[4096];
      int size;

      void add(double var1) {
         if (this.size == this.v.length) {
            this.v = Arrays.copyOf(this.v, this.size * 2);
         }

         this.v[this.size++] = var1;
      }
   }

   interface Pcm {
      float rate();

      int channels();

      short[] next() throws IOException;

      void close();
   }

   record Plan(double aStartS, double bStartS, double rate, double lengthS, boolean matched, double rampS, double handoff, boolean vocal) {
      double handoffS() {
         return this.aStartS + this.handoff * this.lengthS;
      }

      String describe() {
         return String.format(
            Locale.ROOT,
            "%s%s at %.3f s into the next from %.3f s, %.2f s long, rate %.4f, hand-over at %.0f%%",
            this.vocal ? "vocal-to-vocal " : "",
            this.matched ? "beat-matched mix" : "crossfade",
            this.aStartS,
            this.bStartS,
            this.lengthS,
            this.rate,
            this.handoff * 100.0
         );
      }
   }
}
