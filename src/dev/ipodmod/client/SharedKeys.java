package dev.ipodmod.client;

import com.mojang.blaze3d.platform.InputConstants.Key;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.settings.KeyModifier;

/**
 * Forge hands a key that several mods use to all of them, so K would pause the song and switch the shaders off as well. While the iPod
 * is held such a key does only one of the two: in the main hand it is the iPod's, in the other hand the other mod's.
 */
final class SharedKeys {
   /** The game's own keys. Who puts one of them on a key of the iPod wants both, as in walking with the arrow keys. */
   private static final Set<String> GAME = Set.of(
      "key.attack", "key.use", "key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak", "key.sprint", "key.drop", "key.inventory",
      "key.chat", "key.playerlist", "key.pickItem", "key.command", "key.socialInteractions", "key.screenshot", "key.togglePerspective",
      "key.smoothCamera", "key.fullscreen", "key.spectatorOutlines", "key.swapOffhand", "key.saveToolbarActivator", "key.loadToolbarActivator",
      "key.advancements"
   );

   private SharedKeys() {
   }

   /** Called right after the game has counted a press, before any mod looks at it. */
   static void pressed(Key key) {
      Minecraft game = Minecraft.m_91087_();
      LocalPlayer player = game.f_91074_;
      if (player == null || game.f_91080_ != null || !IpodControls.holdingIpod()) {
         return;
      }

      List<KeyMapping> own = Arrays.stream(IpodControls.ALL).filter(k -> k.getKey().equals(key)).toList();
      if (own.isEmpty()) {
         return;
      }

      List<KeyMapping> others = new ArrayList<>();
      boolean combination = false;

      for (KeyMapping k : game.f_91066_.f_92059_) {
         if (k.getKey().equals(key) && !own.contains(k) && !game(k) && k.isConflictContextAndModifierActive()) {
            others.add(k);
            combination |= k.getKeyModifier() != KeyModifier.NONE; // such as Alt + K: that is meant for the other one
         }
      }

      if (!others.isEmpty()) {
         boolean mainHand = IpodControls.heldIpod() == player.m_21205_();
         forget(mainHand && !combination ? others : own);
      }
   }

   private static boolean game(KeyMapping k) {
      return GAME.contains(k.m_90860_()) || k.m_90860_().startsWith("key.hotbar.");
   }

   private static void forget(List<KeyMapping> keys) {
      for (KeyMapping k : keys) {
         while (k.m_90859_()) {
         }

         k.m_7249_(false);
      }
   }
}
