package dev.ipodmod.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.platform.NativeImage.Format;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.geom.Ellipse2D.Float;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL30;

final class CoverArt {
   static final ResourceLocation ATLAS = new ResourceLocation("ipodmod", "dynamic/cover_flow");
   static final int SIZE = 240;
   static final int GUTTER = 8;
   static final int CELL = 256;
   private static final int GRID = 4;
   private static final int ATLAS_SIZE = 1024;
   private static final int MAX_LEVEL = 4;
   private static final int LOADS_PER_FRAME = 2;
   private static final LinkedHashMap<MusicLibrary.Track, CoverArt.Entry> CACHE = new LinkedHashMap<>(16, 0.75F, true);
   private static final Deque<Integer> FREE = new ArrayDeque<>();
   @Nullable
   private static CoverArt.AtlasTexture atlas;
   private static int loadsLeft;
   private static final int[][] PALETTES;
   private static final float SUN_X = 0.72F;
   private static final float SUN_Y = 0.3F;
   private static final float SUN_R = 0.183F;
   private static final float WORD_X = 0.06F;
   private static final float WORD_BASE = 0.925F;
   private static final float WORD_CAP = 0.045F;
   private static final float WORD_TRACKING = 0.12F;
   @Nullable
   private static ResourceLocation glow;

   private CoverArt() {
   }

   static void beginFrame() {
      loadsLeft = 2;
   }

   @Nullable
   static CoverArt.Art get(MusicLibrary.Track track) {
      CoverArt.Entry e = CACHE.get(track);
      if (e != null) {
         return e.art();
      }

      if (loadsLeft <= 0 || track.cover() == null && !MusicLibrary.known(track.audio())) {
         return null;
      }

      loadsLeft--;
      if (FREE.isEmpty()) {
         Iterator<CoverArt.Entry> oldest = CACHE.values().iterator();
         FREE.add(oldest.next().slot());
         oldest.remove();
      }

      int slot = FREE.poll();
      NativeImage img = track.cover() != null ? readSquare(track) : null;
      if (track.cover() == null) {
         CoverFinder.find(track, IpodSettings.viewing().online);
      }

      if (img == null) {
         img = made(track);
      }

      int colour = average(img);
      upload(bordered(img), slot);
      float x0 = slot % 4 * 256 + 8;
      float y0 = slot / 4 * 256 + 8;
      CoverArt.Art art = new CoverArt.Art(x0 / 1024.0F, y0 / 1024.0F, (x0 + 240.0F) / 1024.0F, (y0 + 240.0F) / 1024.0F, colour);
      CACHE.put(track, new CoverArt.Entry(slot, art));
      return art;
   }

   static void retain(Collection<MusicLibrary.Track> tracks) {
      Set<MusicLibrary.Track> keep = new HashSet<>(tracks);
      CACHE.entrySet().removeIf(e -> {
         if (keep.contains(e.getKey())) {
            return false;
         }

         FREE.add(e.getValue().slot());
         return true;
      });
   }

   private static void upload(NativeImage img, int slot) {
      if (atlas == null) {
         atlas = new CoverArt.AtlasTexture();
         Minecraft.m_91087_().m_91097_().m_118495_(ATLAS, atlas);
      }

      atlas.m_117966_();
      img.m_85013_(0, slot % 4 * 256, slot / 4 * 256, 0, 0, 256, 256, true, true, true, true);
      GL30.glGenerateMipmap(3553);
   }

   private static NativeImage bordered(NativeImage img) {
      NativeImage out = new NativeImage(Format.RGBA, 256, 256, false);

      for (int y = 0; y < 256; y++) {
         int sy = Math.min(Math.max(y - 8, 0), 239);

         for (int x = 0; x < 256; x++) {
            out.m_84988_(x, y, img.m_84985_(Math.min(Math.max(x - 8, 0), 239), sy));
         }
      }

      img.close();
      return out;
   }

   @Nullable
   private static NativeImage readSquare(MusicLibrary.Track track) {
      try (
         InputStream in = Files.newInputStream(track.cover());
         NativeImage src = NativeImage.m_85048_(Format.RGBA, in);
      ) {
         int side = Math.min(src.m_84982_(), src.m_85084_());
         NativeImage out = new NativeImage(Format.RGBA, 240, 240, false);
         src.m_85034_((src.m_84982_() - side) / 2, (src.m_85084_() - side) / 2, side, side, out);
         return out;
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }

   private static int average(NativeImage img) {
      long r = 0L;
      long g = 0L;
      long b = 0L;
      long n = 0L;

      for (int y = 8; y < 240; y += 16) {
         for (int x = 8; x < 240; x += 16) {
            int abgr = img.m_84985_(x, y);
            if (abgr >>> 24 >= 128) {
               r += abgr & 0xFF;
               g += abgr >> 8 & 0xFF;
               b += abgr >> 16 & 0xFF;
               n++;
            }
         }
      }

      return n == 0L ? -1 : 0xFF000000 | (int)(r / n) << 16 | (int)(g / n) << 8 | (int)(b / n);
   }

   private static NativeImage made(MusicLibrary.Track track) {
      int[] p = PALETTES[Math.floorMod((track.artist() + "|" + track.title()).hashCode(), PALETTES.length)];
      BufferedImage bi = new BufferedImage(240, 240, 2);
      Graphics2D g = bi.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.setPaint(new GradientPaint(0.0F, 0.0F, new Color(p[0], true), 240.0F, 240.0F, new Color(p[1], true)));
      g.fillRect(0, 0, 240, 240);
      g.setColor(new Color(p[2], true));
      float r = 43.92F;
      g.fill(new Float(172.8F - r, 72.0F - r, 2.0F * r, 2.0F * r));
      String word = word(track.title());
      if (!word.isEmpty()) {
         float px = 15.0F;
         Font f = IpodFont.awtBold(px).deriveFont(Map.of(TextAttribute.TRACKING, 0.12F));
         float room = 211.2F;
         float wide = g.getFontMetrics(f).stringWidth(word);
         if (wide > room) {
            f = f.deriveFont(px * room / wide);
         }

         g.setFont(f);
         g.setColor(new Color(p[3], true));
         g.drawString(word, 14.4F, 222.0F);
      }

      g.dispose();
      NativeImage img = new NativeImage(Format.RGBA, 240, 240, false);

      for (int y = 0; y < 240; y++) {
         for (int x = 0; x < 240; x++) {
            int argb = bi.getRGB(x, y);
            img.m_84988_(x, y, argb & -16711936 | argb >> 16 & 0xFF | (argb & 0xFF) << 16);
         }
      }

      return img;
   }

   private static String word(String title) {
      for (String w : title.trim().split("[\\s\\p{Punct}]+")) {
         if (!w.isEmpty()) {
            String lang = Minecraft.m_91087_().m_91102_().m_264236_();
            Locale locale = lang.startsWith("tr") ? Locale.forLanguageTag("tr") : Locale.ROOT;
            return (w.length() > 12 ? w.substring(0, 12) : w).toUpperCase(locale);
         }
      }

      return "";
   }

   static ResourceLocation glow() {
      if (glow == null) {
         int n = 64;
         NativeImage img = new NativeImage(n, n, false);

         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               float dx = (x + 0.5F) / n * 2.0F - 1.0F;
               float dy = (y + 0.5F) / n * 2.0F - 1.0F;
               float d = Math.min(1.0F, dx * dx + dy * dy);
               float a = (1.0F - d) * (1.0F - d);
               img.m_84988_(x, y, Math.round(a * 255.0F) << 24 | 16777215);
            }
         }

         glow = Minecraft.m_91087_().m_91097_().m_118490_("ipodmod_glow", new DynamicTexture(img));
      }

      return glow;
   }

   static {
      for (int i = 0; i < 16; i++) {
         FREE.add(i);
      }

      PALETTES = new int[][]{
         {-15782332, -14710144, -597382, -1},
         {-733762, -2393242, -2064, -10868192},
         {-15003068, -9749533, -1486708, -1},
         {-19641, -41414, -3132, -11919864},
         {-3874824, -12747045, -1, -15848875},
         {-1509670, -9587878, -1023665, -14729961},
         {-13956340, -2936260, -789009, -1},
         {-5316640, -14848910, -11170, -1}
      };
   }

   record Art(float u0, float v0, float u1, float v1, int colour) {
   }

   private static final class AtlasTexture extends AbstractTexture {
      AtlasTexture() {
         TextureUtil.prepareImage(this.m_117963_(), 4, 1024, 1024);
      }

      @Override
      public void m_6704_(ResourceManager manager) {
      }
   }

   private record Entry(int slot, CoverArt.Art art) {
   }
}
