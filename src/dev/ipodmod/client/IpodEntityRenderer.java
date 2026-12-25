package dev.ipodmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ipodmod.IpodItemEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;

public class IpodEntityRenderer extends EntityRenderer<ItemEntity> {
   private static final float SCALE = 0.375F;

   public IpodEntityRenderer(Context ctx) {
      super(ctx);
      this.f_114477_ = 0.2F;
      this.f_114478_ = 0.6F;
   }

   public void m_7392_(ItemEntity e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
      IpodItemEntity ipod = e instanceof IpodItemEntity i ? i : null;
      float tilt = ipod != null ? ipod.tilt(partialTick) : 0.0F;
      float turn = ipod != null ? ipod.restYaw() : (float)(e.m_20148_().getLeastSignificantBits() & 65535L) * 360.0F / 65536.0F;
      pose.m_85836_();
      pose.m_252880_(0.0F, 0.002F + Math.abs(Mth.m_14031_(tilt * (float) (Math.PI / 180.0))) * 0.5F * 0.375F, 0.0F);
      pose.m_252781_(Axis.f_252436_.m_252977_(turn));
      pose.m_252781_(Axis.f_252529_.m_252977_(tilt));
      pose.m_85841_(0.375F, 0.375F, 0.375F);
      pose.m_252781_(Axis.f_252529_.m_252977_(-90.0F));
      pose.m_252880_(-0.5F, -0.5F, -0.4665F);
      IpodItemRenderer.get().renderStill(e.m_32055_(), pose, buffers, light);
      if (!ShaderPacks.shadows()) {
         IpodEarphones.render(pose, buffers, light);
      }

      pose.m_85849_();
      super.m_7392_(e, yaw, partialTick, pose, buffers, light);
   }

   public ResourceLocation m_5478_(ItemEntity e) {
      return TextureAtlas.f_118259_;
   }
}
