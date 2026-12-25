package dev.ipodmod.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import dev.ipodmod.IpodItem;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.jetbrains.annotations.Nullable;

public final class IpodControls {
   static final String CATEGORY = "key.categories.ipodmod";
   public static final KeyMapping UP = key("key.ipodmod.up", 265);
   public static final KeyMapping DOWN = key("key.ipodmod.down", 264);
   public static final KeyMapping SELECT = key("key.ipodmod.select", 257);
   public static final KeyMapping MENU = key("key.ipodmod.back", 259);
   public static final KeyMapping PREVIOUS = key("key.ipodmod.previous", 263);
   public static final KeyMapping NEXT = key("key.ipodmod.next", 262);
   public static final KeyMapping PLAY_PAUSE = key("key.ipodmod.play", 75);
   public static final KeyMapping POWER = key("key.ipodmod.power", 89);
   public static final KeyMapping LOOP = key("key.ipodmod.loop", 82);
   public static final KeyMapping MUTE = key("key.ipodmod.mute", 77);
   static final KeyMapping[] ALL = new KeyMapping[]{UP, DOWN, SELECT, MENU, PREVIOUS, NEXT, PLAY_PAUSE, POWER, LOOP, MUTE};
   private static final int HOLD_TICKS = 6;
   private static final int REPEAT_DELAY = 7;
   private static final int FAST_AFTER = 30;
   private static final int REPEATS_AFTER = 5; // a keyboard repeats a key that is held down after a quarter of a second at the earliest
   private static final Map<KeyMapping, Integer> DOWN_FOR = new IdentityHashMap<>();
   private static IpodUi.Page heldOn;
   private static int prevHeld;
   private static int nextHeld;
   private static int upHeld;
   private static int downHeld;
   private static int prevFlow;
   private static int nextFlow;
   private static boolean prevIdle;
   private static boolean nextIdle;
   private static boolean away;
   private static boolean resumeOnReturn;
   private static boolean webAway;
   private static boolean webResume;
   private static UUID lastHeld = Ipods.NONE;
   private static boolean arrowsWoke;
   private static final float MUTE_SPOT = 45.0F;
   private static final int MUTE_CLICK_AT = 4;
   private static int muteTicks;

   private IpodControls() {
   }

   private static boolean nowPlaying() {
      return IpodPower.isOn() && IpodUi.current().kind == IpodUi.Kind.NOW_PLAYING;
   }

   /** Pages with something that can be wound: a tap goes to the next one, holding the key down winds. */
   private static boolean winding() {
      IpodUi.Kind kind = IpodUi.current().kind;
      return IpodPower.isOn() && (kind == IpodUi.Kind.NOW_PLAYING || kind == IpodUi.Kind.MEDIA || kind == IpodUi.Kind.WEB);
   }

   /** How often a key was pressed since the last tick. Held down it counts once, although the keyboard keeps repeating it. */
   private static int presses(KeyMapping key) {
      int n = 0;

      while (key.m_90859_()) {
         n++;
      }

      int held = DOWN_FOR.getOrDefault(key, 0);
      DOWN_FOR.put(key, key.m_90857_() ? held + 1 : 0);
      return held >= REPEATS_AFTER ? 0 : n;
   }

   private static KeyMapping key(String var0, int var1) {
      return new KeyMapping(var0, KeyConflictContext.IN_GAME, Type.KEYSYM, var1, "key.categories.ipodmod");
   }

   static boolean holdingIpod() {
      return !heldIpod().m_41619_();
   }

   static ItemStack heldIpod() {
      LocalPlayer var0 = Minecraft.m_91087_().f_91074_;
      if (var0 == null) {
         return ItemStack.f_41583_;
      } else if (var0.m_21205_().m_41720_() instanceof IpodItem) {
         return var0.m_21205_();
      } else {
         return var0.m_21206_().m_41720_() instanceof IpodItem ? var0.m_21206_() : ItemStack.f_41583_;
      }
   }

   private static boolean carryingIpod(Player var0, @Nullable UUID var1) {
      Inventory var2 = var0.m_150109_();

      for (List<ItemStack> var4 : List.of(var2.f_35974_, var2.f_35976_, var2.f_35975_)) {
         for (ItemStack var6 : var4) {
            if (isIpod(var6, var1)) {
               return true;
            }
         }
      }

      return var0.f_36096_ != null && isIpod(var0.f_36096_.m_142621_(), var1);
   }

   private static boolean isIpod(ItemStack var0, @Nullable UUID var1) {
      return var0.m_41720_() instanceof IpodItem && (var1 == null || var1.equals(Ipods.NONE) || var1.equals(Ipods.idOf(var0)));
   }

   private static void carried() {
      LocalPlayer var0 = Minecraft.m_91087_().f_91074_;
      if (var0 != null) {
         UUID var1 = IpodPlayer.owner();
         UUID var2 = var1 != null ? Ipods.view(var1) : null;

         try {
            if (!carryingIpod(var0, var1)) {
               if (!away) {
                  away = true;
                  resumeOnReturn = IpodPlayer.isPlaying();
               }

               if (IpodPlayer.isScrubbing()) {
                  IpodPlayer.endScrub();
               }

               if (IpodPlayer.isPlaying()) {
                  IpodPlayer.togglePause();
               }
            } else if (away) {
               away = false;
               if (resumeOnReturn && IpodPower.isOn() && IpodPlayer.current() != null && !IpodPlayer.isPlaying()) {
                  IpodPlayer.togglePause();
               }

               resumeOnReturn = false;
            }
         } finally {
            if (var2 != null) {
               Ipods.view(var2);
            }
         }
      }
   }

   /** The same for Spotify and Apple Music: the music stops with the iPod out of reach and goes on once it is back. */
   private static void webCarried() {
      LocalPlayer player = Minecraft.m_91087_().f_91074_;
      UUID id = WebPlayer.owner();
      if (player != null && id != null) {
         if (!carryingIpod(player, id)) {
            if (!webAway) {
               webAway = true;
               webResume = WebPlayer.anyPlaying();
               WebPlayer.endScrub();
               WebPlayer.pause();
            }
         } else if (webAway) {
            webAway = false;
            if (webResume) {
               WebPlayer.resume();
            }
         }
      } else {
         webAway = false;
      }
   }

   static void reset() {
      webAway = false;
      resumeOnReturn = false;
      away = false;
      lastHeld = Ipods.NONE;
      IpodPlayer.forgetAll();
   }

   public static void tick() {
      IpodVolume.tick();
      carried();
      webCarried();
      ItemStack var0 = heldIpod();
      if (!var0.m_41619_()) {
         UUID var1 = Ipods.idOf(var0);
         Ipods.view(var1);
         if (!var1.equals(lastHeld)) {
            lastHeld = var1;
            if (prevHeld > 0 || nextHeld > 0) {
               IpodAnim.release();
            }

            if (IpodPlayer.anyScrubbing()) {
               UUID var2 = IpodPlayer.owner();
               UUID var3 = var2 != null ? Ipods.view(var2) : null;
               IpodPlayer.endScrub();
               if (var3 != null) {
                  Ipods.view(var3);
               }
            }

            WebPlayer.held(var1);
            IpodPlayer.switchTo(var1, away && resumeOnReturn);
            away = false;
            resumeOnReturn = false;
            nextFlow = 0;
            prevFlow = 0;
            downHeld = 0;
            upHeld = 0;
            nextHeld = 0;
            prevHeld = 0;
            nextIdle = false;
            prevIdle = false;
            arrowsWoke = false;
         }
      }

      if (!holdingIpod()) {
         for (KeyMapping var4 : ALL) {
            while (var4.m_90859_()) {
            }
         }

         DOWN_FOR.clear();
         WebPlayer.endScrub();
         if (IpodPlayer.isScrubbing()) {
            IpodPlayer.endScrub();
         }

         if (muteTicks > 0) {
            muteTicks = 0;
            IpodVolume.toggleMute();
         }

         nextFlow = 0;
         prevFlow = 0;
         downHeld = 0;
         upHeld = 0;
         nextHeld = 0;
         prevHeld = 0;
         IpodUi.tick();
      } else {
         for (int i = presses(POWER); i > 0; i--) {
            power();
         }

         while (MENU.m_90859_()) {
            IpodAnim.tap(IpodAnim.Button.MENU);
            if (!woke() && IpodUi.back()) {
               IpodSfx.play(IpodSfx.Sfx.BUTTON);
            }
         }

         IpodUi.tick();
         upHeld = navKey(UP, upHeld, -1);
         downHeld = navKey(DOWN, downHeld, 1);

         for (int i = presses(SELECT); i > 0; i--) {
            center();
         }

         for (int i = presses(PLAY_PAUSE); i > 0; i--) {
            IpodAnim.tap(IpodAnim.Button.PLAY_PAUSE);
            if (woke()) {
               if (!IpodPlayer.isPlaying() && !WebPlayer.isPlaying()) {
                  IpodUi.playPause();
               }
            } else {
               IpodSfx.play(IpodSfx.Sfx.BUTTON);
               IpodUi.playPause();
            }
         }

         for (int i = presses(LOOP); i > 0; i--) {
            if (nowPlaying()) {
               IpodSfx.play(IpodSfx.Sfx.BUTTON);
               IpodPlayer.toggleLoop();
            }
         }

         for (int i = presses(MUTE); i > 0; i--) {
            if (IpodPower.isOn()) {
               if (muteTicks > 0) {
                  muteClick();
               }

               IpodAnim.tapAt(45.0F);
               muteTicks = 1;
            }
         }

         if (muteTicks > 0 && ++muteTicks >= 4) {
            muteClick();
         }

         if (arrowsWoke && !PREVIOUS.m_90857_() && !NEXT.m_90857_()) {
            arrowsWoke = false;
         }

         if (!arrowsWoke && !IpodPower.isOn() && (PREVIOUS.m_90857_() || NEXT.m_90857_())) {
            IpodAnim.tap(PREVIOUS.m_90857_() ? IpodAnim.Button.PREVIOUS : IpodAnim.Button.NEXT);
            woke();
            arrowsWoke = true;
         }

         if (arrowsWoke) {
            while (PREVIOUS.m_90859_()) {
            }

            while (NEXT.m_90859_()) {
            }
         } else {
            IpodUi.Kind var5 = IpodUi.current().kind;
            boolean var7 = (var5 == IpodUi.Kind.COVER_FLOW || var5 == IpodUi.Kind.PHOTO || var5 == IpodUi.Kind.HELP)
               && IpodPower.isOn()
               && prevHeld == 0
               && nextHeld == 0;
            if (var7) {
               prevFlow = flowKey(PREVIOUS, prevFlow, IpodAnim.Button.PREVIOUS, -1);
               nextFlow = flowKey(NEXT, nextFlow, IpodAnim.Button.NEXT, 1);
            } else {
               int prevTaps = 0;
               int nextTaps = 0;

               while (PREVIOUS.m_90859_()) {
                  prevTaps++;
               }

               while (NEXT.m_90859_()) {
                  nextTaps++;
               }

               if (prevFlow > 0 && !PREVIOUS.m_90857_()) {
                  prevFlow = 0;
               }

               if (nextFlow > 0 && !NEXT.m_90857_()) {
                  nextFlow = 0;
               }

               if (prevIdle && !PREVIOUS.m_90857_()) {
                  prevIdle = false;
               }

               if (nextIdle && !NEXT.m_90857_()) {
                  nextIdle = false;
               }

               if (!winding()) {
                  prevTaps = 0;
                  nextTaps = 0;
                  if (prevHeld == 0 && PREVIOUS.m_90857_()) {
                     prevIdle = true;
                  }

                  if (nextHeld == 0 && NEXT.m_90857_()) {
                     nextIdle = true;
                  }
               }

               if (prevFlow == 0 && !prevIdle) {
                  prevHeld = seekKey(PREVIOUS, prevHeld, prevTaps, IpodAnim.Button.PREVIOUS, -1);
               }

               if (nextFlow == 0 && !nextIdle) {
                  nextHeld = seekKey(NEXT, nextHeld, nextTaps, IpodAnim.Button.NEXT, 1);
               }
            }
         }
      }
   }

   private static int flowKey(KeyMapping var0, int var1, IpodAnim.Button var2, int var3) {
      int var4 = 0;

      while (var0.m_90859_()) {
         var4++;
      }

      if (var1 == 0) {
         for (int var5 = 0; var5 < var4; var5++) {
            flowMove(var2, var3);
         }
      }

      if (!var0.m_90857_()) {
         return 0;
      }

      var1++;
      if (var1 > 7 && (var1 >= 30 || (var1 - 7) % 2 == 0)) {
         flowMove(var2, var3);
      }

      return var1;
   }

   private static void flowMove(IpodAnim.Button var0, int var1) {
      IpodAnim.tap(var0);
      if (IpodUi.move(var1)) {
         IpodSfx.play(IpodSfx.Sfx.TICK);
      }
   }

   private static int navKey(KeyMapping var0, int var1, int var2) {
      int var3 = 0;

      while (var0.m_90859_()) {
         var3++;
      }

      if (var1 == 0) {
         for (int var4 = 0; var4 < var3; var4++) {
            move(var2);
         }
      }

      if (!var0.m_90857_()) {
         return 0;
      }

      var1++;
      if (var1 > 7 && (var1 >= 30 || (var1 - 7) % 2 == 0)) {
         move(var2);
      }

      return var1;
   }

   private static void move(int var0) {
      if (woke()) {
         IpodAnim.scroll(-var0);
      } else if (IpodUi.wantsWheel()) {
         IpodAnim.scroll(-var0);
         if (IpodUi.current().kind == IpodUi.Kind.NOW_PLAYING || IpodUi.current().kind == IpodUi.Kind.WEB) {
            if (IpodVolume.change(-var0)) {
               IpodSfx.play(IpodSfx.Sfx.TICK);
            }
         } else if (IpodUi.move(var0)) {
            IpodSfx.play(IpodSfx.Sfx.TICK);
         }
      }
   }

   private static void center() {
      IpodAnim.tap(IpodAnim.Button.CENTER);
      if (!woke()) {
         IpodSfx.play(IpodSfx.Sfx.BUTTON);
         IpodUi.center();
      }
   }

   private static void power() {
      IpodAnim.tap(IpodAnim.Button.PLAY_PAUSE);
      if (IpodPower.isOn()) {
         if (muteTicks > 0) {
            muteClick();
         }

         IpodPower.turnOff();
         IpodSfx.play(IpodSfx.Sfx.POWER);
         if (prevHeld > 0 || nextHeld > 0) {
            IpodAnim.release();
            nextHeld = 0;
            prevHeld = 0;
            arrowsWoke = true;
         }

         if (IpodPlayer.isScrubbing()) {
            IpodPlayer.endScrub();
         }

         WebPlayer.endScrub();
         boolean var0 = IpodPlayer.isPlaying();
         IpodPower.resumeOnWake(var0 || WebPlayer.isPlaying());
         if (var0) {
            IpodPlayer.togglePause();
         } else if (WebPlayer.isPlaying()) {
            WebPlayer.pause();
         }
      } else {
         woke();
      }
   }

   private static boolean woke() {
      if (IpodPower.isOn()) {
         return false;
      }

      IpodPower.wake();
      IpodSfx.play(IpodSfx.Sfx.POWER);
      if (IpodPower.takeResume()) {
         if (WebPlayer.leads()) {
            WebPlayer.resume();
         } else if (IpodPlayer.current() != null && !IpodPlayer.isPlaying()) {
            IpodPlayer.togglePause();
         }
      }

      return true;
   }

   static boolean wakeUp() {
      return woke();
   }

   private static int seekKey(KeyMapping key, int held, int presses, IpodAnim.Button button, int dir) {
      boolean down = key.m_90857_();
      if (held >= REPEATS_AFTER) {
         presses = 0; // the keyboard repeating it
      }

      if (held > 0 && (!down || presses > 0)) {
         IpodAnim.release();
         if (held < HOLD_TICKS || heldOn.kind == IpodUi.Kind.WEB && !WebPlayer.isScrubbing()) {
            skip(dir);
         } else {
            IpodPlayer.endScrub();
            WebPlayer.endScrub();
         }

         held = 0;
      }

      for (int i = down ? 1 : 0; i < presses; i++) { // pressed and let go within one tick
         IpodAnim.tap(button);
         IpodSfx.play(IpodSfx.Sfx.BUTTON);
         heldOn = IpodUi.current();
         skip(dir);
      }

      if (!down) {
         return 0;
      }

      if (held == 0) {
         IpodAnim.hold(button);
         IpodSfx.play(IpodSfx.Sfx.BUTTON);
         heldOn = IpodUi.current();
      }

      held++;
      // a video or podcast that is still being opened is wound as soon as it is there
      if (heldOn.kind == IpodUi.Kind.WEB) {
         if (held == HOLD_TICKS && IpodUi.current() == heldOn) {
            WebPlayer.beginScrub(dir);
         }
      } else if (heldOn.kind == IpodUi.Kind.MEDIA ? held >= HOLD_TICKS && IpodUi.windable(heldOn) : held == HOLD_TICKS) {
         IpodPlayer.beginScrub(dir);
      }

      return held;
   }

   private static void skip(int dir) {
      if (heldOn != null && heldOn.kind == IpodUi.Kind.MEDIA) {
         if (IpodUi.current() == heldOn) {
            IpodUi.move(dir);
         }
      } else if (heldOn != null && heldOn.kind == IpodUi.Kind.WEB) {
         if (IpodUi.current() == heldOn && WebPlayer.mine(heldOn.service)) {
            WebPlayer.skip(dir);
         }
      } else if (dir > 0) {
         IpodPlayer.next();
      } else {
         IpodPlayer.previous();
      }
   }

   private static void muteClick() {
      muteTicks = 0;
      IpodVolume.toggleMute();
      IpodSfx.play(IpodSfx.Sfx.BUTTON);
   }

   public static void onUse() {
      center();
   }

   public static boolean onScroll(double var0) {
      if (holdingIpod() && IpodUi.wantsWheel() && var0 != 0.0) {
         move(var0 > 0.0 ? -1 : 1);
         return true;
      } else {
         return false;
      }
   }
}
