package dev.ipodmod.client;

import dev.ipodmod.IpodItem;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;

final class Ipods {
   static final UUID NONE = new UUID(0L, 0L);
   /**
    * Stands for all the iPods nobody has used on this computer. What is on their screens isn't known here, so they all show the
    * same, and their screen is drawn once for all of them (see ScreenTexture).
    */
   static final UUID STRANGER = new UUID(0L, 1L);
   private static UUID viewing = NONE;

   private Ipods() {
   }

   static UUID idOf(ItemStack stack) {
      UUID id = IpodItem.id(stack);
      return id != null ? id : NONE;
   }

   /** Whether something about this iPod is known here that can be seen on its screen. */
   static boolean known(UUID id) {
      return id.equals(NONE)
         || IpodUi.knows(id)
         || Backgrounds.chosenFor(id)
         || IpodVolume.mutedFor(id)
         || id.equals(IpodPlayer.owner())
         || id.equals(WebPlayer.owner());
   }

   /** Whether it is one of those that stand on a file of settings, and not only in for others. */
   static boolean real(UUID id) {
      return !id.equals(NONE) && !id.equals(STRANGER);
   }

   static UUID viewing() {
      return viewing;
   }

   static UUID view(UUID id) {
      UUID before = viewing;
      viewing = id;
      return before;
   }

   static <T> T of(Map<UUID, T> map, Supplier<T> make) {
      return map.computeIfAbsent(viewing, k -> make.get());
   }

   static void reset() {
      viewing = NONE;
      IpodUi.forgetAll();
      IpodPower.forgetAll();
      IpodDisplay.forgetAll();
      ScreenTexture.forgetAll();
   }

   static <T> Map<UUID, T> map() {
      return new HashMap<>();
   }
}
