package dev.ipodmod.client;

import dev.ipodmod.IpodItem;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class IpodAnim {
   /** How long the arm takes from hanging down to the iPod in front of the face. */
   static final float RAISE_TICKS = 18.0F;
   private static boolean wasHolding;
   private static int equipTicks;
   private static int equipTicksO;
   static final float REST_ANGLE = -8.0F;
   static final float REST_RING = 0.74F;
   private static float thumbAngle = -8.0F;
   private static float thumbAngleO = -8.0F;
   private static float thumbRing = 0.74F;
   private static float thumbRingO = 0.74F;
   private static float press;
   private static float pressO;
   private static float targetAngle = -8.0F;
   private static float targetRing = 0.74F;
   private static int holdButtonTicks;
   private static boolean pressedDown;
   private static int pressPulse;
   private static long centerPressedAt;
   @Nullable
   private static UUID shownRight;
   @Nullable
   private static UUID shownLeft;
   private static float vanillaEquipRight;
   private static float vanillaEquipLeft;

   private IpodAnim() {
   }

   static void shown(boolean right, UUID id) {
      UUID before = right ? shownRight : shownLeft;
      if (before == null || !before.equals(id) && !before.equals(Ipods.NONE) && !id.equals(Ipods.NONE)) {
         equipTicks = 0;
         equipTicksO = 0;
      }

      if (right) {
         shownRight = id;
      } else {
         shownLeft = id;
      }
   }

   public static void tick() {
      Minecraft mc = Minecraft.m_91087_();
      Player p = mc.f_91074_;
      boolean holding = p != null && (p.m_21205_().m_41720_() instanceof IpodItem || p.m_21206_().m_41720_() instanceof IpodItem);
      equipTicksO = equipTicks;
      if (holding && !wasHolding) {
         equipTicks = 0;
         equipTicksO = 0;
      } else if (holding && equipTicks < 1000) {
         equipTicks++;
      }

      wasHolding = holding;
      if (p == null || !(inArm(p, HumanoidArm.RIGHT).m_41720_() instanceof IpodItem)) {
         shownRight = null;
      }

      if (p == null || !(inArm(p, HumanoidArm.LEFT).m_41720_() instanceof IpodItem)) {
         shownLeft = null;
      }

      thumbAngleO = thumbAngle;
      thumbRingO = thumbRing;
      pressO = press;
      if (holdButtonTicks > 0 && !pressedDown) {
         holdButtonTicks--;
      }

      if (holdButtonTicks == 0 && !pressedDown) {
         targetAngle = -8.0F;
         targetRing = 0.74F;
      }

      float da = Mth.m_14177_(targetAngle - thumbAngle);
      float speed = targetRing == 0.0F ? 0.7F : 0.45F;
      thumbAngle += da * speed;
      thumbRing = thumbRing + (targetRing - thumbRing) * speed;
      boolean arrived = Math.abs(da) < 8.0F && Math.abs(targetRing - thumbRing) < 0.08F;
      float pressTarget = (pressedDown || pressPulse > 0) && arrived ? 1.0F : 0.0F;
      press = press + (pressTarget - press) * 0.6F;
      if (pressPulse > 0 && arrived) {
         pressPulse--;
      }
   }

   private static ItemStack inArm(Player p, HumanoidArm arm) {
      return arm == p.m_5737_() ? p.m_21205_() : p.m_21206_();
   }

   public static void tap(IpodAnim.Button b) {
      moveTo(b);
      pressPulse = 3;
      holdButtonTicks = 14;
      if (b == IpodAnim.Button.CENTER) {
         centerPressedAt = System.nanoTime();
      }
   }

   static float centerPress() {
      return Motion.press(centerPressedAt);
   }

   public static void hold(IpodAnim.Button b) {
      moveTo(b);
      pressedDown = true;
   }

   public static void release() {
      pressedDown = false;
      holdButtonTicks = 10;
   }

   public static void tapAt(float angleDeg) {
      targetAngle = angleDeg;
      targetRing = 0.63F;
      pressPulse = 3;
      holdButtonTicks = 14;
   }

   public static void scroll(double delta) {
      if (holdButtonTicks == 0 || targetRing < 0.5F) {
         targetAngle = thumbAngle;
         targetRing = 0.72F;
      }

      targetAngle -= (float)delta * 24.0F;
      holdButtonTicks = 16;
   }

   private static void moveTo(IpodAnim.Button b) {
      targetAngle = b == IpodAnim.Button.CENTER ? thumbAngle : b.angleDeg;
      targetRing = b == IpodAnim.Button.CENTER ? 0.0F : 0.63F;
   }

   static void setVanillaEquip(boolean rightArm, float equipProgress) {
      if (rightArm) {
         vanillaEquipRight = equipProgress;
      } else {
         vanillaEquipLeft = equipProgress;
      }
   }

   static float vanillaEquip(boolean rightArm) {
      return rightArm ? vanillaEquipRight : vanillaEquipLeft;
   }

   /** How far the arm is raised, from 0 to 1: it is already moving when it comes into view, and settles slowly in front of the face. */
   static float raised(float partialTick) {
      float x = Mth.m_14036_(Mth.m_14179_(partialTick, equipTicksO, equipTicks) / RAISE_TICKS, 0.0F, 1.0F);
      return x * (1.2F + x * (0.6F - 0.8F * x));
   }

   static float thumbAngle(float pt) {
      return thumbAngleO + Mth.m_14177_(thumbAngle - thumbAngleO) * pt;
   }

   static float thumbRing(float pt) {
      return Mth.m_14179_(pt, thumbRingO, thumbRing);
   }

   static float press(float pt) {
      return Mth.m_14179_(pt, pressO, press);
   }

   public enum Button {
      MENU(90.0F, 1.0F),
      NEXT(0.0F, 1.0F),
      PREVIOUS(180.0F, 1.0F),
      PLAY_PAUSE(270.0F, 1.0F),
      CENTER(0.0F, 0.0F);

      final float angleDeg;
      final float ring;

      Button(float angleDeg, float ring) {
         this.angleDeg = angleDeg;
         this.ring = ring;
      }
   }
}
