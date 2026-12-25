package dev.ipodmod.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.BufferBuilder.RenderedBuffer;
import com.mojang.blaze3d.vertex.VertexBuffer.Usage;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.logging.LogUtils;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

final class IpodModelCache {
   private static final Logger LOGGER = LogUtils.getLogger();
   static boolean enabled = true;
   /** The same for a shader pack (see ShaderPacks), whose vertices also say what they belong to: kept apart by where the iPod is. */
   static boolean enabledForPacks = true;
   private static final Map<ResourceLocation, IpodModelCache.Baked> CACHE = new HashMap<>();
   private static final Map<IpodModelCache.Place, IpodModelCache.Baked> PACK_CACHE = new HashMap<>();
   private static int place;
   private static final BufferBuilder BAKE_BUILDER = new BufferBuilder(2097152);

   private IpodModelCache() {
   }

   /** Where the iPod drawn from now on is: 0 the player's own hand, 1 somebody's hand seen from outside, 2 on its own. */
   static void place(int p) {
      place = p;
   }

   static boolean draw(Minecraft mc, ResourceLocation part, float squeezeX, ItemStack stack, PoseStack pose, int light, int overlay) {
      boolean pack = ShaderPacks.active();
      if ((pack ? enabledForPacks : enabled) && overlay == OverlayTexture.f_118083_ && RenderSystem.isOnRenderThread()) {
         Matrix3f normal = pose.m_85850_().m_252943_();
         if (!isRotation(normal)) {
            return false;
         }

         try {
            BakedModel model = mc.m_91304_().getModel(part);
            if (pack) {
               drawForPack(mc, model, part, squeezeX, stack, pose, light);
               return true;
            }

            IpodModelCache.Baked baked = baked(mc, model, part, squeezeX, stack);
            Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.m_85850_().m_252922_());

            for (int i = 0; i < baked.types().size(); i++) {
               drawBuffer(baked.types().get(i), baked.buffers().get(i), modelView, normal, light);
            }

            return true;
         } catch (Throwable t) {
            LOGGER.warn("iPod: cached model drawing failed, drawing it the usual way from now on", t);
            if (pack) {
               enabledForPacks = false;
            } else {
               enabled = false;
            }

            return false;
         }
      } else {
         return false;
      }
   }

   private static IpodModelCache.Baked baked(Minecraft mc, BakedModel model, ResourceLocation part, float squeezeX, ItemStack stack) {
      IpodModelCache.Baked baked = CACHE.get(part);
      if (baked == null || baked.source() != model || baked.squeezeX() != squeezeX) {
         if (baked != null) {
            baked.close();
         }

         baked = bake(mc, model, stack, squeezeX);
         CACHE.put(part, baked);
      }

      return baked;
   }

   /** Makes the part's buffers before it is first drawn; not with a shader pack, which decides at drawing what goes into them. */
   static void prepare(Minecraft mc, ResourceLocation part, float squeezeX, ItemStack stack) {
      if (enabled && !ShaderPacks.active()) {
         try {
            baked(mc, mc.m_91304_().getModel(part), part, squeezeX, stack);
         } catch (Throwable t) {
            LOGGER.debug("iPod: {} not made ready", part, t); // (drawing it says more, and finds another way)
         }
      }
   }

   private static void drawForPack(Minecraft mc, BakedModel model, ResourceLocation part, float squeezeX, ItemStack stack, PoseStack pose, int light) {
      IpodModelCache.Place key = new IpodModelCache.Place(part, place);
      IpodModelCache.Baked baked = PACK_CACHE.get(key);
      Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.m_85850_().m_252922_());
      if (baked == null || baked.source() != model || baked.squeezeX() != squeezeX) {
         baked = rebakeForPack(mc, key, model, stack, squeezeX, baked);
      }

      for (int i = 0; i < baked.types().size(); i++) {
         RenderType type = baked.types().get(i);
         type.m_110185_();

         try {
            ShaderInstance shader = RenderSystem.getShader();
            if (shader == null) {
               throw new IllegalStateException("no shader for " + type);
            }

            // another pack has other shaders, and may want something else in the vertices
            if (baked.shaders().add(shader) && baked.shaders().size() > 1) {
               baked = rebakeForPack(mc, key, model, stack, squeezeX, baked);
            }

            drawLit(baked.buffers().get(i), modelView, light, shader);
         } finally {
            type.m_110188_();
         }
      }
   }

   private static IpodModelCache.Baked rebakeForPack(
      Minecraft mc, IpodModelCache.Place key, BakedModel model, ItemStack stack, float squeezeX, @Nullable IpodModelCache.Baked old
   ) {
      IpodModelCache.Baked baked = bake(mc, model, stack, squeezeX);
      if (old != null) {
         baked.shaders().addAll(old.shaders());
         old.close();
      }

      PACK_CACHE.put(key, baked);
      return baked;
   }

   private static void drawLit(VertexBuffer vb, Matrix4f modelView, int light, ShaderInstance shader) {
      int uv2 = uv2Attribute(vb.m_166892_()); // (the format of the buffer: a shader pack adds to the render type's)
      if (uv2 < 0) {
         throw new IllegalStateException("no light in " + vb.m_166892_());
      }

      vb.m_85921_();
      GlStateManager._disableVertexAttribArray(uv2);
      GL30.glVertexAttribI2i(uv2, light & 65535, light >>> 16 & 65535);

      try {
         vb.m_253207_(modelView, RenderSystem.getProjectionMatrix(), shader);
      } finally {
         GlStateManager._enableVertexAttribArray(uv2);
         VertexBuffer.m_85931_();
      }
   }

   private static IpodModelCache.Baked bake(Minecraft mc, BakedModel model, ItemStack stack, float squeezeX) {
      PoseStack local = new PoseStack();
      IpodItemRenderer.partTransform(local, squeezeX);
      List<RenderType> types = new ArrayList<>();
      List<VertexBuffer> buffers = new ArrayList<>();

      for (BakedModel pass : model.getRenderPasses(stack, true)) {
         for (RenderType type : pass.getRenderTypes(stack, true)) {
            if (type.m_173186_() != Mode.QUADS || uv2Attribute(type.m_110508_()) < 0) {
               throw new IllegalStateException("unexpected render type " + type);
            }

            BAKE_BUILDER.m_166779_(type.m_173186_(), type.m_110508_());
            mc.m_91291_().m_115189_(pass, stack, 15728880, OverlayTexture.f_118083_, local, BAKE_BUILDER);
            RenderedBuffer rendered = BAKE_BUILDER.m_231168_();
            if (rendered != null) {
               VertexBuffer vb = new VertexBuffer(Usage.STATIC);
               vb.m_85921_();
               vb.m_231221_(rendered);
               VertexBuffer.m_85931_();
               types.add(type);
               buffers.add(vb);
            }
         }
      }

      return new IpodModelCache.Baked(model, squeezeX, types, buffers, Collections.newSetFromMap(new WeakHashMap<>()));
   }

   private static void drawBuffer(RenderType type, VertexBuffer vb, Matrix4f modelView, Matrix3f normal, int light) {
      type.m_110185_();
      ShaderInstance shader = RenderSystem.getShader();
      if (shader != null && shader.f_173313_ != null && shader.f_173314_ != null) {
         RenderSystem.setupShaderLights(shader);
         Vector3f l0 = read(shader.f_173313_);
         Vector3f l1 = read(shader.f_173314_);
         Matrix3f toLocal = new Matrix3f(normal).transpose();
         RenderSystem.setShaderLights(toLocal.transform(new Vector3f(l0)), toLocal.transform(new Vector3f(l1)));

         try {
            drawLit(vb, modelView, light, shader);
         } finally {
            RenderSystem.setShaderLights(l0, l1);
            type.m_110188_();
         }
      } else {
         type.m_110188_();
         throw new IllegalStateException("no lit shader for " + type);
      }
   }

   private static int uv2Attribute(VertexFormat format) {
      int element = format.m_86023_().indexOf(DefaultVertexFormat.f_85808_);
      int name = format.m_166911_().indexOf("UV2");
      return element >= 0 && element == name ? element : -1;
   }

   private static Vector3f read(Uniform u) {
      FloatBuffer b = u.m_166761_();
      return new Vector3f(b.get(0), b.get(1), b.get(2));
   }

   private static boolean isRotation(Matrix3f m) {
      Vector3f a = m.getColumn(0, new Vector3f());
      Vector3f b = m.getColumn(1, new Vector3f());
      Vector3f c = m.getColumn(2, new Vector3f());
      float e = 0.001F;
      return Math.abs(a.lengthSquared() - 1.0F) < e
         && Math.abs(b.lengthSquared() - 1.0F) < e
         && Math.abs(c.lengthSquared() - 1.0F) < e
         && Math.abs(a.dot(b)) < e
         && Math.abs(a.dot(c)) < e
         && Math.abs(b.dot(c)) < e;
   }

   private record Place(ResourceLocation part, int place) {
   }

   private record Baked(BakedModel source, float squeezeX, List<RenderType> types, List<VertexBuffer> buffers, Set<ShaderInstance> shaders) {
      void close() {
         for (VertexBuffer b : this.buffers) {
            b.close();
         }
      }
   }
}
