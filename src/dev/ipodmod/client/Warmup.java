package dev.ipodmod.client;

import com.mojang.logging.LogUtils;
import dev.ipodmod.IpodItem;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/**
 * Gets ready what the first iPod in the hand needs, so that the game doesn't stand still at that moment (it did for a tenth of
 * a second): the mod's classes and the names of the songs while the game starts, next to it, and what only the game's own
 * thread may make bit by bit, as soon as the player carries an iPod.
 */
final class Warmup {
   private static final int LOOK_EVERY = 5;
   private static int step;
   private static int ticks;

   private Warmup() {
   }

   static void start() {
      CompletableFuture.runAsync(() -> {
         ClassLoader loader = Warmup.class.getClassLoader();
         load("org.lwjgl.opengl.GL40", loader);

         try (Stream<Path> all = Files.list(ModList.get().getModFileById("ipodmod").getFile().findResource("dev", "ipodmod", "client"))) {
            all.map(p -> p.getFileName().toString())
               .filter(n -> n.endsWith(".class"))
               .forEach(n -> load("dev.ipodmod.client." + n.substring(0, n.length() - 6), loader));
         } catch (IOException e) {
            LogUtils.getLogger().debug("iPod: the mod's classes can't be listed", e);
         }

         if (Files.isDirectory(Media.MUSIC.folder())) {
            Media.MUSIC.scan();
         }
      }, Util.m_183991_()).exceptionally(t -> {
         LogUtils.getLogger().debug("iPod: not everything could be made ready", t);
         return null;
      });
   }

   /** Only reads the class; what it does when it is first used still happens then. */
   private static void load(String name, ClassLoader loader) {
      try {
         Class.forName(name, false, loader);
      } catch (Throwable t) {
         LogUtils.getLogger().debug("iPod: {} not read ahead", name, t);
      }
   }

   static void tick() {
      if (step < 0 || ++ticks % LOOK_EVERY != 0) {
         return;
      }

      Minecraft mc = Minecraft.m_91087_();
      ItemStack ipod = mc.f_91074_ == null ? ItemStack.f_41583_ : carried(mc.f_91074_);
      if (ipod.m_41619_()) {
         return;
      }

      switch (step++) {
         case 0 -> IpodFont.begin();
         case 1 -> IpodModelCache.prepare(mc, IpodItemRenderer.MODEL_BODY, IpodModelFit.BODY_SQUEEZE, ipod);
         case 2 -> IpodModelCache.prepare(mc, IpodItemRenderer.MODEL_WHEEL, 1.0F, ipod);
         default -> {
            IpodModelCache.prepare(mc, IpodItemRenderer.MODEL_CENTER, 1.0F, ipod);
            step = -1;
         }
      }
   }

   private static ItemStack carried(Player p) {
      Inventory all = p.m_150109_();

      for (int i = 0; i < all.m_6643_(); i++) {
         ItemStack s = all.m_8020_(i);
         if (s.m_41720_() instanceof IpodItem) {
            return s;
         }
      }

      return ItemStack.f_41583_;
   }
}