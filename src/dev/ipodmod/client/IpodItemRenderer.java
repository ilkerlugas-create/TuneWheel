package dev.ipodmod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.ipodmod.IpodItem;
import dev.ipodmod.StickerItem;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class IpodItemRenderer extends BlockEntityWithoutLevelRenderer {
   public static final ResourceLocation MODEL_BODY = new ResourceLocation("ipodmod", "item/ipod_body");
   public static final ResourceLocation MODEL_WHEEL = new ResourceLocation("ipodmod", "item/ipod_wheel");
   public static final ResourceLocation MODEL_CENTER = new ResourceLocation("ipodmod", "item/ipod_center");
   private static final ResourceLocation MENU_LABEL = new ResourceLocation("ipodmod", "textures/item/ipod_menu_label.png");
   public static final ResourceLocation MODEL_ICON = new ResourceLocation("ipodmod", "item/ipod_icon");
   private static final int FULL_BRIGHT = 15728880;
   private static final float GLASS_W = 160.0F;
   private static final float GLASS_H = 117.13209F;
   private static final float FRAME_SIDE = 6.0F;
   private static final float FRAME_TOP = 4.5F;
   private static final float FRAME_BOTTOM = 5.0F;
   private static final float FRAME_RADIUS = 4.5F;
   private static final IpodItemRenderer.Frame FRAME = frame(16);
   private static final IpodItemRenderer.Frame FRAME_MIDDLE = frame(4);
   private static final IpodItemRenderer.Frame FRAME_FAR = frame(2);
   private static final int FRAME_OUTER = -14737629;
   static final int FRAME_INNER = -13684939;
   private static final float FRAME_FEATHER = 0.35F;
   private static final float FRAME_OVERLAP = 0.2F;
   private static final float FRAME_Z = -0.61F;
   private static final float CANVAS_W = 148.0F;
   private static final float CANVAS_H = 107.63209F;
   private static final float[] NEAR = new float[]{-0.361F, 0.361F, -0.08F, -8.0F, -8.0F, 3.0F, 1.034F};
   /**
    * How the iPod is taken out: the arm hangs down, swings up from the elbow in a bow to the outside, and the wrist turns the
    * iPod on the way, so that first its back is seen and then its screen. How far the arm hangs down at first (180 would be
    * straight down), how long it is from the elbow to the iPod, where to it swings out (to the side and away from the player),
    * how far the wrist is turned at first, and between which angles of the arm it turns.
    */
   private static final float ARM_DOWN = 130.0F;
   private static final float FOREARM = 1.2F;
   private static final float OUT_X = 0.755F;
   private static final float OUT_Z = -0.656F;
   private static final float WRIST = 172.0F;
   private static final float WRIST_FROM = 96.0F;
   private static final float WRIST_TO = 24.0F;
   /** While the iPod is being taken out: how it is turned as usual and now, and how far it is from its place; for the arm. */
   private static final Quaternionf HELD = new Quaternionf();
   private static final Quaternionf TURNED = new Quaternionf();
   private static final Vector3f MOVED = new Vector3f();
   private static boolean raising;
   private static final float ARM_SCALE = 0.9F;
   private static final float THUMB_HOVER = 0.12F;
   private static final float THUMB_TOUCH = 0.1F;
   private static final float CENTER_TRAVEL = 0.006F;
   private static final float CENTER_SHRINK = 0.025F;
   private static final float CENTER_SHADE = 0.16F;
   private static final float WELL_R = 0.092F;
   private static final float WELL_Z = 0.5225F;
   private static final float[][] WELL = circle(96, 0.4995F, 0.3F, 0.092F);
   private static final int WELL_COLOR = -12171701;
   @Nullable
   private static IpodItemRenderer instance;
   private static final int ICON_COLOR = -7895161;
   /** How high the signs on the wheel are. */
   private static final float ICON_SIZE = 9.8F * 0.00245F;
   static final float BACK_Z = 0.4665F;

   public static IpodItemRenderer get() {
      if (instance == null) {
         instance = new IpodItemRenderer();
      }

      return instance;
   }

   private IpodItemRenderer() {
      super(Minecraft.m_91087_().m_167982_(), Minecraft.m_91087_().m_167973_());
   }

   @Override
   public void m_108829_(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
      Minecraft mc = Minecraft.m_91087_();
      if (stack.m_41720_() instanceof StickerItem) {
         IpodStickers.drawItem(pose, buffers, ctx == ItemDisplayContext.GUI, light, overlay);
      } else if (ctx == ItemDisplayContext.GUI) {
         IpodIcon.render(pose, buffers, IpodItem.hasStickers(stack));
      } else if (ctx == ItemDisplayContext.GROUND) {
         renderModel(mc.m_91291_(), mc.m_91304_().getModel(MODEL_ICON), stack, pose, buffers, light, overlay);
      } else {
         UUID id = Ipods.idOf(stack);
         UUID before = Ipods.view(inHandOutside(ctx) && !Ipods.known(id) ? Ipods.STRANGER : id);

         try {
            this.renderHeld(mc, stack, ctx, pose, buffers, light, overlay);
         } finally {
            Ipods.view(before);
         }
      }
   }

   private void renderHeld(Minecraft mc, ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
      boolean firstPerson = ctx.m_269069_();
      boolean outsideHand = inHandOutside(ctx);
      float pt = mc.m_91296_();
      MultiBufferSource out = buffers;
      MultiBufferSource supersampled = firstPerson && !ShaderPacks.active() ? Supersampler.begin() : null;
      if (supersampled != null) {
         out = supersampled;
      } else if (Ipods.viewing().equals(Ipods.STRANGER)) {
         out = IpodCrowd.buffers(buffers); // (only these: the layers of a screen that is drawn live must stay in order)
      }

      pose.m_85836_();
      if (firstPerson) {
         applyHoldPose(mc, stack, pose, ctx, pt);
      }

      IpodModelCache.place(firstPerson ? 0 : (outsideHand ? 1 : 2));
      renderPart(mc, MODEL_BODY, stack, pose, out, light, overlay, IpodModelFit.BODY_SQUEEZE);
      renderPart(mc, MODEL_WHEEL, stack, pose, out, light, overlay, 1.0F);
      renderCenter(mc, stack, pose, out, light, overlay);
      if (ShaderPacks.shadows()) {
         pose.m_85849_();
         return;
      }

      VertexConsumer cable = out.m_6299_(RenderType.m_110446_(white()));
      float size = IpodDetail.FULL;
      if (outsideHand) {
         // the cable is drawn by IpodEarphonesLayer; what others hold only gets as fine as it can be seen
         size = own(stack) ? IpodDetail.FULL : IpodDetail.size(pose);
         IpodCable.renderPlug(pose, cable, light, overlay, size);
      } else {
         IpodCable.renderPlug(pose, cable, light, overlay);
         IpodCable.render(pose, cable, light, overlay, pt, firstPerson);
      }

      if (IpodItem.hasStickers(stack)) {
         IpodStickers.draw(pose, out, light, overlay, size);
      }

      if (IpodDetail.seen(ICON_SIZE * size)) {
         this.drawWheelIcons(pose, out, light);
      }

      this.drawScreen(pose, out, supersampled != null, true, size);
      if (firstPerson) {
         renderHand(mc, ctx, pose, out, light, pt);
      }

      pose.m_85849_();
      if (supersampled != null) {
         Supersampler.end();
      }
   }

   private static void renderPart(
      Minecraft mc, ResourceLocation part, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay, float squeezeX
   ) {
      if (!IpodModelCache.draw(mc, part, squeezeX, stack, pose, light, overlay)) {
         pose.m_85836_();
         partTransform(pose, squeezeX);
         renderModel(mc.m_91291_(), mc.m_91304_().getModel(part), stack, pose, buffers, light, overlay);
         pose.m_85849_();
      }
   }

   private static void renderCenter(Minecraft mc, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
      // only the iPod in the player's own hand is being pressed, not the ones other players hold
      float k = own(stack) ? IpodAnim.centerPress() : 0.0F;
      if (k <= 0.0F) {
         renderPart(mc, MODEL_CENTER, stack, pose, buffers, light, overlay, 1.0F);
      } else {
         drawWell(pose, buffers, light, overlay);
         pose.m_85836_();
         float s = 1.0F - 0.025F * k;
         pose.m_252880_(0.4995F, 0.3F, 0.5312F - 0.006F * k);
         pose.m_85841_(s, s, s);
         pose.m_252880_(-0.4995F, -0.3F, -0.5312F);
         float shade = 1.0F - 0.16F * k;
         RenderSystem.setShaderColor(shade, shade, shade, 1.0F);

         try {
            renderPart(mc, MODEL_CENTER, stack, pose, buffers, light, overlay, 1.0F);
         } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
         }

         pose.m_85849_();
      }
   }

   /** Somebody's hand, seen from outside. */
   private static boolean inHandOutside(ItemDisplayContext ctx) {
      return ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
   }

   private static boolean own(ItemStack stack) {
      return Ipods.idOf(stack).equals(Ipods.idOf(IpodControls.heldIpod()));
   }

   private static float[][] circle(int points, float x, float y, float r) {
      float[][] c = new float[points][];

      for (int i = 0; i < points; i++) {
         double a = (Math.PI * 2) * i / points;
         c[i] = new float[]{x + r * (float)Math.cos(a), y + r * (float)Math.sin(a)};
      }

      return c;
   }

   private static void drawWell(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
      VertexConsumer vc = buffers.m_6299_(RenderType.m_110458_(white()));
      Matrix4f m = pose.m_85850_().m_252922_();
      Matrix3f n = pose.m_85850_().m_252943_();
      int seg = WELL.length;

      for (int i = 0; i < seg; i += 2) {
         float[] b = WELL[i + 1];
         float[] d = WELL[(i + 2) % seg];
         wellVertex(vc, m, n, 0.4995F, 0.3F, light, overlay);
         wellVertex(vc, m, n, WELL[i][0], WELL[i][1], light, overlay);
         wellVertex(vc, m, n, b[0], b[1], light, overlay);
         wellVertex(vc, m, n, d[0], d[1], light, overlay);
      }
   }

   private static void wellVertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, int light, int overlay) {
      vc.m_252986_(m, x, y, 0.5225F).m_6122_(70, 70, 75, 255).m_7421_(0.5F, 0.5F).m_86008_(overlay).m_85969_(light).m_252939_(n, 0.0F, 0.0F, 1.0F).m_5752_();
   }

   static void partTransform(PoseStack pose, float squeezeX) {
      pose.m_252880_(0.5F, 0.0F, 0.0F);
      if (squeezeX != 1.0F) {
         pose.m_85841_(squeezeX, 1.0F, 1.0F);
      }

      pose.m_252880_(-0.5F, 0.0F, 0.0F);
      pose.m_252880_(0.5504F, -0.09443F, -0.0508F);
      pose.m_85841_(0.85286F, 0.85286F, 0.85286F);
      pose.m_252781_(Axis.f_252403_.m_252977_(0.0F));
      pose.m_252781_(Axis.f_252436_.m_252977_(-90.0F));
      pose.m_252781_(Axis.f_252529_.m_252977_(0.0F));
   }

   private static void renderModel(ItemRenderer ir, BakedModel model, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
      for (BakedModel pass : model.getRenderPasses(stack, true)) {
         for (RenderType type : pass.getRenderTypes(stack, true)) {
            ir.m_115189_(pass, stack, light, overlay, pose, buffers.m_6299_(type));
         }
      }
   }

   private static void applyHoldPose(Minecraft mc, ItemStack stack, PoseStack pose, ItemDisplayContext ctx, float pt) {
      boolean right = ctx == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
      ItemStack inHand = ItemStack.f_41583_;
      if (mc.f_91074_ != null) {
         HumanoidArm arm = right ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
         inHand = arm == mc.f_91074_.m_5737_() ? mc.f_91074_.m_21205_() : mc.f_91074_.m_21206_();
      }

      UUID id = Ipods.idOf(stack);
      boolean away = !(inHand.m_41720_() instanceof IpodItem) || !Ipods.idOf(inHand).equals(id);
      if (!away) {
         IpodAnim.shown(right, id);
      }

      float side = right ? 1.0F : -1.0F;
      float down = ARM_DOWN * (1.0F - IpodAnim.raised(pt));
      float cos = Mth.m_14089_(down * (float)(Math.PI / 180.0));
      float sin = Mth.m_14031_(down * (float)(Math.PI / 180.0));
      float turned = Mth.m_14036_((WRIST_FROM - down) / (WRIST_FROM - WRIST_TO), 0.0F, 1.0F);
      float wrist = -WRIST * side * (1.0F - turned * turned * (3.0F - 2.0F * turned));
      float v = IpodAnim.vanillaEquip(right);
      float undoVanilla = away ? 0.6F * v - 1.6F * v * v : 0.6F * v;
      float leave = away ? -0.15F * v * v : 0.0F;
      pose.m_252880_(0.5F, 0.5F, 0.5F);
      MOVED.set(FOREARM * sin * OUT_X * side, FOREARM * (cos - 1.0F), FOREARM * sin * OUT_Z);
      pose.m_252880_(NEAR[0] * side + MOVED.x, NEAR[1] + MOVED.y + undoVanilla, NEAR[2] + MOVED.z + leave);
      Quaternionf held = Axis.f_252436_.m_252977_(NEAR[4] * side).mul(Axis.f_252529_.m_252977_(NEAR[3])).mul(Axis.f_252403_.m_252977_(NEAR[5] * side));
      raising = down > 0.0F;
      if (raising) {
         Quaternionf swing = new Quaternionf().rotationAxis(down * (float)(Math.PI / 180.0), OUT_Z, 0.0F, -OUT_X * side).mul(Axis.f_252436_.m_252977_(wrist));
         pose.m_252781_(swing);
         // the cable goes on hanging down, however the iPod is turned
         IpodCable.hang(new Quaternionf(held).conjugate().mul(swing.conjugate(new Quaternionf())).mul(held));
         HELD.set(held);
         swing.mul(held, TURNED);
      } else {
         IpodCable.hang(null);
      }

      pose.m_252781_(held);
      pose.m_85841_(NEAR[6], NEAR[6], NEAR[6]);
      pose.m_252880_(-0.5F, -0.5F, -0.5F);
   }

   private static void renderHand(Minecraft mc, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, float pt) {
      AbstractClientPlayer player = mc.f_91074_;
      if (player != null && !player.m_20145_()) {
         if (mc.m_91290_().m_114382_(player) instanceof PlayerRenderer renderer) {
            boolean right = ctx == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            float ang = (float)Math.toRadians(IpodAnim.thumbAngle(pt));
            float ring = IpodAnim.thumbRing(pt) * 0.245F;
            float tx = 0.4995F + Mth.m_14089_(ang) * ring;
            float ty = 0.3F + Mth.m_14031_(ang) * ring;
            float onCentre = Mth.m_14036_(1.0F - IpodAnim.thumbRing(pt) / 0.35F, 0.0F, 1.0F);
            float tz = 0.5312F + Mth.m_14179_(IpodAnim.press(pt), 0.12F, 0.1F) - 0.006F * IpodAnim.centerPress() * onCentre;
            Vector3f dir = new Vector3f((right ? 0.42F : -0.42F) + (tx - 0.5F) * 0.6F, -0.78F, 0.46F).normalize();
            if (raising) {
               // the elbow stays where it is, and the arm always comes from there, but never through the iPod
               dir.rotate(HELD).mul(FOREARM).sub(MOVED).rotate(TURNED.conjugate(new Quaternionf())).normalize();
               dir.z = Math.max(dir.z, 0.12F);
               dir.normalize();
            }

            pose.m_85836_();
            pose.m_252880_(tx, ty, tz);
            pose.m_252781_(new Quaternionf().rotationTo(0.0F, -1.0F, 0.0F, dir.x, dir.y, dir.z));
            pose.m_85841_(0.9F, 0.9F, 0.9F);
            pose.m_252880_(right ? 0.375F : -0.375F, -0.75F, 0.0F);
            MultiBufferSource armBuffers = SkinArms.clear(player, buffers);
            Supersampler.sampleShaded(() -> {
               if (right) {
                  renderer.m_117770_(pose, armBuffers, light, player);
               } else {
                  renderer.m_117813_(pose, armBuffers, light, player);
               }
            });
            pose.m_85849_();
         }
      }
   }

   private void drawWheelIcons(PoseStack pose, MultiBufferSource buffers, int light) {
      pose.m_85836_();
      float s = 0.00245F;
      pose.m_252880_(0.4995F, 0.3F, 0.5327F);
      pose.m_85841_(s, -s, s);
      Matrix4f m = pose.m_85850_().m_252922_();
      VertexConsumer vc = buffers.m_6299_(RenderType.m_110497_(white()));
      float h = 4.9F;
      float rx = 63.0F;
      float ry = 1.5F;
      tri(m, vc, light, rx - 9.0F, ry - h, rx - 9.0F, ry + h, rx - 2.0F, ry);
      tri(m, vc, light, rx - 2.0F, ry - h, rx - 2.0F, ry + h, rx + 5.0F, ry);
      rect(m, vc, light, rx + 5.5F, ry - h, rx + 8.0F, ry + h);
      float lx = -62.7F;
      rect(m, vc, light, lx - 8.0F, ry - h, lx - 5.5F, ry + h);
      tri(m, vc, light, lx + 2.0F, ry - h, lx + 2.0F, ry + h, lx - 5.0F, ry);
      tri(m, vc, light, lx + 9.0F, ry - h, lx + 9.0F, ry + h, lx + 2.0F, ry);
      float by = 63.0F;
      tri(m, vc, light, -9.4F, by - h, -9.4F, by + h, -0.4F, by);
      rect(m, vc, light, 2.1F, by - h, 5.1F, by + h);
      rect(m, vc, light, 7.6F, by - h, 10.6F, by + h);
      float mw = 39.0F;
      float mh = mw / 4.0F;
      float my = -60.7F;
      VertexConsumer menu = buffers.m_6299_(RenderType.m_110497_(MENU_LABEL));
      texVertex(m, menu, light, -mw / 2.0F, my + mh / 2.0F, 0.0F, 1.0F);
      texVertex(m, menu, light, mw / 2.0F, my + mh / 2.0F, 1.0F, 1.0F);
      texVertex(m, menu, light, mw / 2.0F, my - mh / 2.0F, 1.0F, 0.0F);
      texVertex(m, menu, light, -mw / 2.0F, my - mh / 2.0F, 0.0F, 0.0F);
      pose.m_85849_();
   }

   private static void rect(Matrix4f m, VertexConsumer vc, int light, float x0, float y0, float x1, float y1) {
      iconVertex(m, vc, light, x0, y1);
      iconVertex(m, vc, light, x1, y1);
      iconVertex(m, vc, light, x1, y0);
      iconVertex(m, vc, light, x0, y0);
   }

   private static void tri(Matrix4f m, VertexConsumer vc, int light, float ax, float ay, float bx, float by, float cx, float cy) {
      float cross = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
      if (cross > 0.0F) {
         float tx = bx;
         float ty = by;
         bx = cx;
         by = cy;
         cx = tx;
         cy = ty;
      }

      iconVertex(m, vc, light, ax, ay);
      iconVertex(m, vc, light, bx, by);
      iconVertex(m, vc, light, cx, cy);
      iconVertex(m, vc, light, cx, cy);
   }

   private static void texVertex(Matrix4f m, VertexConsumer vc, int light, float x, float y, float u, float v) {
      vc.m_252986_(m, x, y, 0.0F).m_6122_(135, 135, 135, 255).m_7421_(u, v).m_85969_(light).m_5752_();
   }

   private static void iconVertex(Matrix4f m, VertexConsumer vc, int light, float x, float y) {
      vc.m_252986_(m, x, y, 0.0F).m_6122_(135, 135, 135, 255).m_7421_(0.5F, 0.5F).m_85969_(light).m_5752_();
   }

   private void drawScreen(PoseStack pose, MultiBufferSource buffers, boolean softEdge, boolean live, float size) {
      pose.m_85836_();
      float w = 0.53F;
      float s = w / 160.0F;
      pose.m_252880_(0.235F, 0.95F, 0.5325F);
      pose.m_85841_(s, -s, s);
      drawFrame(pose.m_85850_().m_252922_(), buffers, softEdge, size < 87.0F ? FRAME_FAR : (size < 345.0F ? FRAME_MIDDLE : FRAME));
      pose.m_252880_(6.0F, 4.5F, 0.0F);
      Matrix4f m = pose.m_85850_().m_252922_();
      ResourceLocation picture = null;
      if (live && ScreenTexture.needed()) {
         picture = ScreenTexture.current();
         live = !ShaderPacks.active(); // (in the first frame, before there is a picture; with a shader pack it is dark then)
      }

      if (picture != null) {
         VertexConsumer vc = buffers.m_6299_(RenderType.m_110497_(picture));
         screenVertex(m, vc, 0.0F, 107.63209F, 0.0F, 0.0F);
         screenVertex(m, vc, 148.0F, 107.63209F, 1.0F, 0.0F);
         screenVertex(m, vc, 148.0F, 0.0F, 1.0F, 1.0F);
         screenVertex(m, vc, 0.0F, 0.0F, 0.0F, 1.0F);
      } else if (live) {
         IpodDisplay.draw(m, buffers, 148.0F, 107.63209F);
      } else {
         IpodDisplay.drawOff(m, buffers, 148.0F, 107.63209F);
      }

      pose.m_85849_();
   }

   private static void screenVertex(Matrix4f m, VertexConsumer vc, float x, float y, float u, float v) {
      vc.m_252986_(m, x, y, 0.0F).m_6122_(255, 255, 255, 255).m_7421_(u, v).m_85969_(15728880).m_5752_();
   }

   public void renderStill(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
      Minecraft mc = Minecraft.m_91087_();
      int overlay = OverlayTexture.f_118083_;
      IpodModelCache.place(2);
      renderPart(mc, MODEL_BODY, stack, pose, buffers, light, overlay, IpodModelFit.BODY_SQUEEZE);
      renderPart(mc, MODEL_WHEEL, stack, pose, buffers, light, overlay, 1.0F);
      renderPart(mc, MODEL_CENTER, stack, pose, buffers, light, overlay, 1.0F);
      if (!ShaderPacks.shadows()) {
         if (IpodItem.hasStickers(stack)) {
            IpodStickers.draw(pose, buffers, light, overlay, IpodDetail.FULL);
         }

         this.drawWheelIcons(pose, buffers, light);
         this.drawScreen(pose, buffers, false, false, IpodDetail.FULL);
      }
   }

   private static ResourceLocation white() {
      return IpodDisplay.white();
   }

   /** The corners of the frame around the screen are round, made of so many pieces each. */
   private static IpodItemRenderer.Frame frame(int steps) {
      float W = 160.0F;
      float H = 117.13209F;
      float R = 4.5F;
      float d = 0.2F;
      float[][] centre = new float[][]{{R, R}, {W - R, R}, {W - R, H - R}, {R, H - R}};
      float[][] inner = new float[][]{{6.0F + d, 4.5F + d}, {W - 6.0F - d, 4.5F + d}, {W - 6.0F - d, H - 5.0F - d}, {6.0F + d, H - 5.0F - d}};
      int per = steps + 1;
      int n = 4 * per;
      IpodItemRenderer.Frame f = new IpodItemRenderer.Frame(new float[n], new float[n], new float[n], new float[n], new float[n], new float[n]);

      for (int c = 0; c < 4; c++) {
         for (int i = 0; i < per; i++) {
            double a = Math.PI * (1.0 + 0.5 * c) + (Math.PI / 2) * i / steps;
            int k = c * per + i;
            f.nx[k] = (float)Math.cos(a);
            f.ny[k] = (float)Math.sin(a);
            f.ox[k] = centre[c][0] + R * f.nx[k];
            f.oy[k] = centre[c][1] + R * f.ny[k];
            f.ix[k] = inner[c][0];
            f.iy[k] = inner[c][1];
         }
      }

      return f;
   }

   private record Frame(float[] ox, float[] oy, float[] nx, float[] ny, float[] ix, float[] iy) {
   }

   private static void drawFrame(Matrix4f m, MultiBufferSource buffers, boolean softEdge, IpodItemRenderer.Frame frame) {
      VertexConsumer vc = buffers.m_6299_(RenderType.m_110497_(white()));
      float z = -0.61F;
      float[] ox = frame.ox;
      float[] oy = frame.oy;
      float[] nx = frame.nx;
      float[] ny = frame.ny;
      float[] ix = frame.ix;
      float[] iy = frame.iy;
      int n = ox.length;
      int edge = 2039587;

      for (int i = 0; i < n; i++) {
         int j = (i + 1) % n;
         ringQuad(m, vc, z, ox[i], oy[i], -14737629, ox[j], oy[j], -14737629, ix[j], iy[j], -13684939, ix[i], iy[i], -13684939);
         if (softEdge) {
            float f = 0.35F;
            ringQuad(
               m,
               vc,
               z,
               ox[i] + nx[i] * f,
               oy[i] + ny[i] * f,
               edge,
               ox[j] + nx[j] * f,
               oy[j] + ny[j] * f,
               edge,
               ox[j],
               oy[j],
               -14737629,
               ox[i],
               oy[i],
               -14737629
            );
         }
      }
   }

   private static void ringQuad(
      Matrix4f m, VertexConsumer vc, float z, float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3
   ) {
      float area = x0 * y1 - x1 * y0 + (x1 * y2 - x2 * y1) + (x2 * y3 - x3 * y2) + (x3 * y0 - x0 * y3);
      if (area > 0.0F) {
         ringVertex(m, vc, x3, y3, z, c3);
         ringVertex(m, vc, x2, y2, z, c2);
         ringVertex(m, vc, x1, y1, z, c1);
         ringVertex(m, vc, x0, y0, z, c0);
      } else {
         ringVertex(m, vc, x0, y0, z, c0);
         ringVertex(m, vc, x1, y1, z, c1);
         ringVertex(m, vc, x2, y2, z, c2);
         ringVertex(m, vc, x3, y3, z, c3);
      }
   }

   private static void ringVertex(Matrix4f m, VertexConsumer vc, float x, float y, float z, int argb) {
      vc.m_252986_(m, x, y, z).m_6122_(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).m_7421_(0.5F, 0.5F).m_85969_(15728880).m_5752_();
   }
}
