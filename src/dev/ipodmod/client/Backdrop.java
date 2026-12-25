package dev.ipodmod.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;

final class Backdrop {
   static final int DOWN = 8;
   private static final int[] RADII = new int[]{2, 2, 2};

   private Backdrop() {
   }

   static int size(int var0) {
      return size(var0, DOWN);
   }

   static int size(int var0, int down) {
      return Math.max(1, (var0 + down - 1) / down);
   }

   static ByteBuffer blur(ByteBuffer var0, int var1, int var2) {
      return blur(var0, var1, var2, DOWN);
   }

   /** down: how many points of the picture become one, 8 or more; it takes no longer for a large picture then, and looks the same. */
   static ByteBuffer blur(ByteBuffer var0, int var1, int var2, int down) {
      int var3 = size(var1, down);
      int var4 = size(var2, down);
      ByteBuffer var5 = MemoryUtil.memAlloc(var3 * var4 * 4);
      float[][] var6 = blurred(var0, var1, var2, down);

      for (int var7 = 0; var7 < var3 * var4; var7++) {
         var5.put(var7 * 4, (byte)Math.min(255, Math.round(var6[0][var7])));
         var5.put(var7 * 4 + 1, (byte)Math.min(255, Math.round(var6[1][var7])));
         var5.put(var7 * 4 + 2, (byte)Math.min(255, Math.round(var6[2][var7])));
         var5.put(var7 * 4 + 3, (byte)-1);
      }

      return var5;
   }

   static void fill(ByteBuffer var0, int var1, int var2, NativeImage var3) {
      int var4 = size(var1);
      int var5 = size(var2);
      float[][] var6 = blurred(var0, var1, var2, DOWN);

      for (int var7 = 0; var7 < var5; var7++) {
         for (int var8 = 0; var8 < var4; var8++) {
            int var9 = var7 * var4 + var8;
            int var10 = Math.min(255, Math.round(var6[0][var9]));
            int var11 = Math.min(255, Math.round(var6[1][var9]));
            int var12 = Math.min(255, Math.round(var6[2][var9]));
            var3.m_84988_(var8, var7, 0xFF000000 | var12 << 16 | var11 << 8 | var10);
         }
      }
   }

   private static float[][] blurred(ByteBuffer var0, int var1, int var2, int down) {
      int var3 = size(var1, down);
      int var4 = size(var2, down);
      int step = down / 4;
      float[] var5 = new float[var3 * var4];
      float[] var6 = new float[var3 * var4];
      float[] var7 = new float[var3 * var4];

      for (int var8 = 0; var8 < var4; var8++) {
         int var9 = var8 * down;
         int var10 = Math.min(var2, var9 + down);

         for (int var11 = 0; var11 < var3; var11++) {
            int var12 = var11 * down;
            int var13 = Math.min(var1, var12 + down);
            int var14 = 0;
            int var15 = 0;
            int var16 = 0;
            int var17 = 0;

            for (int var18 = var9; var18 < var10; var18 += step) {
               for (int var19 = var12; var19 < var13; var19 += step) {
                  int var20 = (var18 * var1 + var19) * 4;
                  var14 += var0.get(var20) & 255;
                  var15 += var0.get(var20 + 1) & 255;
                  var16 += var0.get(var20 + 2) & 255;
                  var17++;
               }
            }

            int var30 = var8 * var3 + var11;
            var5[var30] = (float)var14 / var17;
            var6[var30] = (float)var15 / var17;
            var7[var30] = (float)var16 / var17;
         }
      }

      float[] var21 = new float[var3 * var4];

      for (float[] var25 : new float[][]{var5, var6, var7}) {
         for (int var29 : RADII) {
            rows(var25, var21, var3, var4, var29);
            columns(var21, var25, var3, var4, var29);
         }
      }

      return new float[][]{var5, var6, var7};
   }

   private static void rows(float[] var0, float[] var1, int var2, int var3, int var4) {
      float var5 = 1.0F / (2 * var4 + 1);

      for (int var6 = 0; var6 < var3; var6++) {
         int var7 = var6 * var2;
         float var8 = 0.0F;

         for (int var9 = -var4; var9 <= var4; var9++) {
            var8 += var0[var7 + Math.max(0, Math.min(var2 - 1, var9))];
         }

         for (int var10 = 0; var10 < var2; var10++) {
            var1[var7 + var10] = var8 * var5;
            var8 += var0[var7 + Math.min(var2 - 1, var10 + var4 + 1)] - var0[var7 + Math.max(0, var10 - var4)];
         }
      }
   }

   private static void columns(float[] var0, float[] var1, int var2, int var3, int var4) {
      float var5 = 1.0F / (2 * var4 + 1);

      for (int var6 = 0; var6 < var2; var6++) {
         float var7 = 0.0F;

         for (int var8 = -var4; var8 <= var4; var8++) {
            var7 += var0[Math.max(0, Math.min(var3 - 1, var8)) * var2 + var6];
         }

         for (int var9 = 0; var9 < var3; var9++) {
            var1[var9 * var2 + var6] = var7 * var5;
            var7 += var0[Math.min(var3 - 1, var9 + var4 + 1) * var2 + var6] - var0[Math.max(0, var9 - var4) * var2 + var6];
         }
      }
   }
}
