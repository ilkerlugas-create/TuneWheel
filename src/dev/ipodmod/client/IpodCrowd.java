package dev.ipodmod.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * Collects what is drawn of the iPods other players hold, so that a crowd of them goes to the graphics card in a handful of
 * pieces instead of half a dozen for every single one. Only while the world's entities are drawn: open says that they
 * come next, flush that they are done.
 */
final class IpodCrowd {
   private static final Supersampler.Batching TOGETHER = new Supersampler.Batching();
   static boolean enabled = true;
   private static boolean open;

   private IpodCrowd() {
   }

   /** Where to draw to in place of what the game gave: the same outside the world, for a glowing player or with a shader pack. */
   static MultiBufferSource buffers(MultiBufferSource given) {
      return open && given == Minecraft.m_91087_().m_91269_().m_110104_() && !ShaderPacks.active() ? TOGETHER : given;
   }

   static void open() {
      TOGETHER.discard();
      open = enabled;
   }

   static void flush() {
      if (open) {
         open = false;

         try {
            TOGETHER.endBatch();
         } catch (RuntimeException e) {
            enabled = false;
            TOGETHER.discard();
            LogUtils.getLogger().warn("iPod: others' iPods can't be drawn together, drawing them one by one", e);
         }
      }
   }
}