package dev.ipodmod.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * An iPod's screen as a picture, for when a shader pack draws the world (see ShaderPacks), and for the iPods of others, whose
 * screens are all the same (Ipods.STRANGER): it is drawn at the start of the frame, before the shader pack takes over, with
 * the same shaders as ever, and is then a single textured rectangle in the world. Only the iPods that were in view in the
 * last frames are drawn.
 */
final class ScreenTexture {
   static final float W = 148.0F;
   static final float H = 107.63209F;
   private static final int WIDTH = 1184;
   private static final int HEIGHT = 861;
   private static final long IN_VIEW = 500000000L;
   private static final long KEEP = 5000000000L;
   /** The picture for the iPods of others needn't be new more often: the background behind their menu moves 30 times a second. */
   private static final long OTHERS = 30000000L;
   private static final Map<UUID, ScreenTexture> ALL = Ipods.map();
   private static final Supersampler.Batching BUFFERS = new Supersampler.Batching();
   private static int made;
   private static boolean failed;
   private final ResourceLocation name = new ResourceLocation("ipodmod", "screen/" + made++);
   private final TextureTarget target = new TextureTarget(WIDTH, HEIGHT, true, Minecraft.f_91002_);
   private long askedAt;
   private long drawnAt;
   private boolean drawn;

   private ScreenTexture() {
      Minecraft.m_91087_().m_91097_().m_118495_(this.name, new Picture(this.target));
   }

   /** Whether the viewed iPod's screen has to come (and can come) as a picture now. */
   static boolean needed() {
      return !failed && (ShaderPacks.active() || Ipods.viewing().equals(Ipods.STRANGER));
   }

   /** The picture of the viewed iPod's screen, top row last; null as long as there is none (in the first frame). */
   @Nullable
   static ResourceLocation current() {
      ScreenTexture t = ALL.get(Ipods.viewing());
      if (t == null) {
         ALL.put(Ipods.viewing(), null); // made in drawAll: nothing may be made while the shader pack draws
         return null;
      }

      t.askedAt = System.nanoTime();
      return t.drawn ? t.name : null;
   }

   static void drawAll() {
      if (ALL.isEmpty()) {
         return;
      }

      long now = System.nanoTime();
      Iterator<ScreenTexture> i = ALL.values().iterator();
      while (i.hasNext()) {
         ScreenTexture t = i.next();
         if (t != null && now - t.askedAt > KEEP) {
            t.free();
            i.remove();
         }
      }

      if (failed || ALL.isEmpty() || Minecraft.m_91087_().f_91073_ == null) {
         return;
      }

      RenderTarget main = Minecraft.m_91087_().m_91385_();
      Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
      VertexSorting sorting = RenderSystem.getVertexSorting();
      PoseStack view = RenderSystem.getModelViewStack();
      UUID before = Ipods.viewing();
      view.m_85836_();
      view.m_166856_();
      RenderSystem.applyModelViewMatrix();
      RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0.0F, W, H, 0.0F, -50.0F, 50.0F), sorting);
      FogRenderer.m_109017_();

      try {
         for (Entry<UUID, ScreenTexture> e : ALL.entrySet()) {
            if (e.getValue() == null) {
               e.setValue(new ScreenTexture());
               e.getValue().askedAt = now;
            }

            ScreenTexture t = e.getValue();
            boolean others = e.getKey().equals(Ipods.STRANGER);
            if (now - t.askedAt < IN_VIEW && (others ? !t.drawn || now - t.drawnAt >= OTHERS : ShaderPacks.active())) {
               Ipods.view(e.getKey());
               t.draw();
               t.drawnAt = now;
            }
         }
      } catch (Throwable t) {
         failed = true;
         BUFFERS.discard();
         LogUtils.getLogger().warn("iPod: the screen can't be drawn as a picture for the shader pack, drawing it plainly", t);
      } finally {
         Ipods.view(before);
         RenderSystem.colorMask(true, true, true, true);
         RenderSystem.depthMask(true);
         main.m_83947_(true);
         view.m_85849_();
         RenderSystem.applyModelViewMatrix();
         RenderSystem.setProjectionMatrix(projection, sorting);
      }
   }

   static void forgetAll() {
      for (ScreenTexture t : ALL.values()) {
         if (t != null) {
            t.free();
         }
      }

      ALL.clear();
   }

   private void draw() {
      this.target.m_83931_(0.0F, 0.0F, 0.0F, 1.0F);
      this.target.m_83954_(Minecraft.f_91002_);
      this.target.m_83947_(true);
      IpodDisplay.draw(new Matrix4f(), BUFFERS, W, H);
      BUFFERS.endBatch();
      // what is half see-through on the screen must not make the picture see-through
      RenderSystem.colorMask(false, false, false, true);
      RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 1.0F);
      RenderSystem.clear(16384, Minecraft.f_91002_);
      RenderSystem.colorMask(true, true, true, true);
      RenderSystem.bindTexture(this.target.m_83975_());
      GL30.glGenerateMipmap(3553);
      GL11.glTexParameteri(3553, 10241, 9987);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexParameterf(3553, 34049, -0.6F); // a little sharper: small letters
      RenderSystem.bindTexture(0);
      this.drawn = true;
   }

   private void free() {
      Minecraft.m_91087_().m_91097_().m_118513_(this.name);
      this.target.m_83930_();
   }

   /** The framebuffer's colours under a name render types can use; its filters stay as they are set above. */
   private static final class Picture extends AbstractTexture {
      private final TextureTarget target;

      Picture(TextureTarget target) {
         this.target = target;
      }

      @Override
      public int m_117963_() {
         return this.target.m_83975_();
      }

      @Override
      public void m_117960_(boolean blur, boolean mipmap) {
      }

      @Override
      public void setBlurMipmap(boolean blur, boolean mipmap) {
      }

      @Override
      public void restoreLastBlurMipmap() {
      }

      @Override
      public void m_117964_() {
      }

      @Override
      public void m_6704_(ResourceManager resources) {
      }
   }
}
