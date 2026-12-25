package dev.ipodmod.client;

import java.lang.reflect.Method;
import org.jetbrains.annotations.Nullable;

/**
 * Whether a shader pack of Oculus (or Iris) draws the world. It then swaps the game's shaders for its own, which draw into its
 * own framebuffers, and leaves out whatever a mod draws with shaders of its own: the iPod in the hand can't be smoothed
 * in a framebuffer of ours (Supersampler), the stored model needs the pack's kind of vertices (IpodModelCache), and its
 * screen has to come as a ready picture (ScreenTexture).
 */
final class ShaderPacks {
   @Nullable
   private static Object iris;
   @Nullable
   private static Method inUse;
   @Nullable
   private static Method shadowPass;

   static {
      try {
         Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
         iris = api.getMethod("getInstance").invoke(null);
         shadowPass = api.getMethod("isRenderingShadowPass");
         inUse = api.getMethod("isShaderPackInUse");
      } catch (ReflectiveOperationException | LinkageError e) {
         inUse = null; // not installed
      }
   }

   private ShaderPacks() {
   }

   static boolean active() {
      return ask(inUse);
   }

   /** Whether the world is being drawn for its shadows only: there the iPod is just its body (cables that thin leave no shadow). */
   static boolean shadows() {
      return ask(shadowPass);
   }

   private static boolean ask(@Nullable Method question) {
      if (inUse == null || question == null) {
         return false;
      }

      try {
         return (Boolean)question.invoke(iris);
      } catch (ReflectiveOperationException | RuntimeException e) {
         inUse = null;
         return false;
      }
   }
}
