package dev.ipodmod.client;

import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.blaze3d.vertex.VertexFormatElement.Type;
import com.mojang.blaze3d.vertex.VertexFormatElement.Usage;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;

abstract class IpodRenderTypes extends RenderType {
   private static final Map<ResourceLocation, RenderType> SMOOTH = new HashMap<>();
   private static final Map<ResourceLocation, RenderType> SMOOTH_MIPPED = new HashMap<>();
   private static final Map<ResourceLocation, RenderType> STICKERS = new HashMap<>();
   private static final Map<String, RenderType> LAYERS = new HashMap<>();
   private static final Map<String, RenderType> SHAPES = new HashMap<>();
   private static final Map<String, RenderType> FROSTED = new HashMap<>();
   static final VertexFormat SHAPE_FORMAT = new VertexFormat(
      ImmutableMap.<String, VertexFormatElement>builder()
         .put("Position", DefaultVertexFormat.f_85804_)
         .put("Color", DefaultVertexFormat.f_85805_)
         .put("UV0", DefaultVertexFormat.f_85806_)
         .put("UV2", DefaultVertexFormat.f_85808_)
         .put("Shape", floats4())
         .put("Params", floats4())
         .put("Clip", floats4())
         .build()
   );
   @Nullable
   static ShaderInstance shapeShader;
   private static final ShaderStateShard SHAPE_SHADER = new ShaderStateShard(() -> shapeShader);
   @Nullable
   static ShaderInstance glassShader;
   private static final ShaderStateShard GLASS_SHADER = new ShaderStateShard(() -> glassShader);

   private IpodRenderTypes(String name, VertexFormat format, Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
      super(name, format, mode, size, crumbling, sort, setup, clear);
   }

   private static VertexFormatElement floats4() {
      return new VertexFormatElement(0, Type.FLOAT, Usage.GENERIC, 4);
   }

   static boolean shapesReady() {
      return shapeShader != null;
   }

   static boolean frostedReady() {
      return glassShader != null && shapeShader != null;
   }

   static RenderType shape(String layer, ResourceLocation texture, boolean mipmap) {
      return SHAPES.computeIfAbsent(
         layer + "|" + texture + "|" + mipmap,
         k -> m_173215_(
            "ipodmod_shape_" + layer,
            SHAPE_FORMAT,
            Mode.QUADS,
            256,
            false,
            false,
            CompositeState.m_110628_()
               .m_173292_(SHAPE_SHADER)
               .m_173290_(new TextureStateShard(texture, true, mipmap))
               .m_110685_(f_110139_)
               .m_110671_(f_110152_)
               .m_110691_(false)
         )
      );
   }

   static RenderType frosted(ResourceLocation blur) {
      return frosted(blur, "");
   }

   static RenderType frosted(ResourceLocation blur, String layer) {
      return FROSTED.computeIfAbsent(
         layer + "|" + blur,
         k -> m_173215_(
            layer.isEmpty() ? "ipodmod_frosted" : "ipodmod_frosted_" + layer,
            SHAPE_FORMAT,
            Mode.QUADS,
            256,
            false,
            false,
            CompositeState.m_110628_()
               .m_173292_(GLASS_SHADER)
               .m_173290_(new TextureStateShard(blur, true, false))
               .m_110685_(f_110139_)
               .m_110671_(f_110152_)
               .m_110691_(false)
         )
      );
   }

   static RenderType layer(String name, ResourceLocation texture) {
      return LAYERS.computeIfAbsent(
         name,
         n -> m_173215_(
            "ipodmod_layer_" + n,
            DefaultVertexFormat.f_85820_,
            Mode.QUADS,
            256,
            false,
            false,
            CompositeState.m_110628_()
               .m_173292_(f_173086_)
               .m_173290_(new TextureStateShard(texture, true, false))
               .m_110685_(f_110139_)
               .m_110671_(f_110152_)
               .m_110691_(false)
         )
      );
   }

   /** Lit like the iPod it is on. */
   static RenderType sticker(ResourceLocation texture) {
      return STICKERS.computeIfAbsent(
         texture,
         t -> m_173215_(
            "ipodmod_sticker",
            DefaultVertexFormat.f_85812_,
            Mode.QUADS,
            256,
            false,
            false,
            CompositeState.m_110628_()
               .m_173292_(f_173065_)
               .m_173290_(new TextureStateShard(t, true, true))
               .m_110685_(f_110139_)
               .m_110671_(f_110152_)
               .m_110677_(f_110154_)
               .m_110669_(f_110119_)
               .m_110691_(false)
         )
      );
   }

   static RenderType smooth(ResourceLocation texture, boolean mipmap) {
      return (mipmap ? SMOOTH_MIPPED : SMOOTH)
         .computeIfAbsent(
            texture,
            t -> m_173215_(
               "ipodmod_smooth" + (mipmap ? "_mipped" : ""),
               DefaultVertexFormat.f_85820_,
               Mode.QUADS,
               256,
               false,
               true,
               CompositeState.m_110628_()
                  .m_173292_(f_173086_)
                  .m_173290_(new TextureStateShard(t, true, mipmap))
                  .m_110685_(f_110139_)
                  .m_110671_(f_110152_)
                  .m_110691_(false)
            )
         );
   }
}
