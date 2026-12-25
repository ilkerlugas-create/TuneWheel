package dev.ipodmod;

import dev.ipodmod.client.IpodItemRenderer;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** A set of stickers: right-clicked onto an iPod in the inventory it is stuck on it, and once more it comes off again. */
public class StickerItem extends Item {
   private static final ResourceLocation ON = new ResourceLocation("item.honeycomb.wax_on");
   private static final ResourceLocation OFF = new ResourceLocation("block.honey_block.break");

   public StickerItem(Properties properties) {
      super(properties);
   }

   /** The stickers are on the mouse and the slot is clicked; the same on both sides, as with a bundle. */
   @Override
   public boolean m_142207_(ItemStack stickers, Slot slot, ClickAction action, Player player) {
      ItemStack ipod = slot.m_7993_();
      if (action != ClickAction.SECONDARY || !(ipod.m_41720_() instanceof IpodItem) || !slot.m_150651_(player)) {
         return false;
      }

      boolean on = !IpodItem.hasStickers(ipod);
      if (on) {
         stickers.m_41774_(1);
      } else if (stickers.m_41613_() < stickers.m_41741_()) {
         stickers.m_41769_(1);
      } else {
         return true; // no room for them on the mouse: they stay where they are
      }

      IpodItem.stickers(ipod, on);
      slot.m_6654_();
      SoundEvent sound = ForgeRegistries.SOUND_EVENTS.getValue(on ? ON : OFF);
      if (sound != null) {
         player.m_5496_(sound, 0.6F, 1.0F);
      }

      return true;
   }

   @Override
   public void m_7373_(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
      lines.add(Component.m_237115_("item.ipodmod.stickers.on").m_130940_(ChatFormatting.GRAY));
      lines.add(Component.m_237115_("item.ipodmod.stickers.off").m_130940_(ChatFormatting.GRAY));
   }

   @Override
   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      consumer.accept(new IClientItemExtensions() {
         @Override
         public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            return IpodItemRenderer.get();
         }
      });
   }
}