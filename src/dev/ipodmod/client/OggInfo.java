package dev.ipodmod.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class OggInfo {
   private static final byte[] VORBIS_ID = new byte[]{1, 118, 111, 114, 98, 105, 115};

   private OggInfo() {
   }

   public static long durationMs(Path file) {
      try {
         byte[] data = Files.readAllBytes(file);
         int id = indexOf(data, VORBIS_ID, 0, Math.min(data.length, 8192));
         if (id < 0 || id + 16 > data.length) {
            return 0L;
         }

         long rate = le32(data, id + 12);
         if (rate <= 0L) {
            return 0L;
         }

         for (int i = data.length - 27; i >= 0; i--) {
            if (data[i] == 79 && data[i + 1] == 103 && data[i + 2] == 103 && data[i + 3] == 83) {
               long granule = le64(data, i + 6);
               if (granule > 0L) {
                  return granule * 1000L / rate;
               }
            }
         }
      } catch (IOException var8) {
      }

      return 0L;
   }

   private static int indexOf(byte[] data, byte[] pat, int from, int to) {
      label24:
      for (int i = from; i <= to - pat.length; i++) {
         for (int j = 0; j < pat.length; j++) {
            if (data[i + j] != pat[j]) {
               continue label24;
            }
         }

         return i;
      }

      return -1;
   }

   private static long le32(byte[] d, int o) {
      return d[o] & 255L | (d[o + 1] & 255L) << 8 | (d[o + 2] & 255L) << 16 | (d[o + 3] & 255L) << 24;
   }

   private static long le64(byte[] d, int o) {
      return le32(d, o) | le32(d, o + 4) << 32;
   }
}
