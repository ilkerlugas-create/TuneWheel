package dev.ipodmod.client;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/**
 * What a sound file says about itself: title, artist, the picture inside it and, where it is cheap to know, how long it is.
 * Knows the tags of .mp3 (ID3), .ogg and .flac (Vorbis comments), .m4a and .wav. The sound itself is not read.
 */
final class Tags {
   private static final int MOST_TEXT = 65536;
   private static final int MOST_PICTURE = 32 << 20;

   /** Empty texts for what the file doesn't say, 0 for a length that isn't known. */
   record Info(String title, String artist, long durationMs, boolean picture) {
      static final Info NONE = new Info("", "", 0L, false);
   }

   private final boolean wantPicture;
   private String title = "";
   private String artist = "";
   private String albumArtist = "";
   private long ms;
   private boolean hasPicture;
   private boolean front;
   @Nullable
   private byte[] picture;

   private Tags(boolean wantPicture) {
      this.wantPicture = wantPicture;
   }

   static Info read(Path file) {
      Tags t = of(file, false);
      return new Info(t.title, t.artist.isEmpty() ? t.albumArtist : t.artist, t.ms, t.hasPicture);
   }

   /** The picture as it is in the file (a .jpg or .png), or null. */
   @Nullable
   static byte[] picture(Path file) {
      return of(file, true).picture;
   }

   private static Tags of(Path file, boolean wantPicture) {
      Tags t = new Tags(wantPicture);

      try (FileChannel ch = FileChannel.open(file, StandardOpenOption.READ)) {
         Source s = new InFile(ch, ch.size());
         byte[] head = s.read(0L, 12);
         long after = id3Size(head); // some programs put such a tag in front of other files too
         String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
         if (after > 0L) {
            t.id3(s, 0L);
         }

         byte[] start = after > 0L && after + 12L <= s.size() ? s.read(after, 12) : head;
         if (is(start, 0, "fLaC")) {
            t.flac(s, after + 4L);
         } else if (is(start, 0, "OggS")) {
            t.ogg(s, after);
         } else if (is(start, 0, "RIFF") && is(start, 8, "WAVE")) {
            t.wav(s, after + 12L);
         } else if (is(head, 4, "ftyp")) {
            t.mp4(s, 0L, s.size(), "");
         } else if (t.title.isEmpty() && name.endsWith(".mp3")) {
            t.id3v1(s);
         }
      } catch (IOException | RuntimeException e) {
         // a file that is broken here may still play; what was found until then counts
      }

      return t;
   }

   // ---------------------------------------------------------------- ID3 (.mp3)

   /** How long the tag is that these first ten bytes of a file belong to; 0 if they don't belong to one. */
   static long id3Size(byte[] h) {
      return is(h, 0, "ID3") ? ((h[5] & 0x10) != 0 ? 20L : 10L) + synchsafe(h, 6) : 0L;
   }

   private void id3(Source s, long at) throws IOException {
      byte[] h = s.read(at, 10);
      int version = h[3];
      int flags = h[5] & 255;
      int size = synchsafe(h, 6);
      long p = at + 10L;
      long end = Math.min(p + size, s.size());
      if (version < 2 || version > 4) {
         return;
      }

      if ((flags & 0x80) != 0 && version < 4) {
         byte[] whole = synchronised(s.read(p, (int)Math.min(end - p, MOST_PICTURE)));
         s = new InMemory(whole);
         p = 0L;
         end = whole.length;
      }

      if ((flags & 0x40) != 0 && version > 2) {
         byte[] extra = s.read(p, 4);
         p += version == 4 ? synchsafe(extra, 0) : 4L + be32(extra, 0);
      }

      int headLength = version == 2 ? 6 : 10;

      while (p + headLength < end) {
         byte[] f = s.read(p, headLength);
         if (f[0] == 0) {
            break;
         }

         String id = new String(f, 0, version == 2 ? 3 : 4, StandardCharsets.ISO_8859_1);
         long length = version == 2 ? be24(f, 3) : (version == 3 ? be32(f, 4) & 0xFFFFFFFFL : lengthOfFrame(s, p, f, end));
         long body = p + headLength;
         p = body + length;
         if (length <= 0L || p > end) {
            break;
         }

         int how = version == 2 ? 0 : f[9] & 255;
         boolean packed = version == 3 ? (how & 0xC0) != 0 : (how & 0x0C) != 0;
         int skip = version == 3 ? (how & 0x20) != 0 ? 1 : 0 : ((how & 0x40) != 0 ? 1 : 0) + ((how & 0x01) != 0 ? 4 : 0);
         boolean image = id.equals("APIC") || id.equals("PIC");
         boolean text = id.equals("TIT2") || id.equals("TT2") || id.equals("TPE1") || id.equals("TP1") || id.equals("TPE2") || id.equals("TP2");
         if (packed || !image && !text || length <= skip + 1) {
            continue;
         }

         if (image && !this.wantPicture) {
            this.hasPicture |= length > 200L;
            continue;
         }

         if (length > (image ? MOST_PICTURE : MOST_TEXT)) {
            continue;
         }

         byte[] b = s.read(body + skip, (int)length - skip);
         if (version == 4 && (how & 0x02) != 0) {
            b = synchronised(b);
         }

         if (image) {
            this.apic(b, id.equals("PIC"));
         } else {
            String said = text(b, 1, b.length, b[0]);
            switch (id) {
               case "TIT2", "TT2" -> this.title = said;
               case "TPE1", "TP1" -> this.artist = said;
               default -> this.albumArtist = said;
            }
         }
      }
   }

   /** The lengths of version 4 leave a bit out of every byte, but some programs write them like those of version 3. */
   private static long lengthOfFrame(Source s, long at, byte[] f, long end) throws IOException {
      long right = synchsafe(f, 4);
      long plain = be32(f, 4) & 0xFFFFFFFFL;
      if (right == plain) {
         return right;
      } else if ((plain & 0x80808080L) != 0L) {
         return plain;
      }

      int behindRight = behind(s, at + 10L + right, end);
      return behindRight < 2 && behind(s, at + 10L + plain, end) > behindRight ? plain : right;
   }

   /** What comes there: 2 another frame, 1 nothing more, 0 something that doesn't belong there. */
   private static int behind(Source s, long at, long end) throws IOException {
      if (at + 10L > end) {
         return at == end ? 1 : 0;
      }

      byte[] f = s.read(at, 4);
      if (be32(f, 0) == 0) {
         return 1;
      }

      for (byte b : f) {
         if (!(b >= 'A' && b <= 'Z' || b >= '0' && b <= '9')) {
            return 0;
         }
      }

      return 2;
   }

   private void apic(byte[] b, boolean old) {
      int p = 1;
      if (old) {
         p += 3;
      } else {
         while (p < b.length && b[p] != 0) {
            p++;
         }

         p++;
      }

      int kind = p < b.length ? b[p++] : 0;
      boolean wide = b[0] == 1 || b[0] == 2;

      while (p + 1 < b.length && (b[p] != 0 || wide && b[p + 1] != 0)) {
         p += wide ? 2 : 1;
      }

      p += wide ? 2 : 1;
      if (p < b.length) {
         this.picture(Arrays.copyOfRange(b, p, b.length), kind);
      }
   }

   /** The old tag in the last 128 bytes. It has room for 30 letters only: a title that fills them was cut off. */
   private void id3v1(Source s) throws IOException {
      if (s.size() > 128L) {
         byte[] b = s.read(s.size() - 128L, 128);
         if (is(b, 0, "TAG") && (b[32] == 0 || b[32] == ' ')) {
            this.title = text(b, 3, 33, 0);
            if (this.artist.isEmpty() && (b[62] == 0 || b[62] == ' ')) {
               this.artist = text(b, 33, 63, 0);
            }
         }
      }
   }

   private static byte[] synchronised(byte[] b) {
      ByteArrayOutputStream out = new ByteArrayOutputStream(b.length);

      for (int i = 0; i < b.length; i++) {
         out.write(b[i]);
         if (b[i] == -1 && i + 1 < b.length && b[i + 1] == 0) {
            i++;
         }
      }

      return out.toByteArray();
   }

   private static String text(byte[] b, int from, int to, int code) {
      byte[] raw = Arrays.copyOfRange(b, from, to);
      String s;
      if (code == 1) {
         s = new String(raw, StandardCharsets.UTF_16);
      } else if (code == 2) {
         s = new String(raw, StandardCharsets.UTF_16BE);
      } else if (code == 3) {
         s = new String(raw, StandardCharsets.UTF_8);
      } else {
         s = old(raw);
      }

      return tidy(s);
   }

   /**
    * Text that is said to be Latin-1. Programs wrote whatever their computer used into it: UTF-8, or the letters of the country,
    * and most people have songs from their own.
    */
   private static String old(byte[] raw) {
      try {
         return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(raw)).toString();
      } catch (CharacterCodingException e) {
         Charset here = null;

         try {
            here = Charset.forName(System.getProperty("native.encoding", "windows-1252"));
         } catch (IllegalArgumentException unknown) {
         }

         return new String(raw, here == null || here.equals(StandardCharsets.UTF_8) ? Charset.forName("windows-1252") : here);
      }
   }

   /** Several names are parted by zeros. */
   private static String tidy(String s) {
      StringBuilder out = new StringBuilder();

      for (String part : s.replace("\ufeff", "").split("\0")) {
         if (!part.isBlank()) {
            out.append(out.isEmpty() ? "" : ", ").append(part.strip());
         }
      }

      return out.toString();
   }

   // ---------------------------------------------------------------- Vorbis comments (.ogg, .flac)

   private void ogg(Source s, long at) throws IOException {
      ByteArrayOutputStream packet = new ByteArrayOutputStream();
      int number = 0;

      while (at + 27L <= s.size() && packet.size() < MOST_PICTURE) {
         byte[] h = s.read(at, 27);
         if (!is(h, 0, "OggS")) {
            return;
         }

         int segments = h[26] & 255;
         byte[] table = s.read(at + 27L, segments);
         long p = at + 27L + segments;

         for (int i = 0; i < segments;) {
            int length = 0;
            boolean ends = false;

            while (i < segments && !ends) {
               int n = table[i++] & 255;
               length += n;
               ends = n < 255;
            }

            if (number == 1) { // the second packet has the comments
               packet.write(s.read(p, length));
            }

            p += length;
            if (ends && number++ == 1) {
               byte[] b = packet.toByteArray();
               if (is(b, 1, "vorbis")) {
                  this.comments(new InMemory(b), 7L);
               } else if (is(b, 0, "OpusTags")) {
                  this.comments(new InMemory(b), 8L);
               }

               return;
            }
         }

         at = p;
      }
   }

   private void flac(Source s, long at) throws IOException {
      for (boolean last = false; !last && at + 4L <= s.size();) {
         byte[] h = s.read(at, 4);
         last = (h[0] & 0x80) != 0;
         int kind = h[0] & 0x7F;
         int length = be24(h, 1);
         long body = at + 4L;
         if (kind == 0) {
            byte[] b = s.read(body, 18);
            int rate = be24(b, 10) >> 4;
            long samples = (b[13] & 15L) << 32 | be32(b, 14) & 0xFFFFFFFFL;
            this.ms = rate == 0 ? 0L : samples * 1000L / rate;
         } else if (kind == 4) {
            this.comments(s, body);
         } else if (kind == 6) {
            this.hasPicture = true;
            if (this.wantPicture) {
               this.block(s.read(body, length));
            }
         }

         at = body + length;
      }
   }

   private void comments(Source s, long at) throws IOException {
      at += 4L + le32(s.read(at, 4), 0);
      int count = le32(s.read(at, 4), 0);
      at += 4L;

      for (int i = 0; i < count; i++) {
         int length = le32(s.read(at, 4), 0);
         at += 4L;
         String key = new String(s.read(at, (int)Math.min(Math.min(length, 32), s.size() - at)), StandardCharsets.UTF_8).toUpperCase(Locale.ROOT);
         if (key.startsWith("METADATA_BLOCK_PICTURE=")) {
            this.hasPicture = true;
            if (this.wantPicture) {
               this.block(Base64.getMimeDecoder().decode(s.read(at + 23L, length - 23)));
            }
         } else if (length < MOST_TEXT) {
            if (key.startsWith("TITLE=")) {
               this.title = tidy(new String(s.read(at + 6L, length - 6), StandardCharsets.UTF_8));
            } else if (key.startsWith("ARTIST=")) {
               String one = tidy(new String(s.read(at + 7L, length - 7), StandardCharsets.UTF_8));
               this.artist = this.artist.isEmpty() ? one : this.artist + ", " + one;
            } else if (key.startsWith("ALBUMARTIST=")) {
               this.albumArtist = tidy(new String(s.read(at + 12L, length - 12), StandardCharsets.UTF_8));
            }
         }

         at += length;
      }
   }

   private void block(byte[] b) {
      int p = 8 + be32(b, 4);
      p += 4 + be32(b, p) + 16;
      int length = be32(b, p);
      this.picture(Arrays.copyOfRange(b, p + 4, p + 4 + length), be32(b, 0));
   }

   // ---------------------------------------------------------------- .m4a

   private void mp4(Source s, long at, long end, String in) throws IOException {
      while (at + 8L <= end) {
         byte[] h = s.read(at, 8);
         long size = be32(h, 0) & 0xFFFFFFFFL;
         long body = at + 8L;
         if (size == 1L) {
            size = be64(s.read(body, 8), 0);
            body += 8L;
         } else if (size == 0L) {
            size = end - at;
         }

         String kind = new String(h, 4, 4, StandardCharsets.ISO_8859_1);
         long next = at + size;
         if (size < 8L || next > end) {
            return;
         }

         switch (in + kind) {
            case "moov", "udta", "ilst" -> this.mp4(s, body, next, kind.equals("ilst") ? "ilst/" : "");
            case "meta" -> this.mp4(s, is(s.read(body, 8), 4, "hdlr") ? body : body + 4L, next, "");
            case "mvhd" -> {
               byte[] b = s.read(body, 32);
               boolean large = b[0] == 1;
               long rate = be32(b, large ? 20 : 12) & 0xFFFFFFFFL;
               long length = large ? be64(b, 24) : be32(b, 16) & 0xFFFFFFFFL;
               this.ms = rate == 0L ? 0L : length * 1000L / rate;
            }
            case "ilst/\u00a9nam" -> this.title = this.data(s, body, next);
            case "ilst/\u00a9ART" -> this.artist = this.data(s, body, next);
            case "ilst/aART" -> this.albumArtist = this.data(s, body, next);
            case "ilst/covr" -> {
               this.hasPicture = true;
               if (this.wantPicture && next - body > 16L && next - body < MOST_PICTURE) {
                  int length = be32(s.read(body, 4), 0) - 16;
                  this.picture(s.read(body + 16L, (int)Math.min(length, next - body - 16L)), 3);
               }
            }
            default -> {
            }
         }

         at = next;
      }
   }

   private String data(Source s, long at, long end) throws IOException {
      if (end - at <= 16L || end - at > MOST_TEXT) {
         return "";
      }

      byte[] b = s.read(at, (int)(end - at));
      return tidy(new String(b, 16, Math.min(b.length, be32(b, 0)) - 16, b[11] == 2 ? StandardCharsets.UTF_16BE : StandardCharsets.UTF_8));
   }

   // ---------------------------------------------------------------- .wav

   private void wav(Source s, long at) throws IOException {
      int perSecond = 0;

      while (at + 8L <= s.size()) {
         byte[] h = s.read(at, 8);
         long length = le32(h, 4) & 0xFFFFFFFFL;
         long body = at + 8L;
         long there = Math.min(length, s.size() - body);
         if (is(h, 0, "fmt ")) {
            perSecond = le32(s.read(body, 12), 8);
         } else if (is(h, 0, "data")) {
            this.ms = perSecond <= 0 ? 0L : there * 1000L / perSecond;
         } else if (is(h, 0, "LIST") && there > 4L && there < MOST_TEXT) {
            byte[] b = s.read(body, (int)there);

            for (int p = 4; is(b, 0, "INFO") && p + 8 < b.length;) {
               int n = le32(b, p + 4);
               if (n < 0 || p + 8 + n > b.length) {
                  break;
               }

               if (is(b, p, "INAM") && this.title.isEmpty()) {
                  this.title = text(b, p + 8, p + 8 + n, 0);
               } else if (is(b, p, "IART") && this.artist.isEmpty()) {
                  this.artist = text(b, p + 8, p + 8 + n, 0);
               }

               p += 8 + n + (n & 1);
            }
         } else if ((is(h, 0, "id3 ") || is(h, 0, "ID3 ")) && there > 10L && id3Size(s.read(body, 10)) > 0L) {
            this.id3(s, body);
         }

         at = body + length + (length & 1L);
      }
   }

   // ----------------------------------------------------------------

   private void picture(byte[] data, int kind) {
      boolean image = data.length > 64 && (data[0] == -1 && data[1] == -40 || data[0] == -119 && data[1] == 'P');
      if (image && (this.picture == null || kind == 3 && !this.front)) { // 3: the front of the album
         this.picture = data;
         this.front = kind == 3;
      }
   }

   private static boolean is(byte[] b, int at, String what) {
      if (at + what.length() > b.length) {
         return false;
      }

      for (int i = 0; i < what.length(); i++) {
         if (b[at + i] != (byte)what.charAt(i)) {
            return false;
         }
      }

      return true;
   }

   private static int synchsafe(byte[] b, int at) {
      return (b[at] & 127) << 21 | (b[at + 1] & 127) << 14 | (b[at + 2] & 127) << 7 | b[at + 3] & 127;
   }

   private static int be24(byte[] b, int at) {
      return (b[at] & 255) << 16 | (b[at + 1] & 255) << 8 | b[at + 2] & 255;
   }

   private static int be32(byte[] b, int at) {
      return (b[at] & 255) << 24 | be24(b, at + 1);
   }

   private static long be64(byte[] b, int at) {
      return (long)be32(b, at) << 32 | be32(b, at + 4) & 0xFFFFFFFFL;
   }

   private static int le32(byte[] b, int at) {
      return Integer.reverseBytes(be32(b, at));
   }

   private interface Source {
      long size();

      /** Exactly so many bytes, or an exception. */
      byte[] read(long at, int length) throws IOException;
   }

   private record InFile(FileChannel ch, long size) implements Source {
      @Override
      public byte[] read(long at, int length) throws IOException {
         if (at < 0L || length < 0 || at + length > this.size) {
            throw new IOException("ends too early");
         }

         ByteBuffer b = ByteBuffer.allocate(length);

         while (b.hasRemaining()) {
            if (this.ch.read(b, at + b.position()) < 0) {
               throw new IOException("ends too early");
            }
         }

         return b.array();
      }
   }

   private record InMemory(byte[] all) implements Source {
      @Override
      public long size() {
         return this.all.length;
      }

      @Override
      public byte[] read(long at, int length) throws IOException {
         if (at < 0L || length < 0 || at + length > this.all.length) {
            throw new IOException("ends too early");
         }

         return Arrays.copyOfRange(this.all, (int)at, (int)at + length);
      }
   }
}
