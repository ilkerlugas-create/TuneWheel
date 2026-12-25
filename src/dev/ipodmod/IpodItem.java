package dev.ipodmod;

import dev.ipodmod.client.ClientHooks;
import dev.ipodmod.client.IpodItemRenderer;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

public class IpodItem extends Item {
   public static final String ID_TAG = "IpodId";
   private static final String STICKERS_TAG = "Stickers";
   private static final int OFF_HAND_SLOT = 40;

   public IpodItem(Properties properties) {
      super(properties);
   }

   @Nullable
   public static UUID id(ItemStack stack) {
      CompoundTag tag = stack.m_41783_();
      return tag != null && tag.m_128403_("IpodId") ? tag.m_128342_("IpodId") : null;
   }

   public static boolean hasStickers(ItemStack stack) {
      CompoundTag tag = stack.m_41783_();
      return tag != null && tag.m_128471_(STICKERS_TAG);
   }

   static void stickers(ItemStack stack, boolean on) {
      if (on) {
         stack.m_41784_().m_128379_(STICKERS_TAG, true);
      } else {
         stack.m_41749_(STICKERS_TAG);
      }
   }

   @Override
   public void m_6883_(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
      if (!level.f_46443_ && entity instanceof Player p) {
         UUID id = id(stack);
         if (id == null || twin(p, stack, id)) {
            stack.m_41784_().m_128362_("IpodId", UUID.randomUUID());
         }

         oneInHand(p, stack);
      }
   }

   /** Only one iPod is held at a time: with one in each hand, the one in the off hand goes back into the inventory. */
   private static void oneInHand(Player p, ItemStack stack) {
      if (stack == p.m_21206_() && p.m_21205_().m_41720_() instanceof IpodItem) {
         Inventory inventory = p.m_150109_();
         int free = inventory.m_36062_();
         // without a free place it stays where it is: better two in the hands than one on the ground
         if (free >= 0) {
            inventory.m_6836_(OFF_HAND_SLOT, ItemStack.f_41583_);
            inventory.m_6836_(free, stack);
            if (p instanceof ServerPlayer player) {
               // told directly, since an open chest wouldn't pass on what happens in the off hand
               for (int slot : new int[]{OFF_HAND_SLOT, free}) {
                  player.f_8906_.m_9829_(new ClientboundContainerSetSlotPacket(-2, 0, slot, inventory.m_8020_(slot)));
               }
            }
         }
      }
   }

   private static boolean twin(Player p, ItemStack stack, UUID id) {
      for (List<ItemStack> list : List.of(p.m_150109_().f_35974_, p.m_150109_().f_35975_, p.m_150109_().f_35976_)) {
         for (ItemStack s : list) {
            if (s != stack && s.m_41720_() instanceof IpodItem && id.equals(id(s))) {
               return true;
            }
         }
      }

      return false;
   }

   @Override
   public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
      if (!slotChanged && newStack.m_150930_(this) && oldStack.m_150930_(this)) {
         UUID a = id(oldStack);
         UUID b = id(newStack);
         return a != null && b != null && !a.equals(b);
      } else {
         return true;
      }
   }

   @Override
   public InteractionResultHolder<ItemStack> m_7203_(Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.m_21120_(hand);
      if (level.f_46443_) {
         boolean sneaking = player.m_6144_();
         DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onUse(sneaking));
      }

      return InteractionResultHolder.m_19096_(stack);
   }

   @Override
   public boolean hasCustomEntity(ItemStack stack) {
      return true;
   }

   @Nullable
   @Override
   public Entity createEntity(Level level, Entity location, ItemStack stack) {
      if (!level.f_46443_ && location instanceof ItemEntity from) {
         IpodItemEntity e = new IpodItemEntity(IpodMod.IPOD_ENTITY.get(), level);
         e.m_20258_(from.m_20240_(new CompoundTag()));
         e.m_20084_(UUID.randomUUID());
         e.replacing(from);
         return e;
      } else {
         return null;
      }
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
