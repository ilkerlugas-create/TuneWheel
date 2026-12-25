package dev.ipodmod.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * "How to Use" in the main menu: what stands on its pages (IpodDisplay draws them). The keys are named as they are set in the
 * controls menu at that moment, so the pages stay right when the player changes them.
 */
final class IpodHelp {
   /** What the page points at: a part of the wheel, or a drawing of its own. */
   enum Part {
      WHEEL,
      CENTER,
      MENU,
      SIDES,
      PLAY,
      FILES,
      KEYS;
   }

   record Step(String name, IpodHelp.Part part) {
      String title() {
         return tr("ipodmod.help." + this.name + ".title");
      }

      String text() {
         return tr("ipodmod.help." + this.name + ".text");
      }
   }

   static final List<IpodHelp.Step> STEPS = Stream.of(
      new IpodHelp.Step("move", IpodHelp.Part.WHEEL),
      new IpodHelp.Step("select", IpodHelp.Part.CENTER),
      new IpodHelp.Step("back", IpodHelp.Part.MENU),
      new IpodHelp.Step("files", IpodHelp.Part.FILES),
      WebPlayer.available() ? new IpodHelp.Step("web", IpodHelp.Part.CENTER) : null,
      new IpodHelp.Step("play", IpodHelp.Part.PLAY),
      new IpodHelp.Step("skip", IpodHelp.Part.SIDES),
      new IpodHelp.Step("volume", IpodHelp.Part.WHEEL),
      new IpodHelp.Step("more", IpodHelp.Part.KEYS)
   ).filter(Objects::nonNull).toList();
   /** The keys on the page that only lists keys, in the order of the lines ipodmod.help.more.1, .2, … */
   static final List<KeyMapping> MORE = List.of(IpodControls.MUTE, IpodControls.LOOP, IpodControls.POWER);
   /** Between two keys: either of them, or both together. */
   static final String OR = "\0or";
   static final String PLUS = "\0plus";

   private IpodHelp() {
   }

   static List<String> keys(IpodHelp.Step step) {
      return switch (step.name) {
         case "move", "volume" -> List.of(tr("ipodmod.help.key.wheel"), OR, name(IpodControls.UP), name(IpodControls.DOWN));
         case "select" -> List.of(name(Minecraft.m_91087_().f_91066_.f_92095_), OR, name(IpodControls.SELECT));
         case "back" -> List.of(name(IpodControls.MENU));
         case "files", "web" -> List.of(name(Minecraft.m_91087_().f_91066_.f_92090_), PLUS, name(Minecraft.m_91087_().f_91066_.f_92095_));
         case "play" -> List.of(name(IpodControls.PLAY_PAUSE));
         case "skip" -> List.of(name(IpodControls.PREVIOUS), name(IpodControls.NEXT));
         default -> List.of();
      };
   }

   /** The keys that open the window of what is on the iPod's screen, as one word. */
   static String windowKeys() {
      return name(Minecraft.m_91087_().f_91066_.f_92090_) + " + " + name(Minecraft.m_91087_().f_91066_.f_92095_);
   }

   /** Short names for the usual keys ("↑" for "Up Arrow"), the game's own for all others. */
   static String name(KeyMapping mapping) {
      InputConstants.Key key = mapping.getKey();
      int code = key.m_84873_();
      if (key.m_84868_() == Type.MOUSE) {
         if (code == 0 || code == 1) {
            return tr(code == 1 ? "ipodmod.help.key.right" : "ipodmod.help.key.left");
         }
      } else if (key.m_84868_() == Type.KEYSYM) {
         switch (code) {
            case 257:
               return "Enter";
            case 259:
               return "Backspace";
            case 262:
               return "→";
            case 263:
               return "←";
            case 264:
               return "↓";
            case 265:
               return "↑";
            case 340:
            case 344:
               return "Shift";
            case 341:
            case 345:
               return "Ctrl";
            case 342:
               return "Alt";
         }
      }

      return mapping.m_90863_().getString();
   }

   static String tr(String key) {
      return Component.m_237115_(key).getString();
   }
}
