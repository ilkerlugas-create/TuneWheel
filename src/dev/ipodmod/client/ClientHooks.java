package dev.ipodmod.client;

import net.minecraft.client.Minecraft;

public final class ClientHooks {
   private ClientHooks() {
   }

   public static void onUse(boolean var0) {
      if (var0 && IpodUi.current().kind == IpodUi.Kind.WEB) {
         WebPlayer.front(IpodUi.current().service);
      } else if (var0) {
         Minecraft.m_91087_().m_91152_(new IpodScreen(IpodUi.category()));
      } else {
         IpodControls.onUse();
      }
   }
}
