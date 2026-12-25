package dev.ipodmod.client;

import java.nio.file.Path;
import org.jetbrains.annotations.Nullable;

/** This version of the mod comes without an ffmpeg: only the player's own one is used. */
final class BundledFfmpeg {
   private BundledFfmpeg() {
   }

   @Nullable
   static Ffmpeg find() {
      return null;
   }

   static void prepare(Path program, ProcessBuilder process) {
   }
}
