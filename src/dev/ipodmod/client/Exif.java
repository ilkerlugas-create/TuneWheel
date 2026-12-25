package dev.ipodmod.client;

/** How a phone or camera was held when it took a .jpg: the picture in the file lies as the sensor saw it. */
final class Exif {
   private static final int ORIENTATION = 0x0112;

   private Exif() {
   }

   /** 1 to 8 as in the Exif standard; 1, upright, if the file doesn't say. */
   static int orientation(byte[] jpeg) {
      if (jpeg.length < 4 || (jpeg[0] & 255) != 0xFF || (jpeg[1] & 255) != 0xD8) {
         return 1;
      }

      int at = 2;

      while (at + 4 <= jpeg.length && (jpeg[at] & 255) == 0xFF) {
         int kind = jpeg[at + 1] & 255;
         if (kind == 0xFF) {
            at++;
            continue;
         }

         if (kind == 0xDA || kind == 0xD9) {
            break; // the picture itself begins
         }

         int length = number(jpeg, at + 2, 2, true);
         if (kind == 0xE1 && length >= 16 && at + 2 + length <= jpeg.length && jpeg[at + 4] == 'E' && jpeg[at + 5] == 'x' && jpeg[at + 6] == 'i' && jpeg[at + 7] == 'f') {
            return inside(jpeg, at + 10, at + 2 + length);
         }

         at += 2 + length;
      }

      return 1;
   }

   private static int inside(byte[] b, int start, int end) {
      boolean big = b[start] == 'M';
      int list = start + number(b, start + 4, 4, big);
      if (list < start || list + 2 > end) {
         return 1;
      }

      int count = number(b, list, 2, big);

      for (int i = 0; i < count; i++) {
         int entry = list + 2 + i * 12;
         if (entry + 12 > end) {
            break;
         }

         if (number(b, entry, 2, big) == ORIENTATION) {
            int turn = number(b, entry + 8, 2, big);
            return turn >= 1 && turn <= 8 ? turn : 1;
         }
      }

      return 1;
   }

   private static int number(byte[] b, int at, int bytes, boolean big) {
      int n = 0;

      for (int i = 0; i < bytes; i++) {
         n = n << 8 | b[at + (big ? i : bytes - 1 - i)] & 255;
      }

      return n;
   }
}
