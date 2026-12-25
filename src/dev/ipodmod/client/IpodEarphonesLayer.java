package dev.ipodmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ipodmod.IpodItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class IpodEarphonesLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
   private static final Vector3f PLUG_OUT = new Vector3f(0.6853F, 1.078F, 0.498F);
   private static final Vector3f PLUG_UP = new Vector3f(0.6853F, 1.16F, 0.498F);
   private static final float CABLE_R = 0.0055F;
   private static final int CABLE_SIDES = 8;
   private static final int SPLITTER_SIDES = 16;
   private static final float Z = -0.152F;
   private static final float Z_FRONT = -0.156F;
   private static final float[][] HEAD_PATH = new float[][]{
      {0.281F, -0.198F, -0.02F}, {0.286F, -0.12F, -0.06F}, {0.286F, -0.04F, -0.11F}, {0.262F, 0.022F, -0.16F}
   };
   private static final float[][] NEAR = new float[][]{
      {0.186F, 0.125F, -0.152F},
      {0.111F, 0.227F, -0.152F},
      {0.035F, 0.33F, -0.152F},
      {0.032F, 0.4F, -0.152F},
      {0.057F, 0.455F, -0.152F},
      {0.081F, 0.49F, -0.152F}
   };
   private static final float[][] FAR = new float[][]{
      {-0.166F, 0.125F, -0.152F},
      {-0.071F, 0.227F, -0.152F},
      {0.025F, 0.33F, -0.156F},
      {0.022F, 0.4F, -0.156F},
      {0.047F, 0.455F, -0.156F},
      {0.071F, 0.49F, -0.156F}
   };
   private static final float SPLIT_X = 0.1F;
   private static final float SPLIT_Y = 0.505F;
   private static final float SPLIT_Z = -0.154F;
   private static final float SPLIT_LEN = 0.054F;
   private static final float SPLITTER_R = 0.011F;
   private static final float[][] SPLITTER = new float[][]{
      {0.0F, 0.0F}, {0.0F, 0.006F}, {0.004F, 0.0095F}, {0.01F, 0.011F}, {0.044F, 0.011F}, {0.05F, 0.0095F}, {0.054F, 0.006F}, {0.054F, 0.0F}
   };
   /** The same for the distance, where it is only a few pixels long. */
   private static final float[][] SPLITTER_FAR = new float[][]{{0.0F, 0.0F}, {0.002F, 0.0103F}, {0.052F, 0.0103F}, {0.054F, 0.0F}};
   private static final IpodEarphones.Quads QUADS = new IpodEarphones.Quads();

   IpodEarphonesLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
      super(parent);
   }

   public void m_6494_(
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      AbstractClientPlayer player,
      float limbSwing,
      float limbSwingAmount,
      float partialTick,
      float ageInTicks,
      float netHeadYaw,
      float headPitch
   ) {
      if (!player.m_20145_() && !ShaderPacks.shadows()) {
         HumanoidArm arm = player.m_5737_();
         ItemStack stack = player.m_21205_();
         if (!(stack.m_41720_() instanceof IpodItem)) {
            stack = player.m_21206_();
            arm = arm.m_20828_();
         }

         if (stack.m_41720_() instanceof IpodItem) {
            // the player's own look (F5, inventory) always has everything; others as much as can be seen of them
            float size = player == Minecraft.m_91087_().f_91074_ ? IpodDetail.FULL : IpodDetail.size(pose);
            IpodEarphones.Quads quads = QUADS;
            quads.clear();
            if (!IpodDetail.seen(2.0F * CABLE_R * size)) {
               this.buds(pose, quads);
               IpodEarphones.emit(pose.m_85850_(), IpodCrowd.buffers(buffers).m_6299_(RenderType.m_110446_(IpodDisplay.white())), quads, light);
               return;
            }

            int sides = IpodDetail.sides(2.0F * CABLE_R * size, CABLE_SIDES);
            float radius = CABLE_R * IpodDetail.widen(sides, CABLE_SIDES);
            boolean left = arm == HumanoidArm.LEFT;
            PlayerModel<AbstractClientPlayer> model = this.m_117386_();
            Matrix4f toBase = new Matrix4f(pose.m_85850_().m_252922_()).invert();
            pose.m_85836_();
            model.m_6002_(arm, pose);
            pose.m_252781_(Axis.f_252529_.m_252977_(-90.0F));
            pose.m_252781_(Axis.f_252436_.m_252977_(180.0F));
            pose.m_252880_((left ? -1 : 1) / 16.0F, 0.125F, -0.625F);
            BakedModel baked = Minecraft.m_91087_().m_91291_().m_174264_(stack, player.m_9236_(), player, player.m_19879_());
            baked.applyTransform(left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, pose, left);
            pose.m_252880_(-0.5F, -0.5F, -0.5F);
            Matrix4f hand = relative(pose, toBase);
            pose.m_85849_();
            Vector3f plug = hand.transformPosition(new Vector3f(PLUG_OUT));
            Vector3f plugUp = hand.transformPosition(new Vector3f(PLUG_UP));
            Matrix4f body = part(pose, model.f_102810_, toBase);
            Matrix4f head = part(pose, model.f_102808_, toBase);
            float n = plug.x < 0.0F ? -1.0F : 1.0F;
            Vector3f splitTop = new Vector3f(n * 0.1F, 0.505F, -0.154F);
            Vector3f axis = new Vector3f(n * 0.74F, 0.67F, 0.0F).normalize();
            Matrix4f bodyInv = new Matrix4f(body).invert();
            bud(-1.0F, head, quads);
            bud(1.0F, head, quads);

            for (float s = -1.0F; s <= 1.0F; s += 2.0F) {
               List<Vector3f> cable = new ArrayList<>();

               for (int i = 0; i < HEAD_PATH.length; i++) {
                  float[] h = HEAD_PATH[i];
                  Vector3f p = head.transformPosition(new Vector3f(s * h[0], h[1], h[2]));
                  cable.add(i == 0 ? p : clear(p, body, bodyInv));
               }

               if (s != n) {
                  remote(cable.get(1), cable.get(2), quads);
               }

               for (float[] p : s == n ? NEAR : FAR) {
                  cable.add(body.transformPosition(new Vector3f(n * p[0], p[1], p[2])));
               }

               float apart = s == n ? 0.003F : -0.003F;
               cable.add(body.transformPosition(new Vector3f(axis).mul(0.008F).add(splitTop).add(n * apart, 0.0F, 0.0F)));
               IpodEarphones.tube(cable, radius, -855310, sides, size, quads);
            }

            int from = quads.length;
            int round = IpodDetail.sides(2.0F * SPLITTER_R * size, SPLITTER_SIDES);
            IpodEarphones.lathe(splitTop, axis, round <= 6 ? SPLITTER_FAR : SPLITTER, -1381652, -1, round, quads);
            quads.place(from, body);
            Vector3f bottom = body.transformPosition(new Vector3f(axis).mul(0.054F).add(splitTop));
            Vector3f out = body.transformPosition(new Vector3f(axis).mul(0.068F).add(splitTop));
            Vector3f in = body.transformPosition(new Vector3f(axis).mul(0.046F).add(splitTop));
            Vector3f up = new Vector3f(plugUp).sub(plug).normalize();
            Vector3f toward = new Vector3f(bottom.x - plug.x, 0.0F, bottom.z - plug.z);
            if (toward.lengthSquared() < 1.0E-6F) {
               toward.set(-n, 0.0F, 0.0F);
            } else {
               toward.normalize();
            }

            Vector3f a = new Vector3f(up).mul(0.03F).add(plug);
            Vector3f top = new Vector3f(toward).mul(0.04F).add(a).add(0.0F, -0.025F, 0.0F);
            Vector3f over = new Vector3f(toward).mul(0.08F).add(a).add(0.0F, -0.018F, 0.0F);
            Vector3f low = new Vector3f(plug).lerp(bottom, 0.85F);
            low.y = Math.max(plug.y, bottom.y) + 0.022F;
            Vector3f mid = new Vector3f(over).lerp(low, 0.5F).add(0.0F, 0.012F, 0.0F);
            IpodEarphones.tube(List.of(plug, a, top, over, mid, low, out, in), radius, -855310, sides, size, quads);
            IpodEarphones.emit(pose.m_85850_(), IpodCrowd.buffers(buffers).m_6299_(RenderType.m_110446_(IpodDisplay.white())), quads, light);
         }
      }
   }

   /** Only what is in the ears: the cables are too thin to be seen from here. */
   private void buds(PoseStack pose, IpodEarphones.Quads quads) {
      Matrix4f toBase = new Matrix4f(pose.m_85850_().m_252922_()).invert();
      Matrix4f head = part(pose, this.m_117386_().f_102808_, toBase);
      bud(-1.0F, head, quads);
      bud(1.0F, head, quads);
   }

   private static void bud(float s, Matrix4f head, IpodEarphones.Quads quads) {
      int from = quads.length;
      IpodEarphones.box(
         new Vector3f(s * 0.2775F, -0.212F, -0.015F),
         new Vector3f(0.0225F, 0.0F, 0.0F),
         new Vector3f(0.0F, 0.02F, 0.0F),
         new Vector3f(0.0F, 0.0F, 0.02F),
         -526344,
         quads
      );
      quads.place(from, head);
   }

   private static Vector3f clear(Vector3f p, Matrix4f body, Matrix4f bodyInv) {
      Vector3f q = bodyInv.transformPosition(new Vector3f(p));
      if (Math.abs(q.x) < 0.52F && q.y > -0.022F && q.y < 0.77F && Math.abs(q.z) < 0.147F) {
         q.z = -0.152F;
         return body.transformPosition(q);
      } else {
         return p;
      }
   }

   private static void remote(Vector3f a, Vector3f b, IpodEarphones.Quads quads) {
      Vector3f dir = new Vector3f(b).sub(a);
      if (dir.lengthSquared() < 1.0E-8F) {
         dir.set(0.0F, 1.0F, 0.0F);
      }

      dir.normalize();
      Vector3f side = new Vector3f(dir).cross(0.0F, 0.0F, 1.0F);
      if (side.lengthSquared() < 1.0E-6F) {
         side.set(1.0F, 0.0F, 0.0F);
      }

      side.normalize();
      Vector3f depth = new Vector3f(side).cross(dir).normalize();
      Vector3f c = new Vector3f(a).add(b).mul(0.5F);
      IpodEarphones.box(c, side.mul(0.009F), dir.mul(0.027F), depth.mul(0.0085F), -526344, quads);
   }

   private static Matrix4f part(PoseStack pose, ModelPart part, Matrix4f toBase) {
      pose.m_85836_();
      part.m_104299_(pose);
      Matrix4f m = relative(pose, toBase);
      pose.m_85849_();
      return m;
   }

   private static Matrix4f relative(PoseStack pose, Matrix4f toBase) {
      return new Matrix4f(toBase).mul(pose.m_85850_().m_252922_());
   }
}
