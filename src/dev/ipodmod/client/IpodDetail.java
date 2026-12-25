package dev.ipodmod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;

/**
 * How finely the iPod in somebody else's hand has to be drawn. It goes by the size on the screen, not by the distance alone,
 * so that it stays right for every window, field of view and spyglass: a cable that is one pixel wide looks the same with
 * four sides as with eight, and one of a tenth of a pixel can't be seen at all.
 */
final class IpodDetail {
   /** As fine as from close by, whatever the distance. */
   static final float FULL = Float.MAX_VALUE;
   /** Only for comparing pictures: everything is drawn as from close by. */
   static boolean everythingFull;
   /** What is thinner than this many pixels isn't drawn. */
   private static final float UNSEEN = 0.16F;
   /** So much nearer than the middle of the pose may a part be. */
   private static final float REACH = 0.7F;
   private static final float MOST_TURN = (float)Math.cos(0.6);

   private IpodDetail() {
   }

   /** How many pixels something of the size 1 has where the pose is; FULL where there is no distance, as in the inventory. */
   static float size(PoseStack pose) {
      Matrix4f projection = RenderSystem.getProjectionMatrix();
      if (everythingFull || Math.abs(projection.m23()) < 0.5F) {
         return FULL;
      }

      Matrix4f m = pose.m_85850_().m_252922_();
      float away = (float)Math.sqrt(m.m30() * m.m30() + m.m31() * m.m31() + m.m32() * m.m32());
      float scale = (float)Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
      float height = Minecraft.m_91087_().m_91385_().f_83916_;
      return scale * Math.abs(projection.m11()) * 0.5F * height / Math.max(0.05F, away - REACH);
   }

   static boolean seen(float pixels) {
      return pixels >= UNSEEN;
   }

   /** How many sides a round thing needs that is so many pixels wide; at most those it has from close by. */
   static int sides(float pixels, int most) {
      int sides = most;
      if (pixels < 0.5F) {
         sides = 3;
      } else if (pixels < 1.5F) {
         sides = 4;
      } else if (pixels < 3.5F) {
         sides = 6;
      } else if (pixels < 8.0F) {
         sides = 8;
      } else if (pixels < 16.0F) {
         sides = 16;
      }

      return Math.min(sides, most);
   }

   /** With few sides a round thing is thinner: by how much its radius has to grow to look as wide as with the usual sides. */
   static float widen(int sides, int usual) {
      return sides >= usual ? 1.0F : (float)(usual * Math.sin(Math.PI / usual) / (sides * Math.sin(Math.PI / sides)));
   }

   /**
    * Whether a cable needs its next ring, with the last one so far away (squared) and turned so far since, given by the cosine:
    * no more than a tenth of a pixel may be missing. (Cosines, because the angle itself takes a slow call for each point.)
    */
   static boolean bends(float size, float lengthSquared, float turned, float least) {
      return turned <= least && (turned <= MOST_TURN || size * lengthSquared * size * 2.0F * (1.0F - turned) >= 0.64F);
   }
}
