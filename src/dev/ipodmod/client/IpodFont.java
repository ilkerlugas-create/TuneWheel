package dev.ipodmod.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.logging.LogUtils;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

final class IpodFont {
   private static final Logger LOG = LogUtils.getLogger();
   static final ResourceLocation ATLAS = new ResourceLocation("ipodmod", "dynamic/ipod_font");
   static final float SMALL_PX = 56.0F;
   static final float LARGE_PX = 150.0F;
   static final float LARGE_FROM = 11.0F;
   private static final int ATLAS_W = 2048;
   private static final int ATLAS_H = 1024;
   private static final int MIP_LEVELS = 4;
   private static final int PAD = 3;
   private static final String[] FAMILIES = new String[]{
      "Helvetica Neue", "Helvetica", "Arial", "Liberation Sans", "Nimbus Sans", "DejaVu Sans", "Segoe UI", "SansSerif"
   };
   private static volatile boolean initDone;
   private static boolean ok;
   private static Font regular;
   private static Font bold;
   private static Font fallbackRegular;
   private static Font fallbackBold;
   private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
   @Nullable
   private static CompletableFuture<Void> warmUp;
   private static final Map<Integer, IpodFont.Glyph> GLYPHS = new HashMap<>();
   @Nullable
   private static NativeImage image;
   @Nullable
   private static IpodFont.AtlasTexture texture;
   private static int penX;
   private static int penY;
   private static int rowH;
   private static boolean mipsDirty;
   private static float capSmall = 0.72F;
   private static float capLarge = 0.72F;
   private static BufferedImage scratch = new BufferedImage(256, 256, 10);

   private IpodFont() {
   }

   static void warmUpAsync() {
      if (warmUp == null) {
         warmUp = CompletableFuture.runAsync(IpodFont::initFonts, Util.m_183991_());
      }
   }

   static boolean ok() {
      if (!initDone) {
         initFonts();
      }

      return ok;
   }

   private static synchronized void initFonts() {
      if (!initDone) {
         try {
            Set<String> have = Set.of(
               Arrays.stream(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(Locale.ROOT))
                  .map(s -> s.toLowerCase(Locale.ROOT))
                  .toArray(String[]::new)
            );
            String family = "SansSerif";

            for (String f : FAMILIES) {
               if (have.contains(f.toLowerCase(Locale.ROOT))) {
                  family = f;
                  break;
               }
            }

            regular = new Font(family, 0, 1).deriveFont(56.0F);
            bold = new Font(family, 1, 1).deriveFont(56.0F);
            fallbackRegular = new Font("SansSerif", 0, 1).deriveFont(56.0F);
            fallbackBold = new Font("SansSerif", 1, 1).deriveFont(56.0F);
            Rectangle h = bold.createGlyphVector(FRC, "H").getPixelBounds(FRC, 0.0F, 0.0F);
            if (h.height > 0) {
               capSmall = capLarge = h.height / 56.0F;
            }

            render("A", bold, 56.0F);
            emptyImage(); // (here, because it takes a while and the game would stand still)
            ok = true;
            LOG.info("iPod screen font: {}", family);
         } catch (Throwable t) {
            ok = false;
            LOG.warn("iPod screen font unavailable, using Minecraft's font", t);
         }

         initDone = true;
      }
   }

   static Font awtBold(float px) {
      return ok() && bold != null ? bold.deriveFont(px) : new Font("SansSerif", 1, 1).deriveFont(px);
   }

   static void begin() {
      if (ok()) {
         ensureAtlas();
      }
   }

   static float capHeight(boolean large) {
      return large ? capLarge : capSmall;
   }

   static float px(boolean large) {
      return large ? 150.0F : 56.0F;
   }

   static IpodFont.Glyph glyph(int cp, boolean isBold, boolean large) {
      int key = cp | (isBold ? 1073741824 : 0) | (large ? 536870912 : 0);
      IpodFont.Glyph g = GLYPHS.get(key);
      if (g == null) {
         g = rasterise(cp, isBold, large);
         GLYPHS.put(key, g);
      }

      return g;
   }

   static float advance(String s, boolean isBold, boolean large) {
      float w = 0.0F;
      int i = 0;

      while (i < s.length()) {
         int cp = s.codePointAt(i);
         w += glyph(cp, isBold, large).advance();
         i += Character.charCount(cp);
      }

      return w;
   }

   static void flush() {
      if (mipsDirty && texture != null) {
         texture.m_117966_();
         GL30.glGenerateMipmap(3553);
         mipsDirty = false;
      }
   }

   private static IpodFont.Glyph rasterise(int cp, boolean isBold, boolean large) {
      float px = px(large);
      Font f = isBold ? bold : regular;
      if (!f.canDisplay(cp)) {
         f = isBold ? fallbackBold : fallbackRegular;
      }

      f = f.deriveFont(px);
      String s = new String(Character.toChars(cp));
      GlyphVector gv = f.createGlyphVector(FRC, s);
      float advance = (float)gv.getGlyphPosition(gv.getNumGlyphs()).getX();
      Rectangle b = gv.getPixelBounds(FRC, 0.0F, 0.0F);
      if (b.width > 0 && b.height > 0 && !Character.isWhitespace(cp)) {
         int w = b.width + 6;
         int h = b.height + 6;
         ensureAtlas();
         if (penX + w > 2048) {
            penX = 0;
            penY = penY + rowH;
            rowH = 0;
         }

         if (penY + h > 1024) {
            clearAtlas();
         }

         int x = penX;
         int y = penY;
         penX += w;
         rowH = Math.max(rowH, h);
         byte[] alpha = render(gv, b, w, h);
         NativeImage img = image;

         for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
               int a = alpha[j * w + i] & 255;
               img.m_84988_(x + i, y + j, a << 24 | 16777215);
            }
         }

         texture.m_117966_();
         img.m_85013_(0, x, y, x, y, w, h, true, true, true, false);
         mipsDirty = true;
         float bx = b.x - 3;
         float by = b.y - 3;
         return new IpodFont.Glyph(x / 2048.0F, y / 1024.0F, (x + w) / 2048.0F, (y + h) / 1024.0F, bx, by, w, h, advance);
      } else {
         return new IpodFont.Glyph(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, advance);
      }
   }

   private static byte[] render(String s, Font f, float px) {
      GlyphVector gv = f.deriveFont(px).createGlyphVector(FRC, s);
      Rectangle b = gv.getPixelBounds(FRC, 0.0F, 0.0F);
      return render(gv, b, Math.max(1, b.width + 6), Math.max(1, b.height + 6));
   }

   private static byte[] render(GlyphVector gv, Rectangle b, int w, int h) {
      if (scratch.getWidth() < w || scratch.getHeight() < h) {
         scratch = new BufferedImage(Math.max(w, scratch.getWidth()), Math.max(h, scratch.getHeight()), 10);
      }

      Graphics2D g = scratch.createGraphics();
      g.setColor(Color.BLACK);
      g.fillRect(0, 0, w, h);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      g.setColor(Color.WHITE);
      g.drawGlyphVector(gv, 3 - b.x, 3 - b.y);
      g.dispose();
      byte[] src = ((DataBufferByte)scratch.getRaster().getDataBuffer()).getData();
      int stride = scratch.getWidth();
      byte[] out = new byte[w * h];

      for (int j = 0; j < h; j++) {
         System.arraycopy(src, j * stride, out, j * w, w);
      }

      return out;
   }

   private static synchronized void emptyImage() {
      if (image == null) {
         NativeImage made = new NativeImage(2048, 1024, true);
         made.m_84997_(0, 0, 2048, 1024, 16777215);
         image = made;
      }
   }

   private static void ensureAtlas() {
      if (texture == null) {
         emptyImage();
         texture = new IpodFont.AtlasTexture();
         Minecraft.m_91087_().m_91097_().m_118495_(ATLAS, texture);
         texture.m_117966_();
         image.m_85013_(0, 0, 0, 0, 0, 2048, 1024, true, true, true, false);
         mipsDirty = true;
      }
   }

   private static void clearAtlas() {
      GLYPHS.clear();
      penX = penY = rowH = 0;
      image.m_84997_(0, 0, 2048, 1024, 16777215);
      texture.m_117966_();
      image.m_85013_(0, 0, 0, 0, 0, 2048, 1024, true, true, true, false);
      mipsDirty = true;
   }

   private static final class AtlasTexture extends AbstractTexture {
      AtlasTexture() {
         TextureUtil.prepareImage(this.m_117963_(), 4, 2048, 1024);
      }

      @Override
      public void m_6704_(ResourceManager manager) {
      }
   }

   record Glyph(float u0, float v0, float u1, float v1, float x, float y, float w, float h, float advance) {
      boolean blank() {
         return this.w <= 0.0F;
      }
   }
}
