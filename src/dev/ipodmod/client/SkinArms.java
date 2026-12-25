package dev.ipodmod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;

/**
 * Arms that fit the player's skin. Some launchers put a skin with thin arms on the player with wide ones: the part of the arm
 * that only wide ones have is clear there, so the arms have holes, and the world was seen through the iPod in the hand. Such
 * players are drawn with thin arms, as their skin wants it; nobody else is touched. A skin's picture is looked at when it is
 * first seen, and the graphics card gives it back a few pictures later, so nothing waits for it.
 */
@EventBusSubscriber(modid = "ipodmod", value = Dist.CLIENT)
public final class SkinArms {
   private static final int NO_BUFFER = 0;
   /** Pictures until what was asked for is read. */
   private static final int LATER = 4;
   /** Not seen for that long: there may be another picture now. */
   private static final long AWAY = 1000000000L;
   /** Some skins only come after the player: looked at once more. */
   private static final long AGAIN = 3000000000L;
   private static final int MANY = 200;
   private static final Map<ResourceLocation, SkinArms> SKINS = new HashMap<>();
   private static boolean drawing;
   private static boolean broken;

   private int texture = -1;
   private boolean thin;
   private long seenAt;
   private long againAt;
   private int buffer = NO_BUFFER;
   private int width;
   private int wait;

   private SkinArms() {
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public static void onPlayer(RenderPlayerEvent.Pre event) {
      if (!drawing && event.getEntity() instanceof AbstractClientPlayer player) {
         PlayerRenderer thin = thinner(player, event.getRenderer());
         if (thin != null) {
            event.setCanceled(true);
            drawing = true;

            try {
               float pt = event.getPartialTick();
               thin.m_7392_(player, player.m_5675_(pt), pt, event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight());
            } finally {
               drawing = false;
            }
         }
      }
   }

   /** The arm in the player's own view: with the iPod, with a map or empty. */
   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public static void onArm(RenderArmEvent event) {
      AbstractClientPlayer player = event.getPlayer();
      if (!drawing && Minecraft.m_91087_().m_91290_().m_114382_(player) instanceof PlayerRenderer renderer) {
         PlayerRenderer thin = thinner(player, renderer);
         if (thin != null) {
            event.setCanceled(true);
            drawing = true;

            try {
               if (event.getArm() == HumanoidArm.RIGHT) {
                  thin.m_117770_(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player);
               } else {
                  thin.m_117813_(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player);
               }
            } finally {
               drawing = false;
            }
         }
      }
   }

   /** Where the arm itself is clear, what is behind it is seen (the iPod), not a hole through everything. */
   static MultiBufferSource clear(AbstractClientPlayer player, MultiBufferSource buffers) {
      if (ShaderPacks.active()) {
         return buffers;
      }

      ResourceLocation at = player.m_108560_();
      RenderType solid = RenderType.m_110446_(at);
      return type -> buffers.m_6299_(type == solid ? RenderType.m_110470_(at) : type);
   }

   /** The game has loaded its pictures anew. */
   static void forget() {
      SKINS.values().forEach(SkinArms::drop);
      SKINS.clear();
   }

   /** The renderer with thin arms if the skin is made for them and this one has wide ones. */
   @Nullable
   private static PlayerRenderer thinner(AbstractClientPlayer player, PlayerRenderer renderer) {
      Minecraft mc = Minecraft.m_91087_();
      if (broken || !(mc.m_91290_().getSkinMap().get("slim") instanceof PlayerRenderer slim) || slim == renderer) {
         return null;
      }

      try {
         ResourceLocation at = player.m_108560_();
         SkinArms skin = SKINS.get(at);
         if (skin == null) {
            if (SKINS.size() >= MANY) {
               forget();
            }

            SKINS.put(at, skin = new SkinArms());
         }

         skin.look(mc.m_91097_().m_118506_(at).m_117963_());
         return skin.thin ? slim : null;
      } catch (Throwable t) {
         broken = true;
         return null;
      }
   }

   private void look(int id) {
      long now = System.nanoTime();
      if (id != this.texture || now - this.seenAt > AWAY) {
         this.texture = id;
         this.ask();
         this.againAt = now + AGAIN;
      } else if (this.buffer != NO_BUFFER) {
         if (--this.wait <= 0) {
            this.read();
         }
      } else if (this.againAt != 0L && now - this.againAt > 0L) {
         this.ask();
         this.againAt = 0L;
      }

      this.seenAt = now;
   }

   private void ask() {
      this.drop();
      RenderSystem.bindTexture(this.texture);
      this.width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
      int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
      if (this.width < 64 || this.width % 64 != 0 || height != this.width) {
         this.thin = false; // (the old kind of skin only has wide arms)
         return;
      }

      this.buffer = GL15.glGenBuffers();
      GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, this.buffer);
      GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, 4L * this.width * height, GL15.GL_STREAM_READ);
      GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
      GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
      this.wait = LATER;
   }

   private void read() {
      GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, this.buffer);
      // the back of each arm: its last two columns are only there in wide ones
      this.thin = this.empty(54, 20) && this.empty(46, 52);
      GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
      this.drop();
   }

   /** Whether two columns of the skin are clear from there on, as long as an arm is. */
   private boolean empty(int x, int y) {
      int s = this.width / 64;
      ByteBuffer row = BufferUtils.createByteBuffer(4 * 2 * s);

      for (int v = y * s; v < (y + 12) * s; v++) {
         row.clear();
         GL15.glGetBufferSubData(GL21.GL_PIXEL_PACK_BUFFER, 4L * (v * (long)this.width + x * s), row);

         for (int i = 3; i < row.capacity(); i += 4) {
            if ((row.get(i) & 255) >= 26) {
               return false;
            }
         }
      }

      return true;
   }

   private void drop() {
      if (this.buffer != NO_BUFFER) {
         GL15.glDeleteBuffers(this.buffer);
         this.buffer = NO_BUFFER;
      }
   }
}