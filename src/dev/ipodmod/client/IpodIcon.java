package dev.ipodmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

final class IpodIcon {
   private static final ResourceLocation FILE = new ResourceLocation("ipodmod", "textures/item/ipod_icon_hd.png");
   private static final ResourceLocation WITH_STICKERS = new ResourceLocation("ipodmod", "textures/stickers/ipod_icon.png");

   private IpodIcon() {
   }

   static void render(PoseStack pose, MultiBufferSource buffers, boolean stickers) {
      if (stickers) {
         IpodStickers.prepare(); // it may be taken into the hand next
      }

      render(pose, buffers, stickers ? WITH_STICKERS : FILE);
   }

   static void render(PoseStack pose, MultiBufferSource buffers, ResourceLocation file) {
      Matrix4f m = pose.m_85850_().m_252922_();
      VertexConsumer vc = buffers.m_6299_(IpodRenderTypes.smooth(SmoothTexture.now(file), true));
      vertex(vc, m, 0.0F, 0.0F, 0.0F, 1.0F);
      vertex(vc, m, 1.0F, 0.0F, 1.0F, 1.0F);
      vertex(vc, m, 1.0F, 1.0F, 1.0F, 0.0F);
      vertex(vc, m, 0.0F, 1.0F, 0.0F, 0.0F);
      vertex(vc, m, 0.0F, 1.0F, 0.0F, 0.0F);
      vertex(vc, m, 1.0F, 1.0F, 1.0F, 0.0F);
      vertex(vc, m, 1.0F, 0.0F, 1.0F, 1.0F);
      vertex(vc, m, 0.0F, 0.0F, 0.0F, 1.0F);
   }

   private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float u, float v) {
      vc.m_252986_(m, x, y, 0.5F).m_6122_(255, 255, 255, 255).m_7421_(u, v).m_85969_(15728880).m_5752_();
   }
}
