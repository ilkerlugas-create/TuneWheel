package dev.ipodmod.client;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.jetbrains.annotations.Nullable;

/**
 * Starts an Ogg Vorbis file close to a given time. The game's own decoder only knows how to begin at the beginning, which
 * takes a second for every ten minutes; it is given the headers and then the file from the right page on.
 */
final class OggSeek {
   private static final int CAPTURE = 1399285583; // "OggS"
   private static final int NEAR = 131072;

   private OggSeek() {
   }

   /** The file from a page shortly before the given second, or null if it has to be played from the beginning. */
   @Nullable
   static Start near(Path file, double second) throws IOException {
      FileChannel ch = FileChannel.open(file, StandardOpenOption.READ);
      Start found = null;

      try {
         found = find(ch, second);
         return found;
      } finally {
         if (found == null) {
            ch.close();
         }
      }
   }

   @Nullable
   private static Start find(FileChannel ch, double second) throws IOException {
      long size = ch.size();
      Page first = page(ch, 0L, size);
      if (first == null || first.bodyAt + 29L > size) {
         return null;
      }

      ByteBuffer id = read(ch, first.bodyAt, 29);
      int rate = id.getInt(12);
      if (id.get(0) != 1 || id.get(1) != 'v' || rate <= 0) {
         return null;
      }

      long head = 0L;

      for (int packets = 0; packets < 3;) { // the three headers; the sound begins on a page of its own
         Page p = page(ch, head, size);
         if (p == null || p.serial != first.serial || head > 4194304L) {
            return null;
         }

         packets += p.packets;
         head = p.end;
      }

      int unheard = (1 << ((id.get(28) & 255) >> 4)) / 2; // the first packet only prepares the second one
      long target = (long)(second * rate) - unheard;
      long lo = head;
      long hi = size;

      while (hi - lo > NEAR) {
         long mid = lo + hi >>> 1;
         Page p = search(ch, mid, hi);
         if (p != null && p.serial == first.serial && p.sample >= 0L && p.sample < target) {
            lo = p.start;
         } else {
            hi = mid;
         }
      }

      long start = -1L;
      long sample = 0L;
      Page before = null;

      for (long at = lo; at < size;) {
         Page p = page(ch, at, size);
         if (p == null || p.serial != first.serial) {
            break;
         }

         if (before != null && before.sample >= 0L && before.sample <= target && !p.goesOn) {
            start = p.start;
            sample = before.sample;
         }

         if (p.sample > target) {
            break;
         }

         before = p;
         at = p.end;
      }

      if (start < 0L) {
         return null;
      }

      byte[] headers = read(ch, 0L, (int)head).array();
      ch.position(start);
      return new Start(new SequenceInputStream(new ByteArrayInputStream(headers), new BufferedInputStream(Channels.newInputStream(ch), 65536)), (double)(sample + unheard) / rate);
   }

   /** The first page that begins between the two places. */
   @Nullable
   private static Page search(FileChannel ch, long from, long to) throws IOException {
      long end = Math.min(ch.size(), Math.min(to, from + NEAR)); // (a page is at most 65 KB long)
      ByteBuffer b = read(ch, from, (int)(end - from));

      for (int i = 0; i + 4 <= b.limit(); i++) {
         if (b.get(i) == 'O' && b.getInt(i) == CAPTURE) {
            Page p = page(ch, from + i, ch.size());
            if (p != null && (p.end >= ch.size() || page(ch, p.end, ch.size()) != null)) {
               return p;
            }
         }
      }

      return null;
   }

   @Nullable
   private static Page page(FileChannel ch, long at, long size) throws IOException {
      if (at + 27L > size) {
         return null;
      }

      ByteBuffer h = read(ch, at, 27);
      int segments = h.get(26) & 255;
      if (h.getInt(0) != CAPTURE || h.get(4) != 0 || at + 27L + segments > size) {
         return null;
      }

      ByteBuffer table = read(ch, at + 27L, segments);
      int body = 0;
      int packets = 0;

      for (int i = 0; i < segments; i++) {
         int n = table.get(i) & 255;
         body += n;
         if (n < 255) {
            packets++;
         }
      }

      long bodyAt = at + 27L + segments;
      return new Page(at, bodyAt, bodyAt + body, h.getLong(6), h.getInt(14), (h.get(5) & 1) != 0, packets);
   }

   private static ByteBuffer read(FileChannel ch, long at, int n) throws IOException {
      ByteBuffer b = ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN);

      while (b.hasRemaining()) {
         int got = ch.read(b, at + b.position());
         if (got < 0) {
            throw new IOException("the file ended too early");
         }
      }

      b.flip();
      return b;
   }

   /** What to read, and the time in the song at which it begins. */
   record Start(InputStream in, double atS) {
   }

   /** sample: how many samples have been played at its end, -1 if no packet ends here; goesOn: it begins inside a packet. */
   private record Page(long start, long bodyAt, long end, long sample, int serial, boolean goesOn, int packets) {
   }
}
