package dev.ipodmod.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.BufferVertexConsumer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

final class IpodDisplay {
   private static final int FULL_BRIGHT = 15728880;
   private static final float SCREEN_R = 6.0F;
   private static final float PANEL_M = 4.1F;
   private static final float PANEL_R = 5.6F;
   private static final float NARROW_W = 68.0F;
   private static final float LINE = 0.28F;
   private static final float SEP_Y = 15.66F;
   private static final float TITLE_X = 6.65F;
   private static final float TITLE_BASE = 12.25F;
   private static final float TITLE_EM = 3.9F;
   private static final float STATUS_CY = 11.1F;
   private static final float ROW_TOP = 18.26F;
   private static final float ROW_H = 10.375F;
   private static final float PILL_H = 10.31F;
   private static final float INSET = 2.49F;
   private static final float TEXT_X = 6.7F;
   private static final float ROW_EM = 4.0F;
   private static final float CHEV_X = 7.27F;
   private static final float CHEV_W = 1.43F;
   private static final float CHEV_H = 2.42F;
   private static final float CHEV_T = 0.42F;
   private static final float LIST_BOTTOM = 2.0F;
   private static final long ARROW_IN = 150000000L;
   private static final float PRESS_SHRINK = 0.035F;
   private static final float PRESS_NUDGE = 0.7F;
   private static final int WHITE = -1;
   private static final int ROW_TEXT = -3289647;
   private static final int SOFT_TEXT = -1929379841;
   private static final int GLASS_TINT = -869651922;
   private static final int GLASS_SOLID = -13750477;
   private static final int RIM_TOP = 620756991;
   private static final int RIM = 646350472;
   private static final int SEPARATOR = 865178003;
   private static final int PILL = 872415231;
   private static final int PILL_SHINE = 788529151;
   private static final int CLEAR = 16777215;
   private static final int PILL_PRESSED = 1644167167;
   private static final int PILL_SHINE_PRESSED = 1560281087;
   private static final int ICON = -2039070;
   private static final int BATTERY_RIM = -4013627;
   private static final int BATTERY_FILL = -8527966;
   private static final int BAR_TRACK = 956301311;
   private static final int PAPER = -134217729;
   private static final int INK = -14869217;
   private static final int INK_SOFT = -9539981;
   private static final int RIM_LIGHT = 436207616;
   private static final int SEPARATOR_LIGHT = 436207616;
   private static final int BATTERY_RIM_LIGHT = -12961220;
   private static final int BATTERY_FILL_LIGHT = -13318311;
   private static final int BUTTON = -1;
   private static final int BUTTON_PRESSED = -1644821;
   private static final int BUTTON_RIM = 603979776;
   private static final int OFF_TOP = -15461353;
   private static final int OFF = -16185077;
   private static final float OFF_TOP_H = 0.22F;
   private static final float OFF_BACK = -0.05F;
   private static final float SHEEN = 0.045F;
   private static final float SHEEN_Y0 = 0.3F;
   private static final float SHEEN_YM = 0.58F;
   private static final float SHEEN_Y1 = 0.93F;
   private static final float SHEEN_X0 = 0.4F;
   private static final float SHEEN_X1 = 0.15F;
   private static final float SHEEN_W0 = 0.035F;
   private static final float SHEEN_W1 = 0.06F;
   @Nullable
   private static ResourceLocation white;
   /** What is moving on each iPod's screen; kept per iPod, since another player's iPod may be drawn in the same frame. */
   private static final Map<UUID, IpodDisplay.Look> LOOKS = Ipods.map();
   private static IpodDisplay.Look look = new IpodDisplay.Look();
   private static final long ISLAND_GROW = 560000000L;
   private static final long ISLAND_APPEAR = 90000000L;
   private static final long ISLAND_IN_AFTER = 90000000L;
   private static final long ISLAND_IN = 240000000L;
   private static final long ISLAND_HOLD = 1500000000L;
   private static final long ISLAND_OUT = 140000000L;
   private static final long ISLAND_SHRINK_AFTER = 60000000L;
   private static final long ISLAND_SHRINK = 300000000L;
   private static final long ISLAND_TINT_AFTER = 100000000L;
   private static final long ISLAND_TINT = 240000000L;
   private static final long SLASH_IN_AFTER = 180000000L;
   private static final long SLASH_IN = 260000000L;
   private static final long SLASH_OUT = 170000000L;
   private static final long SWING_AFTER = 60000000L;
   private static final long RING_AFTER = 150000000L;
   private static final long WORD_AFTER = 60000000L;
   private static final float ISLAND_W0 = 26.0F;
   private static final float ISLAND_H0 = 6.6F;
   private static final float ISLAND_W = 50.0F;
   private static final float ISLAND_H = 8.8F;
   private static final float ISLAND_CY = 9.88F;
   private static final float ISLAND_BACK = -0.08F;
   private static final int SILENT_DISC = -50384;
   private static final int SILENT_WORD = -47814;
   private static final int RING_DISC = 1644167167;
   private static final int ISLAND_SMOKE = -1290003426;
   private static final float[] BX = new float[4];
   private static final float[] BY = new float[4];
   private static final float[] SX = new float[4];
   private static final float[] SY = new float[4];
   private static final int[] SC = new int[4];
   private static final float MUTED_W = 4.6F;
   private static final int GLASS_UNDER = -13882320;
   private static final int PAPER_UNDER = -263173;
   private static final float CF_SIZE = 42.0F;
   private static final float CF_TOP = 24.66F;
   private static final float CF_TURN = (float)Math.toRadians(55.0);
   private static final float CF_EYE = 217.14F;
   private static final float CF_FIRST = 19.949999F;
   private static final float CF_STEP = 10.542F;
   private static final int CF_SIDE = 3;
   private static final int CF_STRIPS = 6;
   private static final float CF_GAP = 0.6F;
   private static final float CF_REFLECT = 0.38F;
   private static final int CF_REFLECT_TOP = 1392508927;
   private static final float CF_GLOW_W = 64.0F;
   private static final float CF_GLOW_H = 42.0F;
   private static final float CF_GLOW = 0.3F;
   private static final float CF_TITLE_EM = 4.6F;
   private static final float CF_ARTIST_EM = 3.6F;
   private static final float CF_TITLE_BASE = 88.119995F;
   private static final float CF_ARTIST_BASE = 92.71999F;
   private static final float CF_BUTTON_X = 44.772F;
   private static final float CF_BUTTON_R = 3.9F;
   private static final float CF_BUTTON_Y = 89.31999F;
   private static final float CF_PRESS = 0.04F;
   private static final float CF_BACK = 0.42F;
   private static final float CF_RANK = 0.01F;
   private static final List<IpodDisplay.Flow> FLOW = new ArrayList<>();
   private static final long CAP_OUT = 170000000L;
   private static final long CAP_IN = 360000000L;
   private static final long[] CAP_DELAY = new long[]{80000000L, 130000000L};
   private static final float[] CAP_TRAVEL = new float[]{7.0F, 4.5F};
   private static final float CAP_DRIFT = 4.0F;
   private static final float CAP_SCALE = 0.955F;
   private static final float[] EX = new float[7];
   private static final float[] ETOP = new float[7];
   private static final float[] EBOT = new float[7];
   private static final float[] EU = new float[7];
   private static final float[] EK = new float[7];
   private static int eSide;
   private static final float[] QX = new float[4];
   private static final float[] QY = new float[4];
   private static final float[] QU = new float[4];
   private static final float[] QV = new float[4];
   private static final float[] QK = new float[4];
   private static final int[] QC = new int[4];
   private static final long LYRICS_LAG_MS = 200L;
   private static final long LOOP_SPIN_ON = 720000000L;
   private static final long LOOP_SPIN_OFF = 380000000L;
   private static final long LOOP_TINT = 240000000L;
   private static final long LOOP_FLASH = 560000000L;
   private static final long LOOP_ONE_AFTER = 260000000L;
   private static final long LOOP_ONE_IN = 300000000L;
   private static final long LOOP_ONE_OUT = 140000000L;
   private static final int LOOP_ON = 1207959551;
   private static final int LOOP_FLASH_FILL = -1627389953;
   private static final int LOOP_FLASH_RIM = -637534209;
   private static final long VOLUME_HOLD = 1800000000L;
   static final long LYRICS_AFTER_MS = 15000L;
   /** How much later than the browser says a sound is heard. */
   private static final long WEB_LATE_MS = 100L;
   static boolean showingLyrics;
   static float lyricWords = -1.0F;
   private static final float LYRIC_MAX = 11.0F;
   private static final float LYRIC_MIN = 4.4F;
   private static final float LYRIC_LEADING = 1.16F;
   private static final int LYRIC_DIM = -1929379841;
   private static final long LINE_FADE_MS = 150L;
   private static final float GROW = 1.15F;
   private static final long GROW_IN_MS = 180L;
   private static final long GROW_OUT_MS = 220L;
   private static final long BREATH_MS = 250L;
   private static final float PACE_SLACK = 2.5F;
   private static final Pattern VOWELS = Pattern.compile("[aeiouyıöüâêîôûàèìòùáéíóúäë]+", 66);
   private static final Set<String> ENGLISH = Set.of(
      "the",
      "you",
      "i",
      "i'm",
      "me",
      "my",
      "your",
      "and",
      "to",
      "it",
      "is",
      "in",
      "of",
      "that",
      "what",
      "don't",
      "can't",
      "know",
      "love",
      "we",
      "all",
      "this",
      "with",
      "for",
      "oh",
      "yeah",
      "baby",
      "just",
      "like",
      "got",
      "she",
      "he",
      "they",
      "never",
      "when"
   );
   @Nullable
   private static IpodDisplay.LyricPage lyricPage;
   @Nullable
   private static Lyrics paceOf;
   private static long pace;

   private IpodDisplay() {
   }

   static ResourceLocation white() {
      if (white == null) {
         NativeImage var0 = new NativeImage(1, 1, false);
         var0.m_84988_(0, 0, -1);
         white = Minecraft.m_91087_().m_91097_().m_118490_("ipodmod_white", new DynamicTexture(var0));
      }

      return white;
   }

   static void drawOff(Matrix4f var0, MultiBufferSource var1, float var2, float var3) {
      off(new IpodDisplay.Canvas(var0, var1, var2, var3), 1.0F);
   }

   static void forgetAll() {
      LOOKS.clear();
      look = new IpodDisplay.Look();
   }

   static void draw(Matrix4f var0, MultiBufferSource var1, float var2, float var3) {
      look = Ipods.of(LOOKS, IpodDisplay.Look::new);
      IpodUi.update();
      float var4 = IpodPower.dark();
      boolean var5 = islandShowing();
      if (var4 >= 1.0F) {
         off(new IpodDisplay.Canvas(var0, var1, var2, var3), 1.0F);
      } else {
         IpodFont.begin();
         IpodDisplay.Canvas var6 = new IpodDisplay.Canvas(var0, var1, var2, var3);
         IpodUi.Page var7 = IpodUi.current();
         IpodUi.Page var8 = IpodUi.leaving();
         ResourceLocation var9 = IpodVideo.frame();
         ResourceLocation var10 = IpodVideo.blur();
         RenderType var11 = var9 == null ? null : var6.picture("video", var9);
         RenderType var12 = var10 == null ? null : (var6.frosted ? IpodRenderTypes.frosted(var10) : var6.picture("blur", var10));
         ResourceLocation var13 = IpodPlayer.cover();
         boolean var14 = var7.kind == IpodUi.Kind.NOW_PLAYING
            || var7.kind == IpodUi.Kind.MEDIA
            || var8 != null && (var8.kind == IpodUi.Kind.NOW_PLAYING || var8.kind == IpodUi.Kind.MEDIA);
         boolean var15 = var13 != null && var14 && IpodPlayer.source() != Media.PODCASTS;
         if (var6.sdf) {
            var1.m_6299_(var11 != null ? var11 : var6.base);
            var1.m_6299_(var6.edge);
         } else if (var11 != null) {
            var1.m_6299_(var11);
         }

         if (var12 != null) {
            var1.m_6299_(var12);
         }

         var1.m_6299_(var6.glass);
         IpodUi.Page var16 = var7.kind == IpodUi.Kind.COVER_FLOW ? var7 : (var8 != null && var8.kind == IpodUi.Kind.COVER_FLOW ? var8 : null);
         FLOW.clear();
         if (var16 != null) {
            flowLayers(var6, var16);
         }

         if (var15) {
            var1.m_6299_(var6.picture("cover", var13));
         }

         if ((var7.kind == IpodUi.Kind.WEB || var8 != null && var8.kind == IpodUi.Kind.WEB) && WebPlayer.cover() != null) {
            var1.m_6299_(var6.picture("web_cover", WebPlayer.cover()));
         }

         boolean var17 = IpodPlayer.source() == Media.VIDEOS && var14 && VideoFrames.showCurrent();
         if (var17) {
            var1.m_6299_(var6.cover("video_play", VideoFrames.TEXTURE));
         }

         if ((var7.kind == IpodUi.Kind.PHOTO || var8 != null && var8.kind == IpodUi.Kind.PHOTO) && PhotoView.HAND.ready()) {
            var1.m_6299_(var6.picture("photo", PhotoView.HAND.texture));
         }

         if (IpodFont.ok()) {
            var1.m_6299_(var6.glyphs);
         }

         if (var4 > 0.0F) {
            var1.m_6299_(var6.shade);
         }

         RenderType var18 = var5 && var10 != null
            ? (
               var6.frosted
                  ? IpodRenderTypes.frosted(var10, "island")
                  : (var6.sdf ? IpodRenderTypes.shape("island_blur", var10, false) : IpodRenderTypes.layer("island_blur", var10))
            )
            : null;
         if (var5) {
            if (var18 != null) {
               var1.m_6299_(var18);
            }

            var1.m_6299_(var6.island);
            if (IpodFont.ok()) {
               var1.m_6299_(var6.islandGlyphs);
            }
         }

         background(var6, var11);
         float var19 = panelWidth(var7, var2);
         if (!look.panelSeen) {
            look.panel.snap(var19);
            look.panelSeen = true;
         } else {
            look.panel.set(var19);
         }

         IpodDisplay.Box var20 = new IpodDisplay.Box(4.1F, 4.1F, 4.1F + look.panel.value(), var3 - 4.1F);
         float var21 = whiteness(var7, var8);
         glass(var6, var12, var20, var21);
         statusIcons(var6, var20, var21);
         var6.bounds = var20;
         if (var8 != null) {
            float var22 = IpodUi.slideProgress();
            int var23 = IpodUi.direction();
            var6.dx = -var23 * var22 * var20.w();
            var6.alpha = 1.0F - var22;
            page(var6, var8);
            var6.dx = var23 * (1.0F - var22) * var20.w();
            var6.alpha = 0.4F + 0.6F * var22;
         }

         page(var6, var7);
         if (var4 > 0.0F) {
            off(var6, var4);
         }

         if (var5) {
            island(var6, var18);
         }

         IpodFont.flush();
      }
   }

   private static boolean islandShowing() {
      long var0 = IpodVolume.muteChangedAt();
      if (var0 == 0L) {
         return false;
      }

      if (var0 != look.muteSeen) {
         if (look.muteSeen == 0L || var0 - look.muteSeen > 1500000000L) {
            look.islandShownAt = var0;
         }

         look.muteSeen = var0;
      }

      if (!IpodPower.isOn()) {
         look.islandGone = var0;
      } else if (look.islandGone == var0) {
         return false;
      }

      return System.nanoTime() - var0 < 1860000000L;
   }

   private static float islandSpring(float var0) {
      return var0 >= 1.0F ? 1.0F : 1.0F - (float)Math.exp(-7.0F * var0) * Mth.m_14089_(8.0F * var0);
   }

   private static void island(IpodDisplay.Canvas var0, @Nullable RenderType var1) {
      var0.bounds = null;
      var0.dx = 0.0F;
      var0.alpha = 1.0F;
      var0.unclip();
      RenderType var2 = var0.glass;
      RenderType var3 = var0.glyphs;
      var0.glass = var0.island;
      var0.glyphs = var0.islandGlyphs;
      var0.textBack = -0.089999996F;

      try {
         islandShapes(var0, var1);
      } finally {
         var0.glass = var2;
         var0.glyphs = var3;
         var0.textBack = 0.0F;
      }
   }

   private static void islandShapes(IpodDisplay.Canvas var0, @Nullable RenderType var1) {
      long var2 = IpodVolume.muteChangedAt();
      long var4 = System.nanoTime();
      boolean var6 = IpodVolume.muted();
      float var7 = look.panel.value();
      float var8 = var7 - 4.98F;
      float var9 = Mth.m_14036_((var7 - 68.0F) / 20.0F, 0.0F, 1.0F);
      float var10 = var8 + (Math.min(50.0F, var8) - var8) * var9;
      float var11 = islandSpring(Motion.progress(look.islandShownAt, 560000000L));
      float var12 = Motion.accelerate(Motion.progress(var2 + 1500000000L + 60000000L, 300000000L));
      float var13 = 26.0F + (var10 - 26.0F) * var11;
      float var14 = 6.6F + 2.2000003F * var11;
      var13 += (20.800001F - var13) * var12;
      var14 += (5.61F - var14) * var12;
      float var15 = 1.0F - IpodPower.dark();
      float var16 = Motion.progress(look.islandShownAt, 90000000L) * (1.0F - var12) * var15;
      if (!(var16 < 0.004F)) {
         float var17 = 4.1F + var7 / 2.0F;
         float var18 = 9.88F;
         float var19 = var18 - var14 / 2.0F;
         float var20 = var17 - var13 / 2.0F;
         float var21 = var17 + var13 / 2.0F;
         float var22 = var19 + var14;
         float var23 = var14 / 2.0F;
         if (var1 != null && var0.frosted) {
            int var24 = Motion.fade(-14013906, var16);
            var0.rrect(var1, var20, var19, var21, var22, var23, -0.078F, var24, var24, 0.0F, var20 / var0.w, var19 / var0.h, var21 / var0.w, var22 / var0.h);
         } else if (var1 != null) {
            var0.rrect(
               var1,
               var20,
               var19,
               var21,
               var22,
               var23,
               -0.078F,
               Motion.fade(-1, var16),
               Motion.fade(-1, var16),
               0.0F,
               var20 / var0.w,
               var19 / var0.h,
               var21 / var0.w,
               var22 / var0.h
            );
            var0.fill(var20, var19, var21, var22, var23, -0.078999996F, Motion.fade(-869651922, var16));
         } else {
            var0.fill(var20, var19, var21, var22, var23, -0.078999996F, Motion.fade(-1290003426, var16));
         }

         var0.ring(var20, var19, var21, var22, var23, 0.28F, -0.08F, Motion.fade(620756991, var16), Motion.fade(646350472, var16), var23);
         float var39 = Motion.decelerate(Motion.progress(look.islandShownAt + 90000000L, 240000000L))
            * (1.0F - Motion.accelerate(Motion.progress(var2 + 1500000000L, 140000000L)))
            * var15;
         if (!(var39 < 0.004F)) {
            float var25 = Motion.decelerate(Motion.progress(var2 + 100000000L, 240000000L));
            int var26 = Motion.fade(var6 ? mix(1644167167, -50384, var25) : mix(-50384, 1644167167, var25), var39);
            float var27 = var20 + var14 / 2.0F;
            float var28 = (var14 / 2.0F - 1.1F) * (0.75F + 0.25F * var39);
            var0.fill(var27 - var28, var18 - var28, var27 + var28, var18 + var28, var28, -0.081999995F, var26);
            float var29 = (float)(var4 - var2 - (var6 ? 60000000L : 150000000L)) / 1.0E9F;
            float var30 = var29 <= 0.0F
               ? 0.0F
               : (
                  var6
                     ? -0.36F * (float)Math.exp(-5.0F * var29) * Mth.m_14031_(13.823009F * var29)
                     : 0.45F * (float)Math.exp(-3.4F * var29) * Mth.m_14031_((float) (Math.PI * 13) * var29)
               );
            float var31 = var6
               ? Motion.decelerate(Motion.progress(var2 + 180000000L, 260000000L))
               : 1.0F - Motion.decelerate(Motion.progress(var2, 170000000L));
            bell(var0, var27, var18 + 0.1F, var28 * 1.12F, var30, var31, -0.084F, Motion.fade(-1, var39), var26);
            float var32 = var39 * Motion.decelerate(Motion.progress(var2 + 60000000L, 260000000L));
            if (Math.round(255.0F * var32) >= 11) {
               String var33 = Component.m_237115_(var6 ? "ipodmod.ui.silent" : "ipodmod.ui.sound_on").getString();
               float var34 = 3.9F;
               float var35 = var0.width(var33, var34, true);
               float var36 = var21 - var14 / 2.0F + 0.4F - var35 + (1.0F - var32) * 1.4F;
               var0.text(var33, var36, var18 + var0.cap(var34) / 2.0F, var34, Motion.fade(var6 ? -47814 : -1, var32), true);
            }
         }
      }
   }

   private static void bell(IpodDisplay.Canvas var0, float var1, float var2, float var3, float var4, float var5, float var6, int var7, int var8) {
      float var9 = Mth.m_14089_(var4);
      float var10 = Mth.m_14031_(var4);
      float var11 = -0.48F * var3;
      bellDisc(var0, var1, var2, var9, var10, var11, 0.0F, -0.46F * var3, 0.075F * var3, var6, var7);
      bellDisc(var0, var1, var2, var9, var10, var11, 0.0F, -0.1F * var3, 0.3F * var3, var6, var7);
      bellQuad(
         var0,
         var1,
         var2,
         var9,
         var10,
         var11,
         -0.3F * var3,
         -0.1F * var3,
         -0.41F * var3,
         0.26F * var3,
         0.41F * var3,
         0.26F * var3,
         0.3F * var3,
         -0.1F * var3,
         var6,
         var7
      );
      bellQuad(
         var0,
         var1,
         var2,
         var9,
         var10,
         var11,
         -0.5F * var3,
         0.2F * var3,
         -0.5F * var3,
         0.32F * var3,
         0.5F * var3,
         0.32F * var3,
         0.5F * var3,
         0.2F * var3,
         var6,
         var7
      );
      bellDisc(var0, var1, var2, var9, var10, var11, -var4 * 0.25F * var3, 0.43F * var3, 0.1F * var3, var6, var7);
      if (!(var5 < 0.01F)) {
         float var12 = var1 - 0.52F * var3;
         float var13 = var2 - 0.54F * var3;
         float var14 = var1 + 0.52F * var3;
         float var15 = var2 + 0.5F * var3;
         float var16 = var12 + (var14 - var12) * var5;
         float var17 = var13 + (var15 - var13) * var5;
         line(var0, var12, var13, var16, var17, 0.3F * var3, var6 - 0.001F, var8);
         line(var0, var12, var13, var16, var17, 0.115F * var3, var6 - 0.002F, var7);
      }
   }

   private static void bellDisc(
      IpodDisplay.Canvas var0, float var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9, int var10
   ) {
      float var11 = var1 + var6 * var3 - (var7 - var5) * var4;
      float var12 = var2 + var5 + var6 * var4 + (var7 - var5) * var3;
      var0.fill(var11 - var8, var12 - var8, var11 + var8, var12 + var8, var8, var9, var10);
   }

   private static void bellQuad(
      IpodDisplay.Canvas var0,
      float var1,
      float var2,
      float var3,
      float var4,
      float var5,
      float var6,
      float var7,
      float var8,
      float var9,
      float var10,
      float var11,
      float var12,
      float var13,
      float var14,
      int var15
   ) {
      float[] var16 = new float[]{var6, var8, var10, var12};
      float[] var17 = new float[]{var7, var9, var11, var13};

      for (int var18 = 0; var18 < 4; var18++) {
         BX[var18] = var1 + var16[var18] * var3 - (var17[var18] - var5) * var4;
         BY[var18] = var2 + var5 + var16[var18] * var4 + (var17[var18] - var5) * var3;
      }

      var0.poly(BX[0], BY[0], BX[1], BY[1], BX[2], BY[2], BX[3], BY[3], var14, var15);
   }

   private static void line(IpodDisplay.Canvas var0, float var1, float var2, float var3, float var4, float var5, float var6, int var7) {
      float var8 = var3 - var1;
      float var9 = var4 - var2;
      float var10 = (float)Math.sqrt(var8 * var8 + var9 * var9);
      float var11 = var5 / 2.0F;
      if (var10 > 1.0E-4F) {
         float var12 = -var9 / var10 * var11;
         float var13 = var8 / var10 * var11;
         var0.poly(var1 + var12, var2 + var13, var1 - var12, var2 - var13, var3 - var12, var4 - var13, var3 + var12, var4 + var13, 5, var6, var7);
      }

      var0.fill(var1 - var11, var2 - var11, var1 + var11, var2 + var11, var11, var6, var7);
      var0.fill(var3 - var11, var4 - var11, var3 + var11, var4 + var11, var11, var6, var7);
   }

   private static void off(IpodDisplay.Canvas var0, float var1) {
      var0.bounds = null;
      var0.dx = 0.0F;
      var0.alpha = 1.0F;
      var0.unclip();
      var0.plain(
         var0.shade, 0.0F, 0.0F, var0.w, var0.h, -0.05F, Motion.fade(-15461353, var1), Motion.fade(-16185077, var1), var0.h * 0.22F, 0.5F, 0.5F, 0.5F, 0.5F
      );
      float var2 = var1 * var1;
      streak(var0, 0.3F, 0.58F, 0.0F, 0.045F * var2);
      streak(var0, 0.58F, 0.93F, 0.045F * var2, 0.0F);
      var0.corners(var0.shade, 6.0F, -0.060000002F, -13684939);
   }

   private static void streak(IpodDisplay.Canvas var0, float var1, float var2, float var3, float var4) {
      float var5 = var1 * var0.h;
      float var6 = var2 * var0.h;
      float var7 = sheen(var1, 0.4F, 0.15F) * var0.w;
      float var8 = sheen(var2, 0.4F, 0.15F) * var0.w;
      float var9 = sheen(var1, 0.035F, 0.06F) * var0.w;
      float var10 = sheen(var2, 0.035F, 0.06F) * var0.w;
      int var11 = Motion.fade(-1, var3);
      int var12 = Motion.fade(-1, var4);

      for (int var13 = -1; var13 <= 1; var13 += 2) {
         boolean var14 = var13 < 0;
         corner(0, var14 ? var7 - var9 : var7, var5, var14 ? 16777215 : var11);
         corner(1, var14 ? var8 - var10 : var8, var6, var14 ? 16777215 : var12);
         corner(2, var14 ? var8 : var8 + var10, var6, var14 ? var12 : 16777215);
         corner(3, var14 ? var7 : var7 + var9, var5, var14 ? var11 : 16777215);
         var0.shaded(var0.shade, SX, SY, SC, -0.055F);
      }
   }

   private static void corner(int var0, float var1, float var2, int var3) {
      SX[var0] = var1;
      SY[var0] = var2;
      SC[var0] = var3;
   }

   private static float sheen(float var0, float var1, float var2) {
      return var1 + (var2 - var1) * (var0 - 0.3F) / 0.7F;
   }

   private static float panelWidth(IpodUi.Page var0, float var1) {
      return var0.narrow ? 68.0F : var1 - 8.2F;
   }

   private static void page(IpodDisplay.Canvas var0, IpodUi.Page var1) {
      IpodDisplay.Box var2 = new IpodDisplay.Box(4.1F, 4.1F, 4.1F + panelWidth(var1, var0.w), var0.h - 4.1F);
      switch (var1.kind) {
         case LIST:
            list(var0, var1, var2);
            break;
         case COVER_FLOW:
            coverFlow(var0, var1, var2);
            break;
         case NOW_PLAYING:
            nowPlaying(var0, var2);
            break;
         case CLOCK:
            clock(var0, var1, var2);
            break;
         case ABOUT:
            about(var0, var1, var2);
            break;
         case PHOTO:
            photo(var0, var1, var2);
            break;
         case VIDEO_PREP:
            videoPrep(var0, var1, var2);
            break;
         case MEDIA:
            media(var0, var1, var2);
            break;
         case WEB:
            web(var0, var1, var2);
            break;
         case HELP:
            help(var0, var1, var2);
      }
   }

   private static void media(IpodDisplay.Canvas var0, IpodUi.Page var1, IpodDisplay.Box var2) {
      List var3 = var1.files;
      if (var3.isEmpty()) {
         title(var0, var1.title.get(), var2);
         message(var0, Component.m_237115_(var1.emptyKey == null ? "ipodmod.gui.empty" : var1.emptyKey).getString(), var2);
      } else {
         int var4 = Mth.m_14045_(var1.selected, 0, var3.size() - 1);
         MusicLibrary.Track var5 = (MusicLibrary.Track)var3.get(var4);
         String var6 = var5.artist().isEmpty() ? var5.title() : var5.artist() + " - " + var5.title();
         if (var1.job != null) {
            videoPrep(var0, var1.job, var6, var2);
         } else if (var1.switchAt == 0L && IpodUi.playingSelected(var1)) {
            nowPlaying(var0, var2);
         } else {
            title(var0, var4 + 1 + " / " + var3.size(), var2);
            float var7 = Motion.decelerate(Motion.progress(var1.selectedAt, 220000000L));
            IpodDisplay.Box var8 = new IpodDisplay.Box(
               var2.x0 + var1.moved * (1.0F - var7) * 6.0F, var2.y0, var2.x1 + var1.moved * (1.0F - var7) * 6.0F, var2.y1
            );
            message(var0, var6, var8, Motion.fade(-1, var1.selectedAt == 0L ? 1.0F : var7));
         }
      }
   }

   private static void photo(IpodDisplay.Canvas var0, IpodUi.Page var1, IpodDisplay.Box var2) {
      List var3 = var1.files;
      if (var3.isEmpty()) {
         title(var0, var1.title.get(), var2);
         message(var0, Component.m_237115_("ipodmod.ui.no_photos").getString(), var2);
      } else {
         int var4 = Mth.m_14045_(var1.selected, 0, var3.size() - 1);
         MusicLibrary.Track var5 = (MusicLibrary.Track)var3.get(var4);
         title(var0, var4 + 1 + " / " + var3.size(), var2);
         boolean var6 = PhotoView.HAND.load(var5.audio());
         if (!var6 && PhotoView.broken(var5.audio())) {
            message(var0, PhotoView.brokenText(var5.audio()), var2);
         } else if (PhotoView.HAND.ready()) {
            float var7 = Motion.decelerate(Motion.progress(var1.selectedAt, 220000000L));
            float var8 = var2.x0 + 2.5F;
            float var9 = var2.x1 - 2.5F;
            float var10 = 17.2F;
            float var11 = var2.y1 - 2.5F;
            float var12 = Math.min((var9 - var8) / PhotoView.HAND.width, (var11 - var10) / PhotoView.HAND.height);
            float var13 = PhotoView.HAND.width * var12;
            float var14 = PhotoView.HAND.height * var12;
            float var15 = (var8 + var9) / 2.0F + var1.moved * (1.0F - var7) * 6.0F;
            float var16 = (var10 + var11) / 2.0F;
            int var17 = Motion.fade(-1, var1.selectedAt == 0L ? 1.0F : var7);
            var0.rrect(
               var0.picture("photo", PhotoView.HAND.texture),
               var15 - var13 / 2.0F,
               var16 - var14 / 2.0F,
               var15 + var13 / 2.0F,
               var16 + var14 / 2.0F,
               1.6F,
               0.4F,
               var17,
               var17,
               0.0F,
               0.0F,
               0.0F,
               1.0F,
               1.0F
            );
         }
      }
   }

   private static void videoPrep(IpodDisplay.Canvas var0, IpodUi.Page var1, IpodDisplay.Box var2) {
      videoPrep(var0, var1.job, var1.title.get(), var2);
   }

   private static void videoPrep(IpodDisplay.Canvas var0, @Nullable VideoCache.Job var1, String var2, IpodDisplay.Box var3) {
      title(var0, var2, var3);
      if (var1 != null && var1.state == VideoCache.State.FAILED) {
         message(var0, Component.m_237110_("ipodmod.ui.video_failed", var1.error == null ? "?" : var1.error).getString(), var3);
      } else {
         float var4 = var1 == null ? 0.0F : Mth.m_14036_(var1.progress, 0.0F, 1.0F);
         String var5 = Component.m_237110_("ipodmod.ui.video_preparing", Math.round(var4 * 100.0F)).getString();
         float var6 = (15.66F + var3.y1) / 2.0F;
         var0.text(var5, (var3.x0 + var3.x1) / 2.0F - var0.width(var5, 4.4F, false) / 2.0F, var6 - 2.0F, 4.4F, -3289647, false);
         float var7 = var3.x0 + 10.0F;
         float var8 = var3.x1 - 10.0F;
         var0.fill(var7, var6 + 3.0F, var8, var6 + 4.4F, 0.7F, 0.4F, 788529151);
         if (var4 > 0.0F) {
            var0.fill(var7, var6 + 3.0F, var7 + Math.max(1.4F, (var8 - var7) * var4), var6 + 4.4F, 0.7F, 0.4F, -1);
         }
      }
   }

   private static void videoFrame(IpodDisplay.Canvas var0, IpodDisplay.Box var1, float var2) {
      float var3 = var1.x0 + 3.0F;
      float var4 = var1.x1 - 3.0F;
      float var5 = 17.2F;
      float var6 = var2 - 3.5F;
      float var7 = Math.min((var4 - var3) / VideoFrames.width, (var6 - var5) / VideoFrames.height);
      float var8 = VideoFrames.width * var7;
      float var9 = VideoFrames.height * var7;
      float var10 = (var3 + var4) / 2.0F;
      float var11 = (var5 + var6) / 2.0F;
      var0.rrect(
         var0.cover("video_play", VideoFrames.TEXTURE),
         var10 - var8 / 2.0F,
         var11 - var9 / 2.0F,
         var10 + var8 / 2.0F,
         var11 + var9 / 2.0F,
         1.2F,
         0.4F,
         -1,
         -1,
         0.0F,
         0.0F,
         0.0F,
         1.0F,
         1.0F
      );
   }

   private static void background(IpodDisplay.Canvas var0, @Nullable RenderType var1) {
      if (var0.sdf) {
         if (var1 != null) {
            var0.plain(var1, 0.0F, 0.0F, var0.w, var0.h, 0.6F, -1, -1, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F);
         } else {
            var0.plain(var0.base, 0.0F, 0.0F, var0.w, var0.h, 0.6F, -11903890, -14932432, var0.h, 0.5F, 0.5F, 0.5F, 0.5F);
         }

         var0.corners(6.0F, 0.59F, -13684939);
      } else {
         if (var1 != null) {
            var0.rrect(var1, 0.0F, 0.0F, var0.w, var0.h, 6.0F, 0.6F, -1, -1, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F);
         } else {
            var0.rrect(var0.solid, 0.0F, 0.0F, var0.w, var0.h, 6.0F, 0.6F, -11903890, -14932432, var0.h, 0.5F, 0.5F, 0.5F, 0.5F);
         }

         var0.corners(6.0F, 0.6F, -13684939);
      }
   }

   private static float whiteness(IpodUi.Page var0, @Nullable IpodUi.Page var1) {
      float var2 = var0.kind == IpodUi.Kind.COVER_FLOW ? 1.0F : 0.0F;
      if (var1 == null) {
         return var2;
      }

      float var3 = var1.kind == IpodUi.Kind.COVER_FLOW ? 1.0F : 0.0F;
      return var3 + (var2 - var3) * IpodUi.slideProgress();
   }

   private static void glass(IpodDisplay.Canvas var0, @Nullable RenderType var1, IpodDisplay.Box var2, float var3) {
      if (var1 != null && var0.frosted) {
         int var4 = -14013906;
         var0.rrect(
            var1, var2.x0, var2.y0, var2.x1, var2.y1, 5.6F, 0.55F, var4, var4, 0.0F, var2.x0 / var0.w, var2.y0 / var0.h, var2.x1 / var0.w, var2.y1 / var0.h
         );
      } else if (var1 != null) {
         var0.rrect(var1, var2.x0, var2.y0, var2.x1, var2.y1, 5.6F, 0.55F, -1, -1, 0.0F, var2.x0 / var0.w, var2.y0 / var0.h, var2.x1 / var0.w, var2.y1 / var0.h);
         var0.fill(var2.x0, var2.y0, var2.x1, var2.y1, 5.6F, 0.5F, -869651922);
      } else {
         var0.fill(var2.x0, var2.y0, var2.x1, var2.y1, 5.6F, 0.5F, -13750477);
      }

      if (var3 > 0.0F) {
         var0.fill(var2.x0, var2.y0, var2.x1, var2.y1, 5.6F, 0.48F, Motion.fade(-134217729, var3));
      }

      var0.ring(var2.x0, var2.y0, var2.x1, var2.y1, 5.6F, 0.28F, 0.45F, mix(620756991, 436207616, var3), mix(646350472, 436207616, var3), 5.6F);
      var0.fill(var2.x0 + 2.49F, 15.66F, var2.x1 - 2.49F, 15.94F, 0.0F, 0.45F, mix(865178003, 436207616, var3));
   }

   private static float playLeft(IpodDisplay.Box var0) {
      return var0.x1 - 16.85F;
   }

   private static float statusLeft(IpodDisplay.Box var0) {
      return playLeft(var0) - (IpodVolume.muted() ? 4.6F : 0.0F);
   }

   private static void statusIcons(IpodDisplay.Canvas var0, IpodDisplay.Box var1, float var2) {
      float var3 = 11.1F;
      float var4 = var1.x1 - 5.9F;
      float var5 = var4 - 5.65F;
      float var6 = var4 - 0.6F;
      float var7 = var3 - 1.43F;
      float var8 = var3 + 1.43F;
      int var9 = mix(-4013627, -12961220, var2);
      var0.ring(var5, var7, var6, var8, 0.75F, 0.32F, 0.35F, var9, var9, 0.0F);
      var0.fill(var6 + 0.15F, var3 - 0.6F, var4, var3 + 0.6F, 0.2F, 0.35F, var9);
      var0.fill(var5 + 0.55F, var7 + 0.55F, var6 - 0.55F, var8 - 0.55F, 0.3F, 0.35F, mix(-8527966, -13318311, var2));
      int var10 = mix(-2039070, -14869217, var2);
      IpodUi.Kind kind = IpodUi.current().kind;
      if (kind == IpodUi.Kind.WEB ? WebPlayer.hasSong() : kind != IpodUi.Kind.NOW_PLAYING && !IpodUi.inSoundCategory() && WebPlayer.leads()) {
         playState(var0, playLeft(var1), var3, WebPlayer.isPlaying(), var10);
      } else if (IpodPlayer.current() != null && kind != IpodUi.Kind.WEB) {
         playState(var0, playLeft(var1), var3, IpodPlayer.isPlaying(), var10);
      }

      long var11 = IpodVolume.muteChangedAt();
      float var13 = IpodVolume.muted()
         ? 0.4F + 0.6F * Motion.decelerate(Motion.progress(var11, 260000000L))
         : (var11 == 0L ? 0.0F : 1.0F - Motion.accelerate(Motion.progress(var11, 180000000L)));
      if (var13 > 0.01F) {
         bell(var0, playLeft(var1) - 2.5F, var3 + 0.1F, 2.9F * var13, 0.0F, 1.0F, 0.35F, var10, mix(-13882320, -263173, var2));
      }
   }

   private static void playState(IpodDisplay.Canvas var0, float var1, float var2, boolean var3, int var4) {
      if (var3 != look.iconPlaying || !look.iconSeen) {
         look.iconChanged = look.iconSeen ? System.nanoTime() : 0L;
         look.iconPlaying = var3;
         look.iconSeen = true;
      }

      float var5 = 0.55F + 0.45F * Motion.decelerate(Motion.progress(look.iconChanged, 120000000L));
      float var6 = var1 + 0.78F;
      float var7 = 0.78F * var5;
      float var8 = 1.12F * var5;
      float var9 = 0.5F * var5;
      if (var3) {
         var0.poly(var6 - var7, var2 - var8, var6 - var7, var2 + var8, var6 + var7 * 1.2F, var2, var6 + var7 * 1.2F, var2, 0.35F, var4);
      } else {
         var0.fill(var6 - var7, var2 - var8, var6 - var7 + var9, var2 + var8, 0.0F, 0.35F, var4);
         var0.fill(var6 + var7 - var9, var2 - var8, var6 + var7, var2 + var8, 0.0F, 0.35F, var4);
      }
   }

   private static void title(IpodDisplay.Canvas var0, String var1, IpodDisplay.Box var2) {
      title(var0, var1, var2, -1);
   }

   private static void title(IpodDisplay.Canvas var0, String var1, IpodDisplay.Box var2, int var3) {
      float var4 = var2.x0 + 6.65F;
      var0.clip(var2.x0, var2.y0, statusLeft(var0.bounds) - 1.0F, 15.66F);
      var0.text(var0.fit(var1, statusLeft(var2) - 2.0F - var4, 3.9F, true), var4, 12.25F, 3.9F, var3, true);
      var0.unclip();
   }

   private static void list(IpodDisplay.Canvas var0, IpodUi.Page var1, IpodDisplay.Box var2) {
      title(var0, var1.title.get(), var2);
      List var3 = var1.rows.get();
      if (var3.isEmpty()) {
         if (var1.emptyKey != null) {
            message(var0, Component.m_237115_(var1.emptyKey).getString(), var2);
         }
      } else {
         float var4 = var2.y1 - 2.0F;
         int var5 = Math.max(1, (int)((var4 - 18.26F) / 10.375F));
         boolean var6 = var3.size() > var5;
         var1.selected = Mth.m_14045_(var1.selected, 0, var3.size() - 1);
         var1.ensureVisible(var5, var3.size());
         if (!var1.shown) {
            var1.highlight.snap(var1.selected);
            var1.scroll.snap(var1.scrollTop);
            var1.shown = true;
         }

         var1.highlight.set(var1.selected);
         var1.scroll.set(var1.scrollTop);
         float var7 = var1.highlight.value();
         float var8 = var1.scroll.value();
         var0.clip(var2.x0, 15.94F, var2.x1, var4);
         float var9 = Motion.press(var1.pressedAt);
         float var10 = 18.26F + (var7 - var8) * 10.375F;
         float var11 = 1.0F - 0.035F * var9;
         float var12 = (var2.x0 + var2.x1) / 2.0F;
         float var13 = var10 + 5.155F;
         float var14 = (var2.w() / 2.0F - 2.49F) * var11;
         float var15 = 5.155F * var11;
         var0.fill(var12 - var14, var13 - var15, var12 + var14, var13 + var15, var15, 0.4F, mix(872415231, 1644167167, var9));
         var0.ring(var12 - var14, var13 - var15, var12 + var14, var13 + var15, var15, 0.28F, 0.35F, mix(788529151, 1560281087, var9), 16777215, var15);
         IpodUi.Row var16 = (IpodUi.Row)var3.get(var1.selected);
         if (arrow(var16)) {
            float var17 = Motion.decelerate(Motion.progress(var1.selectedAt, 150000000L));
            float var18 = 18.26F + (var1.selected - var8) * 10.375F + 5.155F;
            chevron(var0, var2.x1 - 7.27F - (1.0F - var17) * 1.2F + 0.7F * var9, var18, Motion.fade(-1, var17));
         }

         if (var6) {
            float var28 = var4 - 18.26F;
            float var30 = Math.max(5.0F, var28 * var5 / var3.size());
            float var19 = 18.26F + (var28 - var30) * var8 / Math.max(1, var3.size() - var5);
            var0.fill(var2.x1 - 1.75F, var19, var2.x1 - 0.95F, var19 + var30, 0.4F, 0.4F, 1308622847);
         }

         float var29 = var0.cap(4.0F);
         float var31 = var2.x0 + 6.7F;
         float var32 = var2.x1 - 2.49F - 4.2F;
         int var20 = Math.max(0, (int)Math.floor(var8));

         for (int var21 = var20; var21 < var3.size() && var21 <= var8 + var5; var21++) {
            IpodUi.Row var22 = (IpodUi.Row)var3.get(var21);
            boolean var23 = var21 == var1.selected;
            int var24 = var23 ? -1 : -3289647;
            float var25 = 18.26F + (var21 - var8) * 10.375F + 5.155F + var29 / 2.0F;
            float var26 = arrow(var22) ? var2.x1 - 7.27F - 1.43F - 1.5F : var32;
            if (var22.value() != null) {
               float room = var32 - var31;
               String value = var0.fit(var22.value(), Math.max(room * 0.4F, room - 3.0F - var0.width(var22.label(), 4.0F, var23)), 4.0F, false);
               float var27 = var0.width(value, 4.0F, false);
               var0.text(value, var32 - var27, var25, 4.0F, var24, false);
               var26 = var32 - var27 - 3.0F;
            }

            var0.text(var0.fit(var22.label(), var26 - var31, 4.0F, var23), var31, var25, 4.0F, var24, var23);
         }

         var0.unclip();
      }
   }

   private static boolean arrow(IpodUi.Row var0) {
      return var0.action() != null && var0.value() == null;
   }

   private static void chevron(IpodDisplay.Canvas var0, float var1, float var2, int var3) {
      chevron(var0, var1, var2, 1, 0.3F, var3);
   }

   private static void chevron(IpodDisplay.Canvas var0, float var1, float var2, int var3, float var4, int var5) {
      float var6 = 1.21F;
      float var7 = var1 - var3 * 1.43F;
      float var8 = var3 * 0.42F;
      var0.poly(var7, var2 - var6, var7 + var8, var2 - var6, var1, var2, var1 - var8, var2, 4, var4, var5);
      var0.poly(var1 - var8, var2, var1, var2, var7 + var8, var2 + var6, var7, var2 + var6, 1, var4, var5);
   }

   private static void message(IpodDisplay.Canvas var0, String var1, IpodDisplay.Box var2) {
      message(var0, var1, var2, -3289647);
   }

   private static void message(IpodDisplay.Canvas var0, String var1, IpodDisplay.Box var2, int var3) {
      float var4 = 4.4F;
      float var5 = var4 * 1.3F;
      List<String> var6 = var0.wrap(var1, var2.w() - 12.0F, var4, false);
      float var7 = (15.66F + var2.y1) / 2.0F - var6.size() * var5 / 2.0F + var0.cap(var4);

      for (String var9 : var6) {
         var0.text(var9, (var2.x0 + var2.x1) / 2.0F - var0.width(var9, var4, false) / 2.0F, var7, var4, var3, false);
         var7 += var5;
      }
   }

   private static void flowLayers(IpodDisplay.Canvas var0, IpodUi.Page var1) {
      List var2 = IpodPlayer.tracks();
      if (!var2.isEmpty()) {
         CoverArt.beginFrame();
         float var3 = var1.highlight.value();
         int var4 = Math.max(0, (int)Math.floor(var3) - 3 - 1);
         int var5 = Math.min(var2.size() - 1, (int)Math.ceil(var3) + 3 + 1);
         ArrayList<IpodDisplay.Flow> var6 = new ArrayList<>();

         for (int var7 = var4; var7 <= var5; var7++) {
            float var8 = var7 - var3;
            float var9 = Mth.m_14036_(4.0F - Math.abs(var8), 0.0F, 1.0F);
            if (var9 > 0.0F) {
               var6.add(new IpodDisplay.Flow(var7, var8, var9, null));
            }
         }

         var6.sort((var0x, var1x) -> Float.compare(Math.abs(var0x.offset()), Math.abs(var1x.offset())));
         CoverArt.Art[] var10 = new CoverArt.Art[var6.size()];

         for (int var11 = 0; var11 < var6.size(); var11++) {
            var10[var11] = CoverArt.get((MusicLibrary.Track)var2.get(((IpodDisplay.Flow)var6.get(var11)).index()));
         }

         for (int var12 = var6.size() - 1; var12 >= 0; var12--) {
            IpodDisplay.Flow var15 = (IpodDisplay.Flow)var6.get(var12);
            FLOW.add(new IpodDisplay.Flow(var15.index(), var15.offset(), var15.alpha(), var10[var12]));
         }

         var0.buffers.m_6299_(var0.picture("cf_glow", CoverArt.glow()));

         for (int var13 = 0; var13 < FLOW.size(); var13++) {
            var0.buffers.m_6299_(flowType(var0, "cf_reflection" + var13, FLOW.get(var13)));
         }

         for (int var14 = 0; var14 < FLOW.size(); var14++) {
            var0.buffers.m_6299_(flowType(var0, "cf_cover" + var14, FLOW.get(var14)));
         }
      }
   }

   private static RenderType flowType(IpodDisplay.Canvas var0, String var1, IpodDisplay.Flow var2) {
      return var2.art() != null ? var0.cover(var1, CoverArt.ATLAS) : var0.picture(var1, white());
   }

   private static void coverFlow(IpodDisplay.Canvas var0, IpodUi.Page var1, IpodDisplay.Box var2) {
      title(var0, var1.title.get(), var2, -14869217);
      List var3 = IpodPlayer.tracks();
      if (var3.isEmpty()) {
         message(var0, Component.m_237115_("ipodmod.gui.empty").getString(), var2, -9539981);
      } else {
         int var4 = Mth.m_14045_(var1.selected, 0, var3.size() - 1);
         if (var1 != look.flowSeen) {
            look.flowSeen = var1;
            look.flowShown = var4;
            look.flowLeaving = -1;
            look.flowChanged = 0L;
         } else if (var4 != look.flowShown) {
            long var5 = System.nanoTime();

            for (int var7 = 0; var7 < 2; var7++) {
               float var8 = capIn(look.flowChanged, var7, var5);
               look.leaveAlpha[var7] = var8;
               look.leaveX[var7] = look.flowDir * CAP_TRAVEL[var7] * (1.0F - var8);
               look.leaveScale[var7] = 0.955F + 0.045000017F * var8;
            }

            look.flowLeaving = look.flowShown;
            look.flowShown = var4;
            look.flowDir = var1.moved < 0 ? -1 : 1;
            look.flowChanged = var5;
         }

         float var15 = (var2.x0 + var2.x1) / 2.0F;
         float var6 = 45.66F;
         var0.clip(var2.x0, 15.94F, var2.x1, var2.y1);
         float var16 = var1.highlight.value();
         int var17 = Mth.m_14045_((int)Math.floor(var16), 0, var3.size() - 1);
         int var9 = Math.min(var17 + 1, var3.size() - 1);
         CoverArt.Art var10 = art(var17);
         CoverArt.Art var11 = art(var9);
         if (var10 != null) {
            int var12 = var11 != null ? mix(var10.colour(), var11.colour(), Mth.m_14036_(var16 - var17, 0.0F, 1.0F)) : var10.colour();
            var0.quad(
               var0.picture("cf_glow", CoverArt.glow()),
               var15 - 64.0F,
               var6 + 4.0F - 42.0F,
               var15 + 64.0F,
               var6 + 4.0F + 42.0F,
               0.0F,
               0.0F,
               1.0F,
               1.0F,
               0.44F,
               Motion.fade(var12, 0.3F)
            );
         }

         float var18 = 1.0F - 0.04F * Motion.press(var1.pressedAt);

         for (int var13 = 0; var13 < FLOW.size(); var13++) {
            IpodDisplay.Flow var14 = FLOW.get(var13);
            edges(var15, var6, var14.offset(), var14.index() == var4 ? var18 : 1.0F);
            reflection(var0, flowType(var0, "cf_reflection" + var13, var14), var14, 0.42999998F - var13 * 0.01F);
         }

         for (int var19 = 0; var19 < FLOW.size(); var19++) {
            IpodDisplay.Flow var21 = FLOW.get(var19);
            edges(var15, var6, var21.offset(), var21.index() == var4 ? var18 : 1.0F);
            cover(var0, flowType(var0, "cf_cover" + var19, var21), var21, 0.42F - var19 * 0.01F);
         }

         float var20 = 75.743996F;
         if (look.flowLeaving >= 0 && look.flowLeaving < var3.size()) {
            captionLeaving(var0, (MusicLibrary.Track)var3.get(look.flowLeaving), var15, var20);
         }

         captionComing(var0, (MusicLibrary.Track)var3.get(var4), var15, var20);
         float var22 = Motion.press(var1.selectedAt);
         flowButton(var0, var15 - 44.772F, -1, var1.moved < 0 ? var22 : 0.0F);
         flowButton(var0, var15 + 44.772F, 1, var1.moved > 0 ? var22 : 0.0F);
         var0.unclip();
      }
   }

   @Nullable
   private static CoverArt.Art art(int var0) {
      for (IpodDisplay.Flow var2 : FLOW) {
         if (var2.index() == var0) {
            return var2.art();
         }
      }

      return null;
   }

   private static float capIn(long var0, int var2, long var3) {
      if (var0 == 0L) {
         return 1.0F;
      }

      long var5 = var3 - var0 - CAP_DELAY[var2];
      return var5 <= 0L ? 0.0F : Motion.decelerate(Math.min(1.0F, (float)var5 / 3.6E8F));
   }

   private static void captionComing(IpodDisplay.Canvas var0, MusicLibrary.Track var1, float var2, float var3) {
      long var4 = System.nanoTime();

      for (int var6 = 0; var6 < 2; var6++) {
         float var7 = capIn(look.flowChanged, var6, var4);
         captionLine(var0, var1, var6, var2 + look.flowDir * CAP_TRAVEL[var6] * (1.0F - var7), var3, var7, 0.955F + 0.045000017F * var7);
      }
   }

   private static void captionLeaving(IpodDisplay.Canvas var0, MusicLibrary.Track var1, float var2, float var3) {
      float var4 = Motion.progress(look.flowChanged, 170000000L);
      if (!(var4 >= 1.0F)) {
         float var5 = Motion.accelerate(var4);
         float var6 = (1.0F - var4) * (1.0F - var4);

         for (int var7 = 0; var7 < 2; var7++) {
            float var8 = look.leaveX[var7] - look.flowDir * 4.0F * var5;
            float var9 = look.leaveScale[var7] + (0.955F - look.leaveScale[var7]) * var5;
            captionLine(var0, var1, var7, var2 + var8, var3, look.leaveAlpha[var7] * var6, var9);
         }
      }
   }

   private static void captionLine(IpodDisplay.Canvas var0, MusicLibrary.Track var1, int var2, float var3, float var4, float var5, float var6) {
      if (!(var5 < 0.04F)) {
         boolean var7 = var2 == 0;
         String var8 = var7 ? var1.title() : var1.artist();
         if (!var8.isEmpty()) {
            float var9 = var7 ? 4.6F : 3.6F;
            float var10 = var9 * var6;
            String var11 = var0.fit(var8, var4, var9, var7);
            float var12 = var0.width(var11, var10, var7);
            float var13 = (var7 ? 88.119995F : 92.71999F) - (var0.cap(var9) - var0.cap(var10)) / 2.0F;
            var0.text(var11, var3 - var12 / 2.0F, var13, var10, Motion.fade(var7 ? -14869217 : -9539981, var5), var7);
         }
      }
   }

   private static void flowButton(IpodDisplay.Canvas var0, float var1, int var2, float var3) {
      float var4 = 3.9F * (1.0F - 0.08F * var3);
      float var5 = 89.31999F;
      var0.fill(var1 - var4, var5 - var4, var1 + var4, var5 + var4, var4, 0.36F, mix(-1, -1644821, var3));
      var0.ring(var1 - var4, var5 - var4, var1 + var4, var5 + var4, var4, 0.28F, 0.35F, 603979776, 603979776, 0.0F);
      chevron(var0, var1 + var2 * 1.43F * 0.45F, var5, var2, 0.34F, -14869217);
   }

   private static void edges(float var0, float var1, float var2, float var3) {
      float var4 = Math.abs(var2);
      float var5 = CF_TURN * Math.min(var4, 1.0F);
      float var6 = Mth.m_14089_(var5);
      float var7 = Mth.m_14031_(var5);
      float var8 = 21.0F;
      float var9 = var4 <= 1.0F ? var8 + 19.949999F * var4 : var8 + 19.949999F + 10.542F * (var4 - 1.0F);
      eSide = var2 < 0.0F ? -1 : 1;

      for (int var10 = 0; var10 <= 6; var10++) {
         float var11 = 42.0F * var10 / 6.0F;
         float var12 = 217.14F / (217.14F + var11 * var7);
         EX[var10] = var0 + eSide * (var9 - var11 * var6 * var12) * var3;
         ETOP[var10] = var1 - var8 * var12 * var3;
         EBOT[var10] = var1 + var8 * var12 * var3;
         EU[var10] = eSide > 0 ? 1.0F - var11 / 42.0F : var11 / 42.0F;
         EK[var10] = var12;
      }
   }

   private static void cover(IpodDisplay.Canvas var0, RenderType var1, IpodDisplay.Flow var2, float var3) {
      int var4 = Motion.fade(var2.art() != null ? -1 : -2565924, var2.alpha());
      int var5 = var0.sdf ? 1 : 6;
      int var6 = 6 / var5;

      for (int var7 = 0; var7 < 6; var7 += var6) {
         int var8 = eSide > 0 ? var7 + var6 : var7;
         int var9 = eSide > 0 ? var7 : var7 + var6;
         corner(var2, 0, EX[var8], ETOP[var8], EU[var8], 0.0F, EK[var8], var4);
         corner(var2, 1, EX[var8], EBOT[var8], EU[var8], 1.0F, EK[var8], var4);
         corner(var2, 2, EX[var9], EBOT[var9], EU[var9], 1.0F, EK[var9], var4);
         corner(var2, 3, EX[var9], ETOP[var9], EU[var9], 0.0F, EK[var9], var4);
         piece(var0, var1, var3);
      }
   }

   private static void reflection(IpodDisplay.Canvas var0, RenderType var1, IpodDisplay.Flow var2, float var3) {
      int var4 = Motion.fade(var2.art() != null ? 1392508927 : 1389943004, var2.alpha());
      int var5 = 16777215;
      int var6 = var0.sdf ? 1 : 6;
      int var7 = 6 / var6;

      for (int var8 = 0; var8 < 6; var8 += var7) {
         int var9 = eSide > 0 ? var8 + var7 : var8;
         int var10 = eSide > 0 ? var8 : var8 + var7;
         float var11 = EBOT[var9] - ETOP[var9];
         float var12 = EBOT[var10] - ETOP[var10];
         float var13 = EBOT[var9] + 0.6F * var11 / 42.0F;
         float var14 = EBOT[var10] + 0.6F * var12 / 42.0F;
         corner(var2, 0, EX[var9], var13, EU[var9], 1.0F, EK[var9], var4);
         corner(var2, 1, EX[var9], var13 + 0.38F * var11, EU[var9], 0.62F, EK[var9], var5);
         corner(var2, 2, EX[var10], var14 + 0.38F * var12, EU[var10], 0.62F, EK[var10], var5);
         corner(var2, 3, EX[var10], var14, EU[var10], 1.0F, EK[var10], var4);
         piece(var0, var1, var3);
      }
   }

   private static void piece(IpodDisplay.Canvas var0, RenderType var1, float var2) {
      if (var0.sdf) {
         var0.perspective(var1, QX, QY, QU, QV, QK, QC, var2);
      } else {
         var0.mapped(var1, QX, QY, QU, QV, QC, var2);
      }
   }

   private static void corner(IpodDisplay.Flow var0, int var1, float var2, float var3, float var4, float var5, float var6, int var7) {
      CoverArt.Art var8 = var0.art();
      QX[var1] = var2;
      QY[var1] = var3;
      QU[var1] = var8 == null ? 0.5F : var8.u0() + (var8.u1() - var8.u0()) * var4;
      QV[var1] = var8 == null ? 0.5F : var8.v0() + (var8.v1() - var8.v0()) * var5;
      QK[var1] = var6;
      QC[var1] = var7;
   }

   private static void nowPlaying(IpodDisplay.Canvas var0, IpodDisplay.Box var1) {
      MusicLibrary.Track var2 = IpodPlayer.current();
      ResourceLocation var3 = IpodPlayer.cover();
      Lyrics var4 = IpodPlayer.lyrics();
      long var5 = IpodPlayer.positionMs();
      long var7 = System.nanoTime();
      if (var7 - look.nowPlayingDrawn > 500000000L) {
         look.listenedNs = 0L;
      } else if (IpodPlayer.isPlaying() && !Minecraft.m_91087_().m_91104_()) {
         look.listenedNs = look.listenedNs + (var7 - look.nowPlayingDrawn);
      }

      look.nowPlayingDrawn = var7;
      if (var2 != null && (look.trackSeen == null || !var2.audio().equals(look.trackSeen.audio()))) {
         look.trackSeen = var2;
         look.trackChanged = IpodUi.sliding() ? 0L : var7;
         look.listenedNs = 0L;
      }

      long var9 = var5 - 200L;
      boolean var11 = var2 != null && look.listenedNs >= 15000000000L && IpodSettings.viewing().lyrics && !var4.isEmpty() && var4.indexAt(var9) >= 0;
      if (!var11) {
         lyricWords = -1.0F;
      }

      showingLyrics = var11;
      if (var2 != null && IpodPlayer.source() == Media.PODCASTS && !var11) {
         title(var0, Component.m_237115_("ipodmod.ui.podcasts").getString(), var1); // (the episode's name stands below it)
      } else if (var2 != null && IpodPlayer.source() != Media.MUSIC) {
         title(var0, var2.artist().isEmpty() ? var2.title() : var2.artist() + " - " + var2.title(), var1);
      } else {
         title(var0, Component.m_237115_(var11 ? "ipodmod.screen.lyrics" : "ipodmod.screen.now_playing").getString(), var1);
      }

      if (var2 == null) {
         message(var0, Component.m_237115_("ipodmod.gui.empty").getString(), var1);
      } else {
         float var12 = var1.y1 - 14.0F;
         float var13 = var1.x0 + 5.0F;
         float var14 = var1.x1 - 5.0F;
         var0.clip(var1.x0, 15.94F, var1.x1, var1.y1);
         if (IpodPlayer.source() == Media.VIDEOS && VideoFrames.showCurrent()) {
            videoFrame(var0, var1, var12);
         } else if (var11) {
            lyrics(var0, var4, var9, var1, var12);
         } else if (IpodPlayer.source() == Media.PODCASTS) {
            episode(var0, var2, var1);
         } else {
            details(var0, var2, var3, var1);
         }

         bottomBar(var0, var5, var13, var14, var12, false);
         var0.unclip();
      }
   }

   /** How far the song is, or how loud it is for a moment after that was changed. */
   private static void bottomBar(IpodDisplay.Canvas c, long position, float x0, float x1, float y, boolean web) {
      if (!look.volumeReady) {
         look.volumeFill.snap(IpodVolume.fraction());
         look.volumeReady = true;
      }

      long changed = IpodVolume.changedAt();
      look.volumeShown.set(changed != 0L && System.nanoTime() - changed < 1800000000L ? 1.0F : 0.0F);
      look.volumeFill.set(IpodVolume.fraction());
      float shown = Mth.m_14036_(look.volumeShown.value(), 0.0F, 1.0F);
      if (shown < 0.999F && (!web || WebPlayer.lengthMs() > 0L)) {
         String wait = web ? null : IpodPlayer.notReady();
         if (wait == null) {
            progress(c, position, x0, x1, y, 1.0F - shown, web);
         } else {
            waiting(c, wait, x0, x1, y, 1.0F - shown);
         }
      }

      if (shown > 0.001F) {
         volume(c, x0, x1, y, shown);
      }
   }

   /** In the place of the times: how far the song is that has to be made playable first, or why it can't be. */
   private static void waiting(IpodDisplay.Canvas c, String text, float x0, float x1, float y, float alpha) {
      float part = IpodPlayer.preparing();
      if (part >= 0.0F) {
         c.fill(x0, y, x1, y + 1.4F, 0.7F, 0.4F, Motion.fade(956301311, alpha));
         if (part > 0.0F) {
            c.fill(x0, y, x0 + Math.max(1.4F, (x1 - x0) * part), y + 1.4F, 0.7F, 0.35F, Motion.fade(-1, alpha));
         }
      }

      if (alpha >= 0.05F) {
         List<String> lines = limit(c.wrap(text, x1 - x0, 3.4F, false), part >= 0.0F ? 1 : 2, c, x1 - x0, 3.4F, false);
         float at = part >= 0.0F ? y + 3.2F + c.cap(3.4F) : y + 1.0F + c.cap(3.4F);

         for (String line : lines) {
            c.text(line, (x0 + x1 - c.width(line, 3.4F, false)) / 2.0F, at, 3.4F, Motion.fade(-3289647, alpha), false);
            at += 4.6F;
         }
      }
   }

   /** Spotify or Apple Music: what plays in their window, or what to do as long as nothing does. */
   private static void web(IpodDisplay.Canvas c, IpodUi.Page page, IpodDisplay.Box box) {
      WebPlayer.Service service = page.service;
      boolean mine = WebPlayer.mine(service);
      if (!mine || !WebPlayer.hasSong()) {
         title(c, service.title, box);
         String what = mine && WebPlayer.running() ? (WebPlayer.windowOpen() ? (WebPlayer.windowAway() ? "away" : "choose") : "opening") : (mine && WebPlayer.failed() ? "failed" : "closed");
         message(c, Component.m_237110_("ipodmod.web." + what, service.title).getString(), box);
         return;
      }

      String song = WebPlayer.title() + "\n" + WebPlayer.artist();
      long now = System.nanoTime();
      if (now - look.webDrawn > 500000000L) {
         look.webListened = 0L;
      } else if (WebPlayer.isPlaying()) {
         look.webListened += now - look.webDrawn;
      }

      look.webDrawn = now;
      if (!song.equals(look.webSeen)) {
         look.webSeen = song;
         look.webChanged = IpodUi.sliding() ? 0L : now;
         look.webListened = 0L;
      }

      // like the iPod's own songs: first what plays, then its words
      Lyrics words = WebPlayer.lyrics();
      long sungAt = WebPlayer.positionMs() - WEB_LATE_MS;
      boolean sung = look.webListened >= LYRICS_AFTER_MS * 1000000L && IpodSettings.viewing().lyrics && !words.isEmpty() && words.indexAt(sungAt) >= 0;
      showingLyrics = sung;
      if (!sung) {
         lyricWords = -1.0F;
      }

      title(c, sung ? Component.m_237115_("ipodmod.screen.lyrics").getString() : service.title, box);
      if (sung) {
         float y = box.y1 - 14.0F;
         c.clip(box.x0, 15.94F, box.x1, box.y1);
         lyrics(c, words, sungAt, box, y);
         bottomBar(c, WebPlayer.positionMs(), box.x0 + 5.0F, box.x1 - 5.0F, y, true);
         c.unclip();
         return;
      }

      float x0 = box.x0 + 5.0F;
      float x1 = box.x1 - 5.0F;
      float top = 20.16F;
      float side = 50.0F;
      c.clip(box.x0, 15.94F, box.x1, box.y1);
      float in = Motion.decelerate(Motion.progress(look.webChanged, 260000000L));
      float small = (1.0F - in) * side * 0.03F;
      ResourceLocation cover = WebPlayer.cover();
      if (cover != null) {
         c.rrect(
            c.picture("web_cover", cover), x0 + small, top + small, x0 + side - small, top + side - small, 1.6F, 0.4F, Motion.fade(-1, in), Motion.fade(-1, in), 0.0F, 0.0F, 0.0F, 1.0F, 1.0F
         );
      } else {
         c.fill(x0 + small, top + small, x0 + side - small, top + side - small, 1.6F, 0.4F, Motion.fade(654311423, in));
         c.text("♫", x0 + side / 2.0F - c.width("♫", 18.0F, false) / 2.0F, top + side / 2.0F + c.cap(18.0F) / 2.0F, 18.0F, Motion.fade(-1929379841, in), false);
      }

      float left = x0 + side + 6.0F;
      float w = x1 - left;
      float x = left + (1.0F - in) * 8.0F;
      float y = top + 1.5F + c.cap(5.4F);
      List<String> lines = limit(c.wrap(WebPlayer.title(), w, 5.4F, true), 3, c, w, 5.4F, true);

      for (int i = 0; i < lines.size(); i++) {
         c.text(lines.get(i), x, y + i * 6.48F, 5.4F, Motion.fade(-1, in), true);
      }

      y += (lines.size() - 1) * 6.48F;
      if (!WebPlayer.artist().isEmpty()) {
         c.text(c.fit(WebPlayer.artist(), w, 4.4F, false), x, y + 6.38F, 4.4F, Motion.fade(-3289647, in), false);
      }

      List<String> pick = limit(c.wrap(Component.m_237110_("ipodmod.web.pick", IpodHelp.windowKeys()).getString(), w, 3.6F, false), 2, c, w, 3.6F, false);

      for (int i = 0; i < pick.size(); i++) {
         c.text(pick.get(i), left, top + side - 0.6F - (pick.size() - 1 - i) * 4.6F, 3.6F, 0xB3CDCDD1, false);
      }

      bottomBar(c, WebPlayer.positionMs(), x0, x1, box.y1 - 14.0F, true);
      c.unclip();
   }

   private static void repeatBadge(IpodDisplay.Canvas var0, float var1, float var2, float var3) {
      boolean var4 = IpodPlayer.repeat() == IpodPlayer.Repeat.ONE;
      long var5 = IpodPlayer.loopChangedAt();
      float var7 = 3.4F;
      float var8 = 2.1F;
      float var9 = Motion.decelerate(Motion.progress(var5, 240000000L));
      float var10 = Motion.decelerate(Motion.progress(var5, var4 ? 720000000L : 380000000L));
      float var11 = (var4 ? (float) (Math.PI * 2) : (float) -Math.PI) * (var10 - 1.0F);
      float var12 = var4 ? 1.0F - Motion.progress(var5, 560000000L) : 0.0F;
      var12 *= var12;
      int var13 = var4 ? mix(872415231, 1207959551, var9) : mix(1207959551, 872415231, var9);
      int var14 = mix(788529151, -637534209, var12);
      var0.fill(var1 - var7, var2 - var7, var1 + var7, var2 + var7, var7, 0.33F, Motion.fade(mix(var13, -1627389953, var12), var3));
      var0.ring(var1 - var7, var2 - var7, var1 + var7, var2 + var7, var7, 0.28F, 0.32F, Motion.fade(var14, var3), 16777215, var7);
      int var15 = var4 ? mix(-3289647, -1, var9) : mix(-1, -3289647, var9);
      loopSign(var0, var1, var2, var8, var11, 0.31F, Motion.fade(var15, var3));
      float var16 = var4
         ? (var5 == 0L ? 1.0F : Motion.decelerate(Motion.progress(var5 + 260000000L, 300000000L)))
         : (var5 == 0L ? 0.0F : 1.0F - Motion.progress(var5, 140000000L));
      if (var16 > 0.001F) {
         one(var0, var1, var2, 2.2F, Motion.fade(-1, var3 * var16));
      }
   }

   private static void one(IpodDisplay.Canvas var0, float var1, float var2, float var3, int var4) {
      if (var4 >>> 24 >= 11) {
         var0.text("1", var1 - var0.width("1", var3, true) / 2.0F, var2 + var0.cap(var3) / 2.0F, var3, var4, true);
      }
   }

   private static void loopSign(IpodDisplay.Canvas var0, float var1, float var2, float var3, float var4, float var5, int var6) {
      float var7 = Math.max(0.5F, var3 * 0.3F);
      float var8 = (float) Math.PI;
      float[][] var9 = new float[][]{{var8 * 1.1F + var4, var8 * 1.8F + var4}, {var8 * 0.1F + var4, var8 * 0.8F + var4}};

      for (float[] var13 : var9) {
         arcSpan(var0, var1, var2, var3, var7, var13[0], var13[1], var5, var6);
         float var14 = var13[1];
         float var15 = Mth.m_14089_(var14);
         float var16 = Mth.m_14031_(var14);
         float var17 = var1 + var3 * var15;
         float var18 = var2 + var3 * var16;
         float var19 = -var16;
         float var20 = var15;
         float var21 = var7 * 1.55F;
         float var22 = var7 * 2.1F;
         var0.poly(
            var17 + var19 * var22,
            var18 + var20 * var22,
            var17 + var15 * var21,
            var18 + var16 * var21,
            var17 - var15 * var21,
            var18 - var16 * var21,
            var17 - var15 * var21,
            var18 - var16 * var21,
            var5,
            var6
         );
      }
   }

   private static void arcSpan(IpodDisplay.Canvas var0, float var1, float var2, float var3, float var4, float var5, float var6, float var7, int var8) {
      arcSpan(var0, var1, var2, var3, var4, var5, var6, var7, var8, 6);
   }

   private static void arcSpan(IpodDisplay.Canvas var0, float var1, float var2, float var3, float var4, float var5, float var6, float var7, int var8, int var9) {
      float var10 = var3 + var4 / 2.0F;
      float var11 = var3 - var4 / 2.0F;

      for (int var12 = 0; var12 < var9; var12++) {
         float var13 = var5 + (var6 - var5) * var12 / var9;
         float var14 = var5 + (var6 - var5) * (var12 + 1) / var9;
         float var15 = Mth.m_14089_(var13);
         float var16 = Mth.m_14031_(var13);
         float var17 = Mth.m_14089_(var14);
         float var18 = Mth.m_14031_(var14);
         int var19 = (var12 < var9 - 1 ? 2 : 0) | (var12 > 0 ? 8 : 0);
         var0.poly(
            var1 + var10 * var15,
            var2 + var10 * var16,
            var1 + var10 * var17,
            var2 + var10 * var18,
            var1 + var11 * var17,
            var2 + var11 * var18,
            var1 + var11 * var15,
            var2 + var11 * var16,
            var19,
            var7,
            var8
         );
      }
   }

   static float volumeShown() {
      return look.volumeShown.value();
   }

   private static void volume(IpodDisplay.Canvas var0, float var1, float var2, float var3, float var4) {
      float var5 = var3 + 0.7F + (1.0F - var4) * 2.5F;
      float var6 = var1 - 2.0F;
      float var7 = var2 + 2.0F;
      float var8 = 4.6F;
      var0.fill(var6, var5 - var8, var7, var5 + var8, var8, 0.28F, Motion.fade(872415231, var4));
      var0.ring(var6, var5 - var8, var7, var5 + var8, var8, 0.28F, 0.27F, Motion.fade(788529151, var4), 16777215, var8);
      int var9 = Motion.fade(-2039070, var4);
      speaker(var0, var6 + 3.4F, var5, 0, 0.26F, var9);
      speaker(var0, var7 - 9.6F, var5, 2, 0.26F, var9);
      float var10 = var6 + 9.5F;
      float var11 = var7 - 12.6F;
      float var12 = 1.6F;
      float var13 = var10 + (var11 - var10) * Mth.m_14036_(look.volumeFill.value(), 0.0F, 1.0F);
      var0.fill(var10, var5 - var12 / 2.0F, var11, var5 + var12 / 2.0F, var12 / 2.0F, 0.26F, Motion.fade(956301311, var4));
      if (var13 > var10 + 0.2F) {
         var0.fill(var10, var5 - var12 / 2.0F, var13, var5 + var12 / 2.0F, var12 / 2.0F, 0.25F, Motion.fade(-1, var4));
      }

      float var14 = 1.9F;
      var0.fill(var13 - var14, var5 - var14, var13 + var14, var5 + var14, var14, 0.24F, Motion.fade(-1, var4));
   }

   private static void speaker(IpodDisplay.Canvas var0, float var1, float var2, int var3, float var4, int var5) {
      var0.fill(var1, var2 - 0.95F, var1 + 1.5F, var2 + 0.95F, 0.25F, var4, var5);
      var0.poly(var1 + 1.3F, var2 - 0.95F, var1 + 3.1F, var2 - 2.3F, var1 + 3.1F, var2 + 2.3F, var1 + 1.3F, var2 + 0.95F, 8, var4, var5);

      for (int var6 = 1; var6 <= var3; var6++) {
         arc(var0, var1 + 2.6F, var2, 1.3F + 1.35F * var6, 0.6F, 0.85F, var4, var5);
      }
   }

   private static void arc(IpodDisplay.Canvas var0, float var1, float var2, float var3, float var4, float var5, float var6, int var7) {
      int var8 = 5;
      float var9 = var3 + var4 / 2.0F;
      float var10 = var3 - var4 / 2.0F;

      for (int var11 = 0; var11 < var8; var11++) {
         float var12 = -var5 + 2.0F * var5 * var11 / var8;
         float var13 = -var5 + 2.0F * var5 * (var11 + 1) / var8;
         float var14 = Mth.m_14089_(var12);
         float var15 = Mth.m_14031_(var12);
         float var16 = Mth.m_14089_(var13);
         float var17 = Mth.m_14031_(var13);
         int var18 = (var11 < var8 - 1 ? 2 : 0) | (var11 > 0 ? 8 : 0);
         var0.poly(
            var1 + var9 * var14,
            var2 + var9 * var15,
            var1 + var9 * var16,
            var2 + var9 * var17,
            var1 + var10 * var16,
            var2 + var10 * var17,
            var1 + var10 * var14,
            var2 + var10 * var15,
            var18,
            var6,
            var7
         );
      }
   }

   /** A podcast has no cover: its name takes the whole screen, in the middle between the heading and the progress bar. */
   private static void episode(IpodDisplay.Canvas c, MusicLibrary.Track track, IpodDisplay.Box box) {
      float in = Motion.decelerate(Motion.progress(look.trackChanged, 260000000L));
      float w = box.w() - 10.0F;
      float x = box.x0 + 5.0F + (1.0F - in) * 8.0F;
      float size = 8.4F;
      float step = 9.8F;
      List<String> lines = limit(c.wrap(track.title(), w, size, true), 3, c, w, size, true);
      boolean show = !track.artist().isEmpty();
      float high = c.cap(4.2F) + 5.0F + c.cap(size) + (lines.size() - 1) * step + (show ? 5.2F + c.cap(5.4F) : 0.0F);
      float top = 15.94F;
      float y = top + (box.y1 - 14.0F - top - high) / 2.0F + c.cap(4.2F);
      String place = Component.m_237110_("ipodmod.screen.track_of", IpodPlayer.index() + 1, Math.max(IpodPlayer.tracks().size(), 1)).getString();
      c.text(place, x, y, 4.2F, Motion.fade(-3289647, in), false);
      y += 5.0F + c.cap(size);

      for (int i = 0; i < lines.size(); i++) {
         c.text(lines.get(i), x, y + i * step, size, Motion.fade(-1, in), true);
      }

      if (show) {
         y += (lines.size() - 1) * step + 5.2F + c.cap(5.4F);
         c.text(c.fit(track.artist(), w, 5.4F, false), x, y, 5.4F, Motion.fade(-3289647, in), false);
      }
   }

   private static void details(IpodDisplay.Canvas var0, MusicLibrary.Track var1, @Nullable ResourceLocation var2, IpodDisplay.Box var3) {
      float var4 = Motion.decelerate(Motion.progress(look.trackChanged, 260000000L));
      boolean var5 = IpodPlayer.source() != Media.PODCASTS;
      float var6 = var5 ? 50.0F : -6.0F;
      float var7 = var3.x0 + 5.0F;
      float var8 = 20.16F;
      float var9 = (1.0F - var4) * var6 * 0.03F;
      float var10 = var7 + var9;
      float var11 = var8 + var9;
      float var12 = var7 + var6 - var9;
      float var13 = var8 + var6 - var9;
      if (var5) {
         if (var2 != null) {
            var0.rrect(
               var0.picture("cover", var2), var10, var11, var12, var13, 1.6F, 0.4F, Motion.fade(-1, var4), Motion.fade(-1, var4), 0.0F, 0.0F, 0.0F, 1.0F, 1.0F
            );
         } else {
            var0.fill(var10, var11, var12, var13, 1.6F, 0.4F, Motion.fade(654311423, var4));
            String var14 = "♫";
            var0.text(
               var14,
               var7 + var6 / 2.0F - var0.width(var14, 18.0F, false) / 2.0F,
               var8 + var6 / 2.0F + var0.cap(18.0F) / 2.0F,
               18.0F,
               Motion.fade(-1929379841, var4),
               false
            );
         }
      }

      float var22 = (1.0F - var4) * 8.0F;
      float var15 = var7 + var6 + 6.0F + var22;
      float var16 = var3.x1 - 5.0F - (var7 + var6 + 6.0F);
      int var17 = IpodPlayer.tracks().size();
      String var18 = Component.m_237110_("ipodmod.screen.track_of", IpodPlayer.index() + 1, Math.max(var17, 1)).getString();
      float var19 = var8 + 1.5F + var0.cap(3.6F);
      var0.text(var18, var15, var19, 3.6F, Motion.fade(-3289647, var4), false);
      var19 += 3.4F;

      for (String var21 : limit(var0.wrap(var1.title(), var16, 5.4F, true), var5 ? 2 : 3, var0, var16, 5.4F, true)) {
         var19 += 6.4800005F;
         var0.text(var21, var15, var19, 5.4F, Motion.fade(-1, var4), true);
      }

      if (!var1.artist().isEmpty()) {
         var19 += 6.38F;
         var0.text(var0.fit(var1.artist(), var16, 4.4F, false), var15, var19, 4.4F, Motion.fade(-3289647, var4), false);
      }
   }

   private static void progress(IpodDisplay.Canvas var0, long var1, float var3, float var4, float var5, float var6, boolean web) {
      long var7 = web ? WebPlayer.lengthMs() : IpodPlayer.durationMs();
      float var9 = var7 > 0L ? Math.min(1.0F, (float)var1 / (float)var7) : 0.0F;
      float var10 = 1.4F;
      float var11 = var3 + (var4 - var3) * var9;
      int var12 = Motion.fade(-1, var6);
      var0.fill(var3, var5, var4, var5 + var10, var10 / 2.0F, 0.4F, Motion.fade(956301311, var6));
      if (var11 > var3 + 0.2F) {
         var0.fill(var3, var5, var11, var5 + var10, var10 / 2.0F, 0.35F, var12);
      }

      if (web ? WebPlayer.isScrubbing() : IpodPlayer.isScrubbing()) {
         float var13 = var5 + var10 / 2.0F;
         float var14 = 1.5F;
         var0.fill(var11 - var14, var13 - var14, var11 + var14, var13 + var14, var14, 0.3F, var12);
         String var15 = (web ? WebPlayer.scrubSpeed() : IpodPlayer.scrubSpeed()) + "×";
         float var16 = 3.4F;
         float var17 = 1.6F;
         float var18 = var0.width(var15, var16, true);
         float var19 = (var3 + var4) / 2.0F - (5.2F + var17 + var18) / 2.0F;
         float var20 = var19 + 2.6F;
         float var21 = (web ? WebPlayer.scrubDir() : IpodPlayer.scrubDir()) > 0 ? 1.0F : -1.0F;
         float var22 = var20 - var21 * 2.6F;
         boolean onVideo = !web && IpodPlayer.source() == Media.VIDEOS;
         float var23 = var5 - (onVideo ? 8.6F : 4.0F);
         float var24 = 1.5F;
         if (onVideo) { // readable on any picture
            var0.fill(var19 - 3.0F, var23 - 3.2F, var19 + 5.2F + var17 + var18 + 3.0F, var23 + 3.2F, 3.2F, 0.35F, Motion.fade(-736816104, var6));
         }

         for (int var25 = 0; var25 < 2; var25++) {
            float var26 = var22 + var21 * var25 * 2.6F;
            var0.poly(var26, var23 - var24, var26, var23 + var24, var26 + var21 * 2.6F, var23, var26 + var21 * 2.6F, var23, 0.3F, var12);
         }

         if (var6 >= 0.05F) {
            var0.text(var15, var19 + 5.2F + var17, var23 + var0.cap(var16) / 2.0F, var16, var12, true);
         }
      }

      float var27 = 3.4F;
      float var28 = var5 + var10 + 1.8F + var0.cap(var27);
      int var29 = Motion.fade(-3289647, var6);
      if (!web) {
         repeatBadge(var0, (var3 + var4) / 2.0F, var28 - var0.cap(var27) / 2.0F + 3.0F, var6);
      }

      if (!(var6 < 0.05F)) {
         var0.text(time(var1), var3, var28, var27, var29, false);
         String var30 = "-" + time(Math.max(0L, var7 - var1));
         var0.text(var30, var4 - var0.width(var30, var27, false), var28, var27, var29, false);
      }
   }

   static long listenedMs() {
      return look.listenedNs / 1000000L;
   }

   private static void lyrics(IpodDisplay.Canvas var0, Lyrics var1, long var2, IpodDisplay.Box var4, float var5) {
      int var6 = var1.indexAt(var2);
      float var7 = var4.x0 + 5.5F;
      float var8 = var4.w() - 11.0F;
      float var9 = 18.939999F;
      float var10 = var5 - 4.5F - var9;
      IpodDisplay.LyricPage var11 = lyricPage;
      if (var11 == null || var11.lyrics() != var1 || var11.index() != var6 || var11.maxW() != var8 || var11.maxH() != var10) {
         var11 = lyricPage = layoutLyric(var0, var1, var6, var8, var10);
      }

      int var12 = var11.words().length;
      int var13 = 0;
      float var14 = var11.size();
      long var15 = var6 >= 0 && var6 < var1.lines().size() ? var1.lines().get(var6).timeMs() : var2;
      int var17 = Motion.fade(-1929379841, Motion.decelerate(Math.min(1.0F, (float)Math.max(0L, var2 - var15) / 150.0F)));
      var0.clip(var4.x0, 15.94F, var4.x1, var5 - 2.5F);

      for (int var18 = 0; var18 < var12; var18++) {
         String var19 = var11.words()[var18];
         float var20 = var7 + var11.wx()[var18];
         float var21 = var9 + var11.wy()[var18];
         long var22 = var2 - var11.at()[var18];
         if (var22 <= 0L) {
            var0.text(var19, var20, var21, var14, var17, true);
         } else {
            var13++;
            float var24 = Motion.decelerate(Math.min(1.0F, (float)var22 / 180.0F));
            float var25 = var2 < var11.end()[var18]
               ? var24
               : Math.min(var24, 1.0F - Motion.decelerate(Math.min(1.0F, (float)(var2 - var11.end()[var18]) / 220.0F)));
            int var26 = mix(var17, -1, var24);
            if (var25 <= 0.001F) {
               var0.text(var19, var20, var21, var14, var26, true);
            } else {
               // a long word grows less, so that it doesn't run into the words beside it
               float grow = Math.min(0.14999998F, 0.26F * var14 / Math.max(0.1F, var11.ww()[var18]));
               float var27 = var14 * (1.0F + grow * var25);
               float var28 = var0.width(var19, var27, true);
               var0.text(var19, var20 + var11.ww()[var18] / 2.0F - var28 / 2.0F, var21, var27, var26, true);
            }
         }
      }

      var0.unclip();
      lyricWords = var12 == 0 ? 1.0F : (float)var13 / var12;
   }

   private static IpodDisplay.LyricPage layoutLyric(IpodDisplay.Canvas var0, Lyrics var1, int var2, float var3, float var4) {
      List var5 = var1.lines();
      String var6 = var2 >= 0 && var2 < var5.size() ? ((Lyrics.Line)var5.get(var2)).text().trim() : "";
      String[] var7 = var6.isEmpty() ? new String[0] : var6.split("\\s+");
      int var8 = var7.length;
      float[] var9 = new float[var8];
      float[] var10 = new float[var8];
      float[] var11 = new float[var8];
      float var12 = 4.4F;

      for (float var13 = 11.0F; var13 > 4.4F; var13 -= 0.2F) {
         if (placeWords(var0, var7, var13, var3, var4, var9, var10, var11)) {
            var12 = var13;
            break;
         }
      }

      placeWords(var0, var7, var12, var3, Float.MAX_VALUE, var9, var10, var11);
      long var19 = var2 >= 0 && var2 < var5.size() ? ((Lyrics.Line)var5.get(var2)).timeMs() : 0L;
      long var15 = var2 + 1 < var5.size() ? ((Lyrics.Line)var5.get(var2 + 1)).timeMs() : var19 + 4000L;
      long[] var17 = new long[var8];
      long[] var18 = new long[var8];
      wordTimes(var7, english(var6), var19, var15, pace(var1), var17, var18);
      return new IpodDisplay.LyricPage(var1, var2, var3, var4, var12, var7, var9, var10, var11, var17, var18);
   }

   private static long pace(Lyrics var0) {
      if (var0 == paceOf) {
         return pace;
      }

      List var1 = var0.lines();
      ArrayList var2 = new ArrayList();

      for (int var3 = 0; var3 + 1 < var1.size(); var3++) {
         String var4 = ((Lyrics.Line)var1.get(var3)).text().trim();
         long var5 = ((Lyrics.Line)var1.get(var3 + 1)).timeMs() - ((Lyrics.Line)var1.get(var3)).timeMs();
         if (!var4.isEmpty() && var5 > 0L && var5 <= 10000L) {
            boolean var7 = english(var4);
            int var8 = 0;

            for (String var12 : var4.split("\\s+")) {
               var8 += syllables(var12, var7);
            }

            var2.add(var5 / Math.max(1, var8));
         }
      }

      Collections.sort(var2);
      pace = var2.isEmpty() ? 300L : Math.max(120L, Math.min(900L, (Long)var2.get(var2.size() / 2)));
      paceOf = var0;
      return pace;
   }

   static boolean english(String var0) {
      for (String var4 : var0.toLowerCase(Locale.ROOT).split("[^a-z']+")) {
         if (ENGLISH.contains(var4)) {
            return true;
         }
      }

      return false;
   }

   static int syllables(String var0, boolean var1) {
      Matcher var2 = VOWELS.matcher(var0);
      int var3 = 0;

      while (var2.find()) {
         var3++;
      }

      if (var1 && var3 > 1) {
         String var4 = var0.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
         int var5 = var4.length();
         if (var4.endsWith("e") && !var4.endsWith("le") && !var4.endsWith("ee") && !var4.endsWith("ye")) {
            var3--;
         } else if (var5 > 3 && var4.endsWith("ed") && "td".indexOf(var4.charAt(var5 - 3)) < 0) {
            var3--;
         }
      }

      return Math.max(1, var3);
   }

   private static boolean placeWords(IpodDisplay.Canvas var0, String[] var1, float var2, float var3, float var4, float[] var5, float[] var6, float[] var7) {
      float var8 = var0.width(" ", var2, true);
      float var9 = var2 * 1.16F;
      float var10 = 0.07499999F;

      for (int var11 = 0; var11 < var1.length; var11++) {
         var7[var11] = var0.width(var1[var11], var2, true);
      }

      float var17 = 0.0F;
      float var12 = var0.cap(var2);
      boolean var13 = true;

      for (int var14 = 0; var14 < var1.length; var14++) {
         float var15 = var7[var14];
         if (var15 * (1.0F + var10) > var3) {
            var13 = false;
         }

         if (var17 > 0.0F && var17 + var15 * (1.0F + var10) > var3) {
            var17 = 0.0F;
            var12 += var9;
         }

         var5[var14] = var17;
         var6[var14] = var12;
         float var16 = var14 + 1 < var1.length ? Math.max(var15, var7[var14 + 1]) : var15;
         var17 += var15 + Math.max(var8, var10 * var16 + var8 * 0.35F);
      }

      return var13 && var12 + var2 * 0.25F <= var4;
   }

   static void wordTimes(String[] var0, boolean var1, long var2, long var4, long var6, long[] var8, long[] var9) {
      int var10 = var0.length;
      if (var10 != 0) {
         int[] var11 = new int[var10];
         int var12 = 0;

         for (int var13 = 0; var13 < var10; var13++) {
            var11[var13] = syllables(var0[var13], var1);
            var12 += var11[var13];
         }

         long var19 = Math.max(0L, var4 - var2);
         long var15 = Math.max(0L, Math.min(var19 - Math.min(250L, var19 / 10L), Math.round((float)(var12 * var6) * 2.5F)));
         int var17 = 0;

         for (int var18 = 0; var18 < var10; var18++) {
            var8[var18] = var2 + var15 * var17 / var12;
            var17 += var11[var18];
         }

         for (int var20 = 0; var20 + 1 < var10; var20++) {
            var9[var20] = var8[var20 + 1];
         }

         var9[var10 - 1] = Math.max(var8[var10 - 1], Math.min(var4, var2 + var15 + 1000L));
      }
   }

   private static void clock(IpodDisplay.Canvas var0, IpodUi.Page var1, IpodDisplay.Box var2) {
      title(var0, var1.title.get(), var2);
      Minecraft var3 = Minecraft.m_91087_();
      String var4 = "--:--";
      String var5 = "";
      if (var3.f_91073_ != null) {
         long var6 = var3.f_91073_.m_46468_();
         long var8 = Math.floorMod(var6, 24000L);
         int var10 = (int)((var8 / 1000L + 6L) % 24L);
         int var11 = (int)(var8 % 1000L * 60L / 1000L);
         var4 = String.format("%02d:%02d", var10, var11);
         var5 = Component.m_237110_("ipodmod.ui.day", var6 / 24000L + 1L).getString();
      }

      float var12 = 22.0F;
      float var7 = var0.cap(var12);
      float var13 = (var2.x0 + var2.x1) / 2.0F;
      float var9 = (15.66F + var2.y1) / 2.0F + var7 / 2.0F - 3.0F;
      var0.text(var4, var13 - var0.width(var4, var12, true) / 2.0F, var9, var12, -1, true);
      var0.text(var5, var13 - var0.width(var5, 4.6F, false) / 2.0F, var9 + 10.0F, 4.6F, -3289647, false);
   }

   private static void about(IpodDisplay.Canvas var0, IpodUi.Page var1, IpodDisplay.Box var2) {
      title(var0, var1.title.get(), var2);
      String var3 = ModList.get().getModContainerById("ipodmod").map(var0x -> var0x.getModInfo().getVersion().toString()).orElse("?");
      float var4 = (var2.x0 + var2.x1) / 2.0F;
      var0.text("TuneWheel", var4 - var0.width("TuneWheel", 7.0F, true) / 2.0F, 19.66F + var0.cap(7.0F), 7.0F, -1, true);
      String[][] var5 = new String[][]{
         {Component.m_237115_("ipodmod.ui.made_by").getString(), "ItsIlker"},
         {Component.m_237115_("ipodmod.ui.songs").getString(), String.valueOf(IpodPlayer.tracks().size())},
         {Component.m_237115_("ipodmod.ui.version").getString(), var3},
         {Component.m_237115_("ipodmod.ui.model").getString(), "naf3D"},
         {Component.m_237115_("ipodmod.ui.screen_art").getString(), "@manans_recyclebin"}
      };
      float var6 = 31.66F;
      float var7 = var0.cap(4.0F);
      float var8 = var2.x0 + 6.7F;
      float var9 = var2.x1 - 6.7F;

      for (int var10 = 0; var10 < var5.length; var10++) {
         if (var10 > 0) {
            var0.fill(var2.x0 + 2.49F, var6, var2.x1 - 2.49F, var6 + 0.28F, 0.0F, 0.45F, 865178003);
         }

         float var11 = var6 + 5.1875F + var7 / 2.0F;
         float var12 = var0.width(var5[var10][1], 4.0F, false);
         var0.text(var0.fit(var5[var10][0], var9 - var8 - var12 - 4.0F, 4.0F, false), var8, var11, 4.0F, -3289647, false);
         var0.text(var5[var10][1], var9 - var12, var11, 4.0F, -1, false);
         var6 += 10.375F;
      }
   }

   private static final int WHEEL_FACE = 0xFFD9D9D3;
   private static final int WHEEL_KNOB = 0xFFF6F6F3;
   private static final int WHEEL_SIGN = 0xFF7F7F7A;
   private static final int HELP_LIT = 0xFFFFD64A;
   private static final int HELP_LIT_SIGN = 0xFF3A2A00;
   private static final int KEY_FACE = 0xFFF2F2EF;
   private static final int KEY_EDGE = 0xFF9C9C96;
   private static final float WHEEL_R = 23.0F;
   private static final float KNOB_R = 8.4F;
   private static final float KEY_H = 8.4F;

   /** "How to Use": on the left the wheel with the part in question lit, on the right its keys and what it does. */
   private static void help(IpodDisplay.Canvas c, IpodUi.Page page, IpodDisplay.Box box) {
      title(c, page.title.get(), box);
      int at = Mth.m_14045_(page.selected, 0, IpodHelp.STEPS.size() - 1);
      IpodHelp.Step step = IpodHelp.STEPS.get(at);
      float middle = (box.x0 + box.x1) / 2.0F;

      for (int i = 0; i < IpodHelp.STEPS.size(); i++) {
         float x = middle + (i - (IpodHelp.STEPS.size() - 1) / 2.0F) * 4.2F;
         float r = i == at ? 1.15F : 0.85F;
         c.fill(x - r, box.y1 - 5.2F - r, x + r, box.y1 - 5.2F + r, r, 0.4F, i == at ? -1 : 0x59FFFFFF);
      }

      float in = Motion.decelerate(Motion.progress(page.selectedAt, 220000000L));
      float dx = c.dx;
      float alpha = c.alpha;
      c.dx += page.moved * (1.0F - in) * 6.0F;
      c.alpha *= in;
      float top = 15.94F;
      float bottom = box.y1 - 8.5F;
      if (step.part() == IpodHelp.Part.KEYS) {
         helpKeys(c, step, box, top, bottom);
      } else {
         float cx = box.x0 + 33.5F;
         float cy = (top + bottom) / 2.0F;
         if (step.part() == IpodHelp.Part.FILES) {
            helpFiles(c, cx, cy);
         } else {
            helpWheel(c, step.part(), cx, cy);
         }

         helpWords(c, step, box.x0 + 65.0F, box.x1 - 5.5F, top, bottom);
      }

      c.dx = dx;
      c.alpha = alpha;
   }

   private static void helpWords(IpodDisplay.Canvas c, IpodHelp.Step step, float x0, float x1, float top, float bottom) {
      float w = x1 - x0;
      float big = 7.2F;
      float small = 5.3F;
      float line = 6.9F;
      List<String> head = limit(c.wrap(step.title(), w, big, true), 2, c, w, big, true);
      List<String> text = limit(c.wrap(step.text(), w, small, false), 6, c, w, small, false);
      List<String> keys = IpodHelp.keys(step);
      float high = c.cap(big) + (head.size() - 1) * 8.4F + 5.6F + helpKeyRow(c, keys, x0, x1, 0.0F, false) + 6.0F + c.cap(small) + (text.size() - 1) * line;
      float y = (top + bottom - high) / 2.0F + c.cap(big);

      for (int i = 0; i < head.size(); i++) {
         c.text(head.get(i), x0, y + i * 8.4F, big, -1, true);
      }

      y += (head.size() - 1) * 8.4F + 5.6F;
      y += helpKeyRow(c, keys, x0, x1, y, true) + 6.0F + c.cap(small);

      for (int i = 0; i < text.size(); i++) {
         c.text(text.get(i), x0, y + i * line, small, -3289647, false);
      }
   }

   /** The keys beside each other, in a new row where there is no more room; gives the height of all rows. */
   private static float helpKeyRow(IpodDisplay.Canvas c, List<String> keys, float x0, float x1, float y, boolean draw) {
      float x = x0;
      float first = y;

      for (int i = 0; i < keys.size(); i++) {
         String key = keys.get(i);
         boolean word = key.equals(IpodHelp.OR) || key.equals(IpodHelp.PLUS);
         String label = key.equals(IpodHelp.OR) ? IpodHelp.tr("ipodmod.help.or") : (word ? "+" : key);
         float w = word ? c.width(label, 4.4F, false) : keyWidth(c, label);
         if (x > x0 && x + w > x1) {
            x = x0;
            y += KEY_H + 2.6F;
         }

         if (draw && word) {
            c.text(label, x, y + KEY_H / 2.0F + c.cap(4.4F) / 2.0F, 4.4F, -3289647, false);
         } else if (draw) {
            keyCap(c, label, x, y, w);
         }

         x += w + 2.4F;
      }

      return y - first + KEY_H;
   }

   private static float keyWidth(IpodDisplay.Canvas c, String label) {
      return Math.max(KEY_H, c.width(label, 4.4F, true) + 5.6F);
   }

   private static void keyCap(IpodDisplay.Canvas c, String label, float x, float y, float w) {
      c.fill(x, y, x + w, y + KEY_H + 0.9F, 2.0F, 0.42F, KEY_EDGE);
      c.fill(x, y, x + w, y + KEY_H, 2.0F, 0.4F, KEY_FACE);
      c.text(label, x + w / 2.0F - c.width(label, 4.4F, true) / 2.0F, y + KEY_H / 2.0F + c.cap(4.4F) / 2.0F, 4.4F, INK, true);
   }

   /** The page that only lists keys: one line for each. */
   private static void helpKeys(IpodDisplay.Canvas c, IpodHelp.Step step, IpodDisplay.Box box, float top, float bottom) {
      float x0 = box.x0 + 12.0F;
      float x1 = box.x1 - 8.0F;
      float big = 7.2F;
      float row = 13.8F;
      int rows = IpodHelp.MORE.size();
      float high = c.cap(big) + 7.6F + (rows - 1) * row + KEY_H;
      float y = (top + bottom - high) / 2.0F + c.cap(big);
      c.text(c.fit(step.title(), x1 - x0, big, true), x0, y, big, -1, true);
      y += 7.6F;
      float w = 0.0F;

      for (int i = 0; i < rows; i++) {
         w = Math.max(w, keyWidth(c, IpodHelp.name(IpodHelp.MORE.get(i))));
      }

      for (int i = 0; i < rows; i++) {
         String key = IpodHelp.name(IpodHelp.MORE.get(i));
         keyCap(c, key, x0, y, keyWidth(c, key));
         c.text(
            c.fit(IpodHelp.tr("ipodmod.help.more." + (i + 1)), x1 - x0 - w - 5.0F, 5.4F, false), x0 + w + 5.0F, y + KEY_H / 2.0F + c.cap(5.4F) / 2.0F, 5.4F, -3289647, false
         );
         y += row;
      }
   }

   private static void helpWheel(IpodDisplay.Canvas c, IpodHelp.Part part, float x, float y) {
      float half = (float) Math.PI / 2.0F;
      double time = System.nanoTime() / 1.0E9;
      float pulse = 0.72F + 0.28F * (float) Math.sin(time * 4.2);
      int lit = mix(WHEEL_FACE, HELP_LIT, pulse);
      boolean ring = part == IpodHelp.Part.WHEEL;
      c.fill(x - WHEEL_R, y - WHEEL_R, x + WHEEL_R, y + WHEEL_R, WHEEL_R, 0.44F, ring ? lit : WHEEL_FACE);
      if (part == IpodHelp.Part.MENU) {
         helpLight(c, x, y, -half, lit);
      } else if (part == IpodHelp.Part.PLAY) {
         helpLight(c, x, y, half, lit);
      } else if (part == IpodHelp.Part.SIDES) {
         helpLight(c, x, y, 0.0F, lit);
         helpLight(c, x, y, half * 2.0F, lit);
      }

      boolean center = part == IpodHelp.Part.CENTER;
      c.fill(x - KNOB_R - 0.4F, y - KNOB_R - 0.4F, x + KNOB_R + 0.4F, y + KNOB_R + 0.4F, KNOB_R + 0.4F, 0.41F, 0xFFBDBDB7);
      c.fill(x - KNOB_R, y - KNOB_R, x + KNOB_R, y + KNOB_R, KNOB_R, 0.4F, center ? mix(WHEEL_KNOB, HELP_LIT, pulse) : WHEEL_KNOB);
      float at = (WHEEL_R + KNOB_R) / 2.0F + 0.4F;
      int menu = ring || part == IpodHelp.Part.MENU ? HELP_LIT_SIGN : WHEEL_SIGN;
      int play = ring || part == IpodHelp.Part.PLAY ? HELP_LIT_SIGN : WHEEL_SIGN;
      int sides = ring || part == IpodHelp.Part.SIDES ? HELP_LIT_SIGN : WHEEL_SIGN;
      c.text("MENU", x - c.width("MENU", 4.2F, true) / 2.0F, y - at + c.cap(4.2F) / 2.0F, 4.2F, menu, true);
      triangle(c, x - 1.5F, y + at, 1, 1.5F, play);
      c.fill(x + 0.7F, y + at - 1.5F, x + 1.4F, y + at + 1.5F, 0.0F, 0.35F, play);
      c.fill(x + 2.1F, y + at - 1.5F, x + 2.8F, y + at + 1.5F, 0.0F, 0.35F, play);

      for (int side = -1; side <= 1; side += 2) {
         triangle(c, x + side * (at - 1.5F), y, side, 1.5F, sides);
         triangle(c, x + side * (at + 1.1F), y, side, 1.5F, sides);
         float bar = x + side * (at + 2.8F);
         c.fill(bar - 0.35F, y - 1.5F, bar + 0.35F, y + 1.5F, 0.0F, 0.35F, sides);
      }

      if (ring) {
         float turn = (float) (time * 1.3 % (Math.PI * 2.0));
         helpArrow(c, x, y, WHEEL_R + 3.4F, turn);
         helpArrow(c, x, y, WHEEL_R + 3.4F, turn + half * 2.0F);
      }
   }

   /** A quarter of the wheel, around the angle. */
   private static void helpLight(IpodDisplay.Canvas c, float x, float y, float angle, int colour) {
      float w = WHEEL_R - KNOB_R - 1.4F;
      arcSpan(c, x, y, KNOB_R + 0.4F + w / 2.0F, w, angle - 0.72F, angle + 0.72F, 0.42F, colour, 12);
   }

   private static void helpArrow(IpodDisplay.Canvas c, float x, float y, float r, float from) {
      float to = from + 1.5F;
      arcSpan(c, x, y, r, 1.3F, from, to, 0.4F, HELP_LIT, 16);
      float cos = Mth.m_14089_(to);
      float sin = Mth.m_14031_(to);
      float px = x + r * cos;
      float py = y + r * sin;
      c.poly(px - sin * 4.0F, py + cos * 4.0F, px + cos * 2.3F, py + sin * 2.3F, px - cos * 2.3F, py - sin * 2.3F, px - cos * 2.3F, py - sin * 2.3F, 0.4F, HELP_LIT);
   }

   private static void triangle(IpodDisplay.Canvas c, float x, float y, int dir, float r, int colour) {
      float back = x - dir * r * 0.8F;
      float tip = x + dir * r * 0.8F;
      c.poly(back, y - r, back, y + r, tip, y, tip, y, 0.35F, colour);
   }

   /** Files going down into the window that Shift + right-click opens. */
   private static void helpFiles(IpodDisplay.Canvas c, float x, float y) {
      float t = (float) (System.nanoTime() / 1.0E9 % 2.4 / 2.4);
      float fall = Motion.decelerate(Math.min(1.0F, t / 0.45F));
      float seen = Math.min(1.0F, t / 0.12F) * (1.0F - Mth.m_14036_((t - 0.86F) / 0.14F, 0.0F, 1.0F));
      float x0 = x - 25.0F;
      float x1 = x + 25.0F;
      float y0 = y - 16.0F;
      float y1 = y + 22.0F;
      c.fill(x0, y0, x1, y1, 4.0F, 0.44F, 0x33FFFFFF);
      c.ring(x0, y0, x1, y1, 4.0F, 0.45F, 0.43F, 0x8CFFFFFF, 0x8CFFFFFF, 0.0F);
      c.fill(x0 + 4.0F, y0 + 4.0F, x0 + 19.0F, y0 + 5.8F, 0.9F, 0.42F, 0xB3FFFFFF);

      for (int i = 0; i < 3; i++) {
         float row = y0 + 11.0F + i * 8.0F;
         c.fill(x0 + 4.0F, row, x0 + 8.6F, row + 4.6F, 1.0F, 0.42F, 0x4DFFFFFF);
         c.fill(x0 + 11.0F, row + 1.4F, x1 - 5.0F - i * 4.0F, row + 3.2F, 0.9F, 0.42F, 0x33FFFFFF);
      }

      float w = 9.0F;
      float h = 11.6F;
      float py = y + 4.0F - (1.0F - fall) * 17.0F;
      float fold = 4.6F;
      int paper = Motion.fade(KEY_FACE, seen);
      // the sheet without its cut corner: three pieces that meet without a seam
      c.poly(x - w, py - h, x + w - fold, py - h, x + w - fold, py + h, x - w, py + h, 2, 0.38F, paper);
      c.poly(x + w - fold, py - h, x + w, py - h + fold, x + w, py + h, x + w - fold, py + h, 8, 0.38F, paper);
      c.poly(x + w - fold, py - h, x + w, py - h + fold, x + w - fold, py - h + fold, x + w - fold, py - h + fold, 0.37F, Motion.fade(0xFFBDBDB7, seen));
      int note = Motion.fade(INK, seen);
      c.fill(x - 4.6F, py + 2.6F, x - 0.8F, py + 5.8F, 1.6F, 0.36F, note);
      c.fill(x + 1.6F, py + 1.4F, x + 5.4F, py + 4.6F, 1.6F, 0.36F, note);
      c.fill(x - 1.8F, py - 5.0F, x - 0.8F, py + 4.4F, 0.0F, 0.36F, note);
      c.fill(x + 4.4F, py - 6.2F, x + 5.4F, py + 3.2F, 0.0F, 0.36F, note);
      c.poly(x - 1.8F, py - 5.0F, x + 5.4F, py - 6.2F, x + 5.4F, py - 3.6F, x - 1.8F, py - 2.4F, 0.36F, note);
   }

   private static List<String> limit(List<String> var0, int var1, IpodDisplay.Canvas var2, float var3, float var4, boolean var5) {
      if (var0.size() <= var1) {
         return var0;
      }

      ArrayList var6 = new ArrayList(var0.subList(0, var1));
      var6.set(var1 - 1, var2.fit((String)var6.get(var1 - 1) + " " + (String)var0.get(var1), var3, var4, var5));
      return var6;
   }

   private static String time(long var0) {
      long var2 = var0 / 1000L;
      return var2 / 60L + ":" + String.format("%02d", var2 % 60L);
   }

   static int mix(int var0, int var1, float var2) {
      int var3 = 0;

      for (int var4 = 0; var4 < 32; var4 += 8) {
         int var5 = var0 >>> var4 & 0xFF;
         int var6 = var1 >>> var4 & 0xFF;
         var3 |= Math.round(var5 + (var6 - var5) * var2) << var4;
      }

      return var3;
   }

   private record Box(float x0, float y0, float x1, float y1) {
      float w() {
         return this.x1 - this.x0;
      }
   }

   private static final class Look {
      String webSeen = "";
      long webChanged;
      long webDrawn;
      long webListened;
      final Motion.Spring panel = new Motion.Spring(68.0F, 20.0F);
      boolean panelSeen;
      long islandShownAt;
      long muteSeen;
      long islandGone;
      boolean iconPlaying;
      boolean iconSeen;
      long iconChanged;
      int flowShown = -1;
      int flowLeaving = -1;
      long flowChanged;
      @Nullable
      IpodUi.Page flowSeen;
      int flowDir = 1;
      final float[] leaveAlpha = new float[]{1.0F, 1.0F};
      final float[] leaveX = new float[2];
      final float[] leaveScale = new float[]{1.0F, 1.0F};
      final Motion.Spring volumeShown = new Motion.Spring(0.0F, 26.0F);
      final Motion.Spring volumeFill = new Motion.Spring(1.0F, 30.0F);
      boolean volumeReady;
      @Nullable
      MusicLibrary.Track trackSeen;
      long trackChanged;
      long listenedNs;
      long nowPlayingDrawn;
   }

   private static final class Canvas {
      private static final int MAX = 128;
      private static final int STRIDE = 8;
      final Matrix4f m;
      final MultiBufferSource buffers;
      final float w;
      final float h;
      final boolean sdf;
      final boolean frosted;
      final RenderType solid;
      final RenderType base;
      final RenderType edge;
      final RenderType shade;
      final RenderType island;
      final RenderType islandGlyphs;
      RenderType glass;
      RenderType glyphs;
      float textBack;
      float dx;
      float alpha = 1.0F;
      @Nullable
      IpodDisplay.Box bounds;
      private float cx0;
      private float cy0;
      private float cx1;
      private float cy1;
      private boolean softL;
      private boolean softT;
      private boolean softR;
      private boolean softB;
      private final float[] in = new float[1024];
      private final float[] tmp = new float[1024];
      private final float[] ox = new float[128];
      private final float[] oy = new float[128];
      private final float[] ix = new float[128];
      private final float[] iy = new float[128];
      private static final float BOX = 0.0F;
      private static final float POLYGON = 1.0F;
      private static final float PLAIN = 2.0F;
      private static final float OUTSIDE = 3.0F;
      private static final float SOFT = 0.6F;
      private static final float FAR = 10000.0F;
      private final float[] pxs = new float[4];
      private final float[] pys = new float[4];
      private final float[] vx = new float[4];
      private final float[] vy = new float[4];
      private final float[] nx = new float[4];
      private final float[] ny = new float[4];
      private final float[] nc = new float[4];
      private final float[] off = new float[4];
      private final float[] qx = new float[4];
      private final float[] qy = new float[4];
      private float bCx;
      private float bCy;
      private float bHx;
      private float bHy;
      private float bR;
      private float bRim;
      private float bKind;
      private float bX0;
      private float bY0;
      private float bU0;
      private float bV0;
      private float bSu;
      private float bSv;
      private float pTurn;
      private int pHard;

      Canvas(Matrix4f var1, MultiBufferSource var2, float var3, float var4) {
         this.m = var1;
         this.buffers = var2;
         this.w = var3;
         this.h = var4;
         // (a shader pack leaves out what is drawn into the world with shaders of our own)
         this.sdf = IpodRenderTypes.shapesReady() && (var2 instanceof Supersampler.Batching || var2 instanceof BufferSource && !ShaderPacks.active());
         this.frosted = this.sdf && IpodRenderTypes.frostedReady();
         this.solid = RenderType.m_110497_(IpodDisplay.white());
         this.glass = this.sdf ? IpodRenderTypes.shape("glass", IpodDisplay.white(), false) : IpodRenderTypes.layer("glass", IpodDisplay.white());
         this.glyphs = this.sdf ? IpodRenderTypes.shape("glyphs", IpodFont.ATLAS, true) : IpodRenderTypes.smooth(IpodFont.ATLAS, true);
         this.base = this.sdf ? IpodRenderTypes.shape("base", IpodDisplay.white(), false) : this.solid;
         this.edge = this.sdf ? IpodRenderTypes.shape("edge", IpodDisplay.white(), false) : this.solid;
         this.shade = this.sdf ? IpodRenderTypes.shape("shade", IpodDisplay.white(), false) : IpodRenderTypes.layer("shade", IpodDisplay.white());
         this.island = this.sdf ? IpodRenderTypes.shape("island", IpodDisplay.white(), false) : IpodRenderTypes.layer("island", IpodDisplay.white());
         this.islandGlyphs = this.sdf ? IpodRenderTypes.shape("island_glyphs", IpodFont.ATLAS, true) : IpodRenderTypes.layer("island_glyphs", IpodFont.ATLAS);
         this.unclip();
      }

      RenderType picture(String var1, ResourceLocation var2) {
         return this.sdf ? IpodRenderTypes.shape(var1, var2, false) : IpodRenderTypes.smooth(var2, false);
      }

      void clip(float var1, float var2, float var3, float var4) {
         this.cx0 = Math.max(0.0F, var1);
         this.cy0 = Math.max(0.0F, var2);
         this.cx1 = Math.min(this.w, var3);
         this.cy1 = Math.min(this.h, var4);
         if (this.bounds != null) {
            this.cx0 = Math.max(this.cx0, this.bounds.x0());
            this.cy0 = Math.max(this.cy0, this.bounds.y0());
            this.cx1 = Math.min(this.cx1, this.bounds.x1());
            this.cy1 = Math.min(this.cy1, this.bounds.y1());
         }

         this.softL = this.cx0 > 0.0F;
         this.softT = this.cy0 > 0.0F;
         this.softR = this.cx1 < this.w;
         this.softB = this.cy1 < this.h;
      }

      void unclip() {
         this.clip(0.0F, 0.0F, this.w, this.h);
      }

      void fill(float var1, float var2, float var3, float var4, float var5, float var6, int var7) {
         this.rrect(this.glass, var1, var2, var3, var4, var5, var6, var7, var7, 0.0F, 0.5F, 0.5F, 0.5F, 0.5F);
      }

      void rrect(
         RenderType var1,
         float var2,
         float var3,
         float var4,
         float var5,
         float var6,
         float var7,
         int var8,
         int var9,
         float var10,
         float var11,
         float var12,
         float var13,
         float var14
      ) {
         if (!(var4 <= var2) && !(var5 <= var3)) {
            if (this.sdf) {
               this.box(var1, var2, var3, var4, var5, var6, 0.0F, 0.0F, var7, var8, var9, var10, var11, var12, var13, var14);
            } else {
               int var15 = outline(var2, var3, var4, var5, var6, segments(var6), this.ox, this.oy);

               for (int var16 = 0; var16 < var15; var16++) {
                  float var17 = (this.ox[var16] - var2) / (var4 - var2);
                  float var18 = (this.oy[var16] - var3) / (var5 - var3);
                  this.put(
                     var16,
                     this.ox[var16],
                     this.oy[var16],
                     var11 + (var13 - var11) * var17,
                     var12 + (var14 - var12) * var18,
                     shade(var8, var9, var10, this.oy[var16] - var3)
                  );
               }

               this.emit(var1, var15, var7);
            }
         }
      }

      void ring(float var1, float var2, float var3, float var4, float var5, float var6, float var7, int var8, int var9, float var10) {
         if (!(var3 - var1 <= 2.0F * var6) && !(var4 - var2 <= 2.0F * var6)) {
            if (this.sdf) {
               this.box(this.glass, var1, var2, var3, var4, var5, var6, 0.0F, var7, var8, var9, var10, 0.5F, 0.5F, 0.5F, 0.5F);
            } else {
               int var11 = segments(var5);
               int var12 = outline(var1, var2, var3, var4, var5, var11, this.ox, this.oy);
               outline(var1 + var6, var2 + var6, var3 - var6, var4 - var6, var5 - var6, var11, this.ix, this.iy);

               for (int var13 = 0; var13 < var12; var13++) {
                  int var14 = (var13 + 1) % var12;
                  this.put(0, this.ox[var13], this.oy[var13], 0.5F, 0.5F, shade(var8, var9, var10, this.oy[var13] - var2));
                  this.put(1, this.ox[var14], this.oy[var14], 0.5F, 0.5F, shade(var8, var9, var10, this.oy[var14] - var2));
                  this.put(2, this.ix[var14], this.iy[var14], 0.5F, 0.5F, shade(var8, var9, var10, this.iy[var14] - var2));
                  this.put(3, this.ix[var13], this.iy[var13], 0.5F, 0.5F, shade(var8, var9, var10, this.iy[var13] - var2));
                  this.emit(this.glass, 4, var7);
               }
            }
         }
      }

      void poly(float var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9, int var10) {
         this.poly(var1, var2, var3, var4, var5, var6, var7, var8, 0, var9, var10);
      }

      void poly(float var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, int var9, float var10, int var11) {
         if (this.sdf) {
            this.pxs[0] = var1;
            this.pys[0] = var2;
            this.pxs[1] = var3;
            this.pys[1] = var4;
            this.pxs[2] = var5;
            this.pys[2] = var6;
            this.pxs[3] = var7;
            this.pys[3] = var8;
            this.polygon(var9, var10, var11);
         } else {
            this.put(0, var1, var2, 0.5F, 0.5F, var11);
            this.put(1, var3, var4, 0.5F, 0.5F, var11);
            this.put(2, var5, var6, 0.5F, 0.5F, var11);
            this.put(3, var7, var8, 0.5F, 0.5F, var11);
            this.emit(this.glass, 4, var10);
         }
      }

      void quad(RenderType var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9, float var10, int var11) {
         if (this.sdf) {
            this.box(var1, var2, var3, var4, var5, 0.0F, 0.0F, 2.0F, var10, var11, var11, 0.0F, var6, var7, var8, var9);
         } else {
            this.put(0, var2, var3, var6, var7, var11);
            this.put(1, var4, var3, var8, var7, var11);
            this.put(2, var4, var5, var8, var9, var11);
            this.put(3, var2, var5, var6, var9, var11);
            this.emit(var1, 4, var10);
         }
      }

      void plain(
         RenderType var1,
         float var2,
         float var3,
         float var4,
         float var5,
         float var6,
         int var7,
         int var8,
         float var9,
         float var10,
         float var11,
         float var12,
         float var13
      ) {
         if (this.sdf) {
            this.box(var1, var2, var3, var4, var5, 0.0F, 0.0F, 2.0F, var6, var7, var8, var9, var10, var11, var12, var13);
         } else {
            this.rrect(var1, var2, var3, var4, var5, 0.0F, var6, var7, var8, var9, var10, var11, var12, var13);
         }
      }

      void corners(float var1, float var2, int var3) {
         this.corners(this.sdf ? this.edge : this.solid, var1, var2, var3);
      }

      void corners(RenderType var1, float var2, float var3, int var4) {
         if (this.sdf) {
            if (this.buffers.m_6299_(var1) instanceof BufferVertexConsumer var5) {
               float var15 = -var3;
               float var7 = this.w / 2.0F;
               float var8 = this.h / 2.0F;

               for (int var9 = 0; var9 < 4; var9++) {
                  float var10 = var9 != 1 && var9 != 2 ? 0.0F : this.w - var2;
                  float var11 = var9 >= 2 ? this.h - var2 : 0.0F;
                  float var12 = var10 + var2;
                  float var13 = var11 + var2;
                  this.vertex(var5, var10, var11, var15, 0.5F, 0.5F, var4, var10 - var7, var11 - var8, var7, var8, var2, 0.0F, 3.0F);
                  this.vertex(var5, var10, var13, var15, 0.5F, 0.5F, var4, var10 - var7, var13 - var8, var7, var8, var2, 0.0F, 3.0F);
                  this.vertex(var5, var12, var13, var15, 0.5F, 0.5F, var4, var12 - var7, var13 - var8, var7, var8, var2, 0.0F, 3.0F);
                  this.vertex(var5, var12, var11, var15, 0.5F, 0.5F, var4, var12 - var7, var11 - var8, var7, var8, var2, 0.0F, 3.0F);
               }
            }
         } else {
            int var14 = segments(var2);
            float[][] var16 = new float[][]{{0.0F, 0.0F}, {this.w, 0.0F}, {this.w, this.h}, {0.0F, this.h}};
            float[][] var17 = new float[][]{{var2, var2}, {this.w - var2, var2}, {this.w - var2, this.h - var2}, {var2, this.h - var2}};

            for (int var18 = 0; var18 < 4; var18++) {
               for (int var19 = 0; var19 < var14; var19++) {
                  double var20 = Math.PI * (1.0 + 0.5 * var18) + (Math.PI / 2) * var19 / var14;
                  double var21 = Math.PI * (1.0 + 0.5 * var18) + (Math.PI / 2) * (var19 + 1) / var14;
                  this.put(0, var16[var18][0], var16[var18][1], 0.5F, 0.5F, var4);
                  this.put(1, var17[var18][0] + var2 * (float)Math.cos(var20), var17[var18][1] + var2 * (float)Math.sin(var20), 0.5F, 0.5F, var4);
                  this.put(2, var17[var18][0] + var2 * (float)Math.cos(var21), var17[var18][1] + var2 * (float)Math.sin(var21), 0.5F, 0.5F, var4);
                  this.emit(var1, 3, var3);
               }
            }
         }
      }

      void shaded(RenderType var1, float[] var2, float[] var3, int[] var4, float var5) {
         if (this.sdf) {
            if (this.buffers.m_6299_(var1) instanceof BufferVertexConsumer var6) {
               for (int var9 = 0; var9 < 4; var9++) {
                  this.vertex(var6, var2[var9], var3[var9], -var5, 0.5F, 0.5F, var4[var9], 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 2.0F);
               }
            }
         } else {
            for (int var8 = 0; var8 < 4; var8++) {
               this.put(var8, var2[var8], var3[var8], 0.5F, 0.5F, var4[var8]);
            }

            this.emit(var1, 4, var5);
         }
      }

      void mapped(RenderType var1, float[] var2, float[] var3, float[] var4, float[] var5, int[] var6, float var7) {
         if (this.sdf) {
            if (this.buffers.m_6299_(var1) instanceof BufferVertexConsumer var8) {
               for (int var11 = 0; var11 < 4; var11++) {
                  this.vertex(var8, var2[var11], var3[var11], -var7, var4[var11], var5[var11], var6[var11], 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 2.0F);
               }
            }
         } else {
            for (int var10 = 0; var10 < 4; var10++) {
               this.put(var10, var2[var10], var3[var10], var4[var10], var5[var10], var6[var10]);
            }

            this.emit(var1, 4, var7);
         }
      }

      RenderType cover(String var1, ResourceLocation var2) {
         return this.sdf ? IpodRenderTypes.shape(var1, var2, true) : IpodRenderTypes.smooth(var2, true);
      }

      private static int segments(float var0) {
         return var0 <= 0.0F ? 0 : (var0 < 1.5F ? 3 : (var0 < 4.0F ? 6 : 9));
      }

      private static int outline(float var0, float var1, float var2, float var3, float var4, int var5, float[] var6, float[] var7) {
         var4 = Math.max(0.0F, Math.min(var4, Math.min(var2 - var0, var3 - var1) / 2.0F));
         float[][] var8 = new float[][]{{var0 + var4, var1 + var4}, {var2 - var4, var1 + var4}, {var2 - var4, var3 - var4}, {var0 + var4, var3 - var4}};
         int var9 = 0;

         for (int var10 = 0; var10 < 4; var10++) {
            for (int var11 = 0; var11 <= var5; var11++) {
               double var12 = Math.PI * (1.0 + 0.5 * var10) + (var5 == 0 ? 0.0 : (Math.PI / 2) * var11 / var5);
               var6[var9] = var8[var10][0] + var4 * (float)Math.cos(var12);
               var7[var9] = var8[var10][1] + var4 * (float)Math.sin(var12);
               var9++;
            }
         }

         return var9;
      }

      private static int shade(int var0, int var1, float var2, float var3) {
         return !(var2 <= 0.0F) && !(var3 >= var2) ? IpodDisplay.mix(var0, var1, Math.max(0.0F, var3) / var2) : var1;
      }

      private void put(int var1, float var2, float var3, float var4, float var5, int var6) {
         int var7 = var1 * 8;
         this.in[var7] = var2 + this.dx;
         this.in[var7 + 1] = var3;
         this.in[var7 + 2] = var4;
         this.in[var7 + 3] = var5;
         this.in[var7 + 4] = (var6 >>> 24) * this.alpha;
         this.in[var7 + 5] = var6 >> 16 & 0xFF;
         this.in[var7 + 6] = var6 >> 8 & 0xFF;
         this.in[var7 + 7] = var6 & 0xFF;
      }

      private void emit(RenderType var1, int var2, float var3) {
         float var4 = Float.MAX_VALUE;
         float var5 = -Float.MAX_VALUE;
         float var6 = Float.MAX_VALUE;
         float var7 = -Float.MAX_VALUE;

         for (int var8 = 0; var8 < var2; var8++) {
            float var9 = this.in[var8 * 8];
            float var10 = this.in[var8 * 8 + 1];
            var4 = Math.min(var4, var9);
            var5 = Math.max(var5, var9);
            var6 = Math.min(var6, var10);
            var7 = Math.max(var7, var10);
         }

         if (!(var5 <= this.cx0) && !(var4 >= this.cx1) && !(var7 <= this.cy0) && !(var6 >= this.cy1)) {
            if (var4 < this.cx0 || var5 > this.cx1 || var6 < this.cy0 || var7 > this.cy1) {
               var2 = cut(this.in, var2, this.tmp, 0, this.cx0, true);
               var2 = cut(this.tmp, var2, this.in, 0, this.cx1, false);
               var2 = cut(this.in, var2, this.tmp, 1, this.cy0, true);
               var2 = cut(this.tmp, var2, this.in, 1, this.cy1, false);
               if (var2 < 3) {
                  return;
               }
            }

            float var17 = 0.0F;

            for (int var18 = 0; var18 < var2; var18++) {
               int var20 = (var18 + 1) % var2;
               var17 += this.in[var18 * 8] * this.in[var20 * 8 + 1] - this.in[var20 * 8] * this.in[var18 * 8 + 1];
            }

            if (var17 != 0.0F) {
               boolean var19 = var17 > 0.0F;
               VertexConsumer var21 = this.buffers.m_6299_(var1);
               float var11 = -var3;

               for (int var12 = 1; var12 + 1 < var2; var12 += 2) {
                  int var13 = Math.min(var12 + 2, var2 - 1);
                  this.vertex(var21, 0, var11);
                  this.vertex(var21, var19 ? var2 - var12 : var12, var11);
                  this.vertex(var21, var19 ? var2 - var12 - 1 : var12 + 1, var11);
                  this.vertex(var21, var19 ? var2 - var13 : var13, var11);
               }
            }
         }
      }

      private void vertex(VertexConsumer var1, int var2, float var3) {
         int var4 = var2 * 8;
         var1.m_252986_(this.m, this.in[var4], this.in[var4 + 1], var3)
            .m_6122_(Math.round(this.in[var4 + 5]), Math.round(this.in[var4 + 6]), Math.round(this.in[var4 + 7]), Math.round(this.in[var4 + 4]))
            .m_7421_(this.in[var4 + 2], this.in[var4 + 3])
            .m_85969_(15728880)
            .m_5752_();
      }

      private static int cut(float[] var0, int var1, float[] var2, int var3, float var4, boolean var5) {
         int var6 = 0;

         for (int var7 = 0; var7 < var1; var7++) {
            int var8 = (var7 + var1 - 1) % var1;
            float var9 = side(var0, var7, var3, var4, var5);
            float var10 = side(var0, var8, var3, var4, var5);
            if (var9 >= 0.0F) {
               if (var10 < 0.0F && var9 > 0.0F) {
                  var6 = between(var0, var8, var7, var10 / (var10 - var9), var2, var6);
               }

               System.arraycopy(var0, var7 * 8, var2, var6 * 8, 8);
               var6++;
            } else if (var10 > 0.0F) {
               var6 = between(var0, var8, var7, var10 / (var10 - var9), var2, var6);
            }
         }

         return var6;
      }

      private static float side(float[] var0, int var1, int var2, float var3, boolean var4) {
         float var5 = var0[var1 * 8 + var2] - var3;
         return var4 ? var5 : -var5;
      }

      private static int between(float[] var0, int var1, int var2, float var3, float[] var4, int var5) {
         int var6 = var1 * 8;
         int var7 = var2 * 8;
         int var8 = var5 * 8;

         for (int var9 = 0; var9 < 8; var9++) {
            var4[var8 + var9] = var0[var6 + var9] + (var0[var7 + var9] - var0[var6 + var9]) * var3;
         }

         return var5 + 1;
      }

      private void box(
         RenderType var1,
         float var2,
         float var3,
         float var4,
         float var5,
         float var6,
         float var7,
         float var8,
         float var9,
         int var10,
         int var11,
         float var12,
         float var13,
         float var14,
         float var15,
         float var16
      ) {
         if (!(var4 <= var2) && !(var5 <= var3)) {
            float var17 = var8 == 2.0F ? 0.0F : 0.6F;
            float var18 = var2 - var17;
            float var19 = var4 + var17;
            float var20 = var3 - var17;
            float var21 = var5 + var17;
            if (!(var19 + this.dx <= this.cx0)
               && !(var18 + this.dx >= this.cx1)
               && !(var21 <= this.cy0)
               && !(var20 >= this.cy1)
               && this.buffers.m_6299_(var1) instanceof BufferVertexConsumer var22) {
               this.bCx = (var2 + var4) / 2.0F;
               this.bCy = (var3 + var5) / 2.0F;
               this.bHx = (var4 - var2) / 2.0F;
               this.bHy = (var5 - var3) / 2.0F;
               this.bR = var6;
               this.bRim = var7;
               this.bKind = var8;
               this.bX0 = var2;
               this.bY0 = var3;
               this.bU0 = var13;
               this.bV0 = var14;
               this.bSu = (var15 - var13) / (var4 - var2);
               this.bSv = (var16 - var14) / (var5 - var3);
               float var26 = -var9;
               float var24 = var20;
               if (var12 > 0.0F) {
                  if (var3 > var24) {
                     this.band(var22, var18, var19, var24, var3, var26, var10, var11, var12);
                     var24 = var3;
                  }

                  float var25 = Math.min(var3 + var12, var21);
                  if (var25 > var24) {
                     this.band(var22, var18, var19, var24, var25, var26, var10, var11, var12);
                     var24 = var25;
                  }
               }

               if (var21 > var24) {
                  this.band(var22, var18, var19, var24, var21, var26, var10, var11, var12);
               }
            }
         }
      }

      private void band(BufferVertexConsumer var1, float var2, float var3, float var4, float var5, float var6, int var7, int var8, float var9) {
         int var10 = shade(var7, var8, var9, var4 - this.bY0);
         int var11 = shade(var7, var8, var9, var5 - this.bY0);
         this.boxVertex(var1, var2, var4, var6, var10);
         this.boxVertex(var1, var2, var5, var6, var11);
         this.boxVertex(var1, var3, var5, var6, var11);
         this.boxVertex(var1, var3, var4, var6, var10);
      }

      private void boxVertex(BufferVertexConsumer var1, float var2, float var3, float var4, int var5) {
         this.vertex(
            var1,
            var2,
            var3,
            var4,
            this.bU0 + (var2 - this.bX0) * this.bSu,
            this.bV0 + (var3 - this.bY0) * this.bSv,
            var5,
            var2 - this.bCx,
            var3 - this.bCy,
            this.bHx,
            this.bHy,
            this.bR,
            this.bRim,
            this.bKind
         );
      }

      private void polygon(int var1, float var2, int var3) {
         int var4 = this.moveEdges(var1);
         if (var4 >= 3 && this.buffers.m_6299_(this.glass) instanceof BufferVertexConsumer var5) {
            float var9 = -var2;

            for (int var7 = 0; var7 < 4; var7++) {
               int var8 = Math.min(var7, var4 - 1);
               if (this.pTurn > 0.0F) {
                  var8 = var4 - 1 - var8;
               }

               this.vertex(
                  var5,
                  this.qx[var8],
                  this.qy[var8],
                  var9,
                  0.5F,
                  0.5F,
                  var3,
                  this.edgeDistance(0, var8, var4, this.pHard),
                  this.edgeDistance(1, var8, var4, this.pHard),
                  this.edgeDistance(2, var8, var4, this.pHard),
                  this.edgeDistance(3, var8, var4, this.pHard),
                  0.0F,
                  0.0F,
                  1.0F
               );
            }
         }
      }

      void perspective(RenderType var1, float[] var2, float[] var3, float[] var4, float[] var5, float[] var6, int[] var7, float var8) {
         System.arraycopy(var2, 0, this.pxs, 0, 4);
         System.arraycopy(var3, 0, this.pys, 0, 4);
         float var9 = var2[1] - var2[0];
         float var10 = var3[1] - var3[0];
         float var11 = var2[2] - var2[0];
         float var12 = var3[2] - var3[0];
         float var13 = var9 * var12 - var10 * var11;
         if (!(Math.abs(var13) < 1.0E-6F) && this.moveEdges(0) == 4 && this.buffers.m_6299_(var1) instanceof BufferVertexConsumer var14) {
            float var25 = -var8;

            for (int var16 = 0; var16 < 4; var16++) {
               int var17 = this.pTurn > 0.0F ? 3 - var16 : var16;
               float var18 = this.qx[var17] - var2[0];
               float var19 = this.qy[var17] - var3[0];
               float var20 = (var18 * var12 - var11 * var19) / var13;
               float var21 = (var9 * var19 - var18 * var10) / var13;
               float var22 = var6[0] + var20 * (var6[1] - var6[0]) + var21 * (var6[2] - var6[0]);
               float var23 = var4[0] * var6[0] + var20 * (var4[1] * var6[1] - var4[0] * var6[0]) + var21 * (var4[2] * var6[2] - var4[0] * var6[0]);
               float var24 = var5[0] * var6[0] + var20 * (var5[1] * var6[1] - var5[0] * var6[0]) + var21 * (var5[2] * var6[2] - var5[0] * var6[0]);
               this.vertex(
                  var14,
                  this.qx[var17],
                  this.qy[var17],
                  var25,
                  var23,
                  var24,
                  var7[var17],
                  this.edgeDistance(0, var17, 4, 0),
                  this.edgeDistance(1, var17, 4, 0),
                  this.edgeDistance(2, var17, 4, 0),
                  this.edgeDistance(3, var17, 4, 0),
                  0.0F,
                  0.0F,
                  1.0F,
                  var22
               );
            }
         }
      }

      private int moveEdges(int var1) {
         int var2 = 0;
         int var3 = 0;

         for (int var4 = 0; var4 < 4; var4++) {
            int var5 = var4 + 1 & 3;
            if (this.pxs[var4] != this.pxs[var5] || this.pys[var4] != this.pys[var5]) {
               this.vx[var2] = this.pxs[var4];
               this.vy[var2] = this.pys[var4];
               if ((var1 >> var4 & 1) != 0) {
                  var3 |= 1 << var2;
               }

               var2++;
            }
         }

         if (var2 < 3) {
            return 0;
         }

         float var15 = 0.0F;

         for (int var16 = 0; var16 < var2; var16++) {
            int var6 = (var16 + 1) % var2;
            var15 += this.vx[var16] * this.vy[var6] - this.vx[var6] * this.vy[var16];
         }

         if (var15 == 0.0F) {
            return 0;
         }

         float var17 = var15 > 0.0F ? 1.0F : -1.0F;
         this.pTurn = var17;
         this.pHard = var3;

         for (int var18 = 0; var18 < var2; var18++) {
            int var7 = (var18 + 1) % var2;
            float var8 = this.vx[var7] - this.vx[var18];
            float var9 = this.vy[var7] - this.vy[var18];
            float var10 = (float)Math.sqrt(var8 * var8 + var9 * var9);
            this.nx[var18] = -var9 / var10 * var17;
            this.ny[var18] = var8 / var10 * var17;
            this.nc[var18] = this.nx[var18] * this.vx[var18] + this.ny[var18] * this.vy[var18];
            this.off[var18] = (var3 >> var18 & 1) != 0 ? 0.0F : 0.6F;
         }

         float var19 = Float.MAX_VALUE;
         float var20 = -Float.MAX_VALUE;
         float var21 = Float.MAX_VALUE;
         float var22 = -Float.MAX_VALUE;

         for (int var23 = 0; var23 < var2; var23++) {
            int var11 = (var23 + var2 - 1) % var2;
            float var12 = this.nx[var11] * this.ny[var23] - this.ny[var11] * this.nx[var23];
            float var13 = this.nc[var11] - this.off[var11];
            float var14 = this.nc[var23] - this.off[var23];
            if (Math.abs(var12) < 1.0E-4F) {
               this.qx[var23] = this.vx[var23] - this.nx[var23] * this.off[var23];
               this.qy[var23] = this.vy[var23] - this.ny[var23] * this.off[var23];
            } else {
               this.qx[var23] = (var13 * this.ny[var23] - this.ny[var11] * var14) / var12;
               this.qy[var23] = (this.nx[var11] * var14 - var13 * this.nx[var23]) / var12;
            }

            var19 = Math.min(var19, this.qx[var23]);
            var20 = Math.max(var20, this.qx[var23]);
            var21 = Math.min(var21, this.qy[var23]);
            var22 = Math.max(var22, this.qy[var23]);
         }

         return !(var20 + this.dx <= this.cx0) && !(var19 + this.dx >= this.cx1) && !(var22 <= this.cy0) && !(var21 >= this.cy1) ? var2 : 0;
      }

      private float edgeDistance(int var1, int var2, int var3, int var4) {
         return var1 < var3 && (var4 >> var1 & 1) == 0 ? this.nx[var1] * this.qx[var2] + this.ny[var1] * this.qy[var2] - this.nc[var1] : 10000.0F;
      }

      private void vertex(
         BufferVertexConsumer var1,
         float var2,
         float var3,
         float var4,
         float var5,
         float var6,
         int var7,
         float var8,
         float var9,
         float var10,
         float var11,
         float var12,
         float var13,
         float var14
      ) {
         this.vertex(var1, var2, var3, var4, var5, var6, var7, var8, var9, var10, var11, var12, var13, var14, 0.0F);
      }

      private void vertex(
         BufferVertexConsumer var1,
         float var2,
         float var3,
         float var4,
         float var5,
         float var6,
         int var7,
         float var8,
         float var9,
         float var10,
         float var11,
         float var12,
         float var13,
         float var14,
         float var15
      ) {
         float var16 = var2 + this.dx;
         var1.m_252986_(this.m, var16, var3, var4)
            .m_6122_(var7 >> 16 & 0xFF, var7 >> 8 & 0xFF, var7 & 0xFF, Math.round((var7 >>> 24) * this.alpha))
            .m_7421_(var5, var6)
            .m_85969_(15728880);
         floats(var1, var8, var9, var10, var11);
         floats(var1, var12, var13, var14, var15);
         floats(
            var1,
            this.softL ? var16 - this.cx0 : 10000.0F,
            this.softR ? this.cx1 - var16 : 10000.0F,
            this.softT ? var3 - this.cy0 : 10000.0F,
            this.softB ? this.cy1 - var3 : 10000.0F
         );
         var1.m_5752_();
      }

      private static void floats(BufferVertexConsumer var0, float var1, float var2, float var3, float var4) {
         var0.m_5832_(0, var1);
         var0.m_5832_(4, var2);
         var0.m_5832_(8, var3);
         var0.m_5832_(12, var4);
         var0.m_5751_();
      }

      float cap(float var1) {
         return IpodFont.ok() ? IpodFont.capHeight(var1 > 11.0F) * var1 : var1 * 0.7F;
      }

      float width(String var1, float var2, boolean var3) {
         if (!IpodFont.ok()) {
            return Minecraft.m_91087_().f_91062_.m_92895_(var1) * var2 / 10.0F;
         }

         boolean var4 = var2 > 11.0F;
         return IpodFont.advance(var1, var3, var4) * var2 / IpodFont.px(var4);
      }

      float text(String var1, float var2, float var3, float var4, int var5, boolean var6) {
         if (var1.isEmpty()) {
            return 0.0F;
         }

         if (!IpodFont.ok()) {
            return this.mcText(var1, var2, var3, var4, var5);
         }

         boolean var7 = var4 > 11.0F;
         float var8 = var4 / IpodFont.px(var7);
         float var9 = var2;
         int var10 = 0;

         while (var10 < var1.length()) {
            int var11 = var1.codePointAt(var10);
            var10 += Character.charCount(var11);
            IpodFont.Glyph var12 = IpodFont.glyph(var11, var6, var7);
            if (!var12.blank()) {
               float var13 = var9 + var12.x() * var8;
               float var14 = var3 + var12.y() * var8;
               this.quad(
                  this.glyphs,
                  var13,
                  var14,
                  var13 + var12.w() * var8,
                  var14 + var12.h() * var8,
                  var12.u0(),
                  var12.v0(),
                  var12.u1(),
                  var12.v1(),
                  this.textBack,
                  var5
               );
            }

            var9 += var12.advance() * var8;
         }

         return var9 - var2;
      }

      private float mcText(String var1, float var2, float var3, float var4, int var5) {
         Font var6 = Minecraft.m_91087_().f_91062_;
         float var7 = var4 / 10.0F;
         float var8 = var6.m_92895_(var1) * var7;
         if (!(var2 + this.dx < this.cx0) && !(var2 + this.dx + var8 > this.cx1) && !(var3 - 7.0F * var7 < this.cy0) && !(var3 > this.cy1)) {
            Matrix4f var9 = new Matrix4f(this.m).translate(var2 + this.dx, var3 - 7.0F * var7, 0.0F).scale(var7, var7, 1.0F);
            var6.m_271703_(var1, 0.0F, 0.0F, Motion.fade(var5, this.alpha), false, var9, this.buffers, DisplayMode.POLYGON_OFFSET, 0, 15728880);
            return var8;
         } else {
            return var8;
         }
      }

      String fit(String var1, float var2, float var3, boolean var4) {
         if (this.width(var1, var3, var4) <= var2) {
            return var1;
         }

         float var5 = var2 - this.width("…", var3, var4);
         StringBuilder var6 = new StringBuilder();
         float var7 = 0.0F;
         int var8 = 0;

         while (var8 < var1.length()) {
            int var9 = var1.codePointAt(var8);
            String var10 = new String(Character.toChars(var9));
            float var11 = this.width(var10, var3, var4);
            if (var7 + var11 > var5) {
               break;
            }

            var6.append(var10);
            var7 += var11;
            var8 += Character.charCount(var9);
         }

         return var6.toString().stripTrailing() + "…";
      }

      List<String> wrap(String var1, float var2, float var3, boolean var4) {
         ArrayList var5 = new ArrayList();
         StringBuilder var6 = new StringBuilder();

         for (String var10 : var1.trim().split("\\s+")) {
            String var11 = var6.length() == 0 ? var10 : var6 + " " + var10;
            if (this.width(var11, var3, var4) <= var2) {
               var6.setLength(0);
               var6.append(var11);
            } else {
               if (var6.length() > 0) {
                  var5.add(var6.toString());
               }

               var6.setLength(0);
               var6.append(this.width(var10, var3, var4) <= var2 ? var10 : this.fit(var10, var2, var3, var4));
            }
         }

         if (var6.length() > 0) {
            var5.add(var6.toString());
         }

         return var5;
      }
   }

   private record Flow(int index, float offset, float alpha, @Nullable CoverArt.Art art) {
   }

   private record LyricPage(
      Lyrics lyrics, int index, float maxW, float maxH, float size, String[] words, float[] wx, float[] wy, float[] ww, long[] at, long[] end
   ) {
   }
}
