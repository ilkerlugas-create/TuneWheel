package dev.ipodmod.client;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import java.util.Locale;

public final class LowPriority {
   private static final int PROCESS_SET_INFORMATION = 512;
   private static final int BELOW_NORMAL_PRIORITY_CLASS = 16384;
   private static volatile boolean unavailable;

   private LowPriority() {
   }

   static void lower(Process var0) {
      if (!unavailable && System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
         try {
            Pointer var1 = LowPriority.Holder.K32.OpenProcess(512, false, (int)var0.pid());
            if (var1 != null) {
               LowPriority.Holder.K32.SetPriorityClass(var1, 16384);
               LowPriority.Holder.K32.CloseHandle(var1);
            }
         } catch (Throwable var2) {
            unavailable = true;
         }
      }
   }

   private static final class Holder {
      static final LowPriority.Kernel32 K32 = Native.load("kernel32", LowPriority.Kernel32.class);
   }

   public interface Kernel32 extends Library {
      Pointer OpenProcess(int var1, boolean var2, int var3);

      boolean SetPriorityClass(Pointer var1, int var2);

      boolean CloseHandle(Pointer var1);
   }
}
