package dev.ipodmod.client;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * A .heic photo as phones take them: usually some fifty tiles, each a picture of an H.265 video, and how they lie together. Only recent
 * versions of ffmpeg put such tiles together themselves (others show the first one), but all of them can read the tiles as a video.
 */
final class Heif {
   /** What has to be done with the picture to see it upright, in this order. */
   enum Turn {
      LEFT,
      HALF,
      RIGHT,
      TOP_TO_BOTTOM,
      LEFT_TO_RIGHT;
   }

   private static final int MAX_SIDE = 65535;
   private final byte[] data;
   private int main = -1;
   private final Map<Integer, String> types = new HashMap<>();
   private final Map<Integer, List<Integer>> parts = new HashMap<>();
   /** Of every item: where it is in the file. */
   private final Map<Integer, List<long[]>> places = new HashMap<>();
   private final List<Property> properties = new ArrayList<>();
   private final Map<Integer, List<Property>> propertiesOf = new HashMap<>();
   private long idat;
   int width;
   int height;
   int columns = 1;
   int rows = 1;
   int tileWidth;
   int tileHeight;
   List<Turn> turns = List.of();
   private List<Integer> tiles;

   private record Property(String type, int from, int to) {
   }

   private Heif(byte[] data) {
      this.data = data;
   }

   /** Whether this is a file of this kind, whatever its name ends with. */
   static boolean is(byte[] data) {
      if (data.length < 16 || !"ftyp".equals(name(data, 4))) {
         return false;
      }

      int end = (int)Math.min(data.length, Math.min(256L, ByteBuffer.wrap(data).getInt() & 0xFFFFFFFFL));

      for (int at = 8; at + 4 <= end; at += at == 8 ? 8 : 4) { // the four bytes behind the first brand are its version
         switch (name(data, at)) {
            case "heic", "heix", "heim", "heis", "hevc", "hevx", "mif1", "msf1", "avif":
               return true;
            default:
         }
      }

      return false;
   }

   static Heif read(byte[] data) throws IOException {
      try {
         Heif heif = new Heif(data);
         heif.boxes(0, data.length, (type, from, to) -> {
            if (type.equals("meta")) {
               heif.meta(from + 4, to);
            }
         });
         heif.lookAtMain();
         return heif;
      } catch (RuntimeException e) {
         throw new IOException("not a .heic that can be read: " + e);
      }
   }

   /** The tiles row by row, as an H.265 stream with one picture for each of them. */
   byte[] stream() throws IOException {
      ByteArrayOutputStream out = new ByteArrayOutputStream(this.data.length);

      try {
         for (int tile : this.tiles) {
            Property settings = this.property(tile, "hvcC");
            if (settings == null) {
               throw new IOException("not an H.265 picture: " + this.types.get(tile));
            }

            ByteBuffer in = ByteBuffer.wrap(this.data, settings.from, settings.to - settings.from).slice();
            int lengthSize = (in.get(21) & 3) + 1;
            in.position(22);

            for (int arrays = in.get() & 255; arrays > 0; arrays--) {
               in.get();

               for (int n = in.getShort() & 65535; n > 0; n--) {
                  byte[] unit = new byte[in.getShort() & 65535];
                  in.get(unit);
                  unit(out, unit, 0, unit.length);
               }
            }

            byte[] picture = this.item(tile);

            for (int at = 0; at + lengthSize < picture.length; ) {
               int length = 0;

               for (int i = 0; i < lengthSize; i++) {
                  length = length << 8 | picture[at++] & 255;
               }

               if (length < 0 || length > picture.length - at) {
                  throw new IOException("a tile is cut off");
               }

               unit(out, picture, at, length);
               at += length;
            }
         }
      } catch (RuntimeException e) {
         throw new IOException("the tiles can't be read: " + e);
      }

      return out.toByteArray();
   }

   int count() {
      return this.tiles.size();
   }

   private static void unit(ByteArrayOutputStream out, byte[] from, int at, int length) {
      out.write(0);
      out.write(0);
      out.write(0);
      out.write(1);
      out.write(from, at, length);
   }

   private void lookAtMain() throws IOException {
      String type = String.valueOf(this.types.get(this.main));
      if (type.equals("grid")) {
         ByteBuffer grid = ByteBuffer.wrap(this.item(this.main));
         grid.get();
         boolean large = (grid.get() & 1) != 0;
         this.rows = (grid.get() & 255) + 1;
         this.columns = (grid.get() & 255) + 1;
         this.width = large ? grid.getInt() : grid.getShort() & 65535;
         this.height = large ? grid.getInt() : grid.getShort() & 65535;
         this.tiles = this.parts.getOrDefault(this.main, List.of());
      } else if (type.equals("hvc1") || type.equals("hev1")) {
         this.tiles = List.of(this.main);
      } else {
         throw new IOException("another kind of picture: " + type);
      }

      if (this.tiles.isEmpty() || this.tiles.size() != this.rows * this.columns) {
         throw new IOException(this.tiles.size() + " tiles for " + this.columns + " x " + this.rows);
      }

      ByteBuffer size = this.of(this.tiles.get(0), "ispe");
      if (size == null) {
         throw new IOException("the picture has no size");
      }

      this.tileWidth = size.getInt(4);
      this.tileHeight = size.getInt(8);
      if (!type.equals("grid")) {
         this.width = this.tileWidth;
         this.height = this.tileHeight;
      }

      if (Math.min(Math.min(this.width, this.height), Math.min(this.tileWidth, this.tileHeight)) < 1
         || Math.max(Math.max(this.width, this.height), Math.max(this.tileWidth, this.tileHeight)) > MAX_SIDE
         || (long)this.tileWidth * this.columns < this.width
         || (long)this.tileHeight * this.rows < this.height) {
         throw new IOException("a size that can't be: " + this.width + " x " + this.height);
      }

      List<Turn> found = new ArrayList<>();

      for (Property p : this.propertiesOf.getOrDefault(this.main, List.of())) {
         int value = this.data[p.from] & 3;
         if (p.type.equals("irot") && value != 0) {
            found.add(value == 1 ? Turn.LEFT : value == 2 ? Turn.HALF : Turn.RIGHT);
         } else if (p.type.equals("imir")) {
            found.add((value & 1) == 0 ? Turn.TOP_TO_BOTTOM : Turn.LEFT_TO_RIGHT);
         }
      }

      this.turns = List.copyOf(found);
   }

   private void meta(int from, int to) {
      Map<Integer, List<long[]>> inIdat = new HashMap<>();
      this.boxes(from, to, (type, a, b) -> {
         ByteBuffer in = ByteBuffer.wrap(this.data, a, b - a);
         switch (type) {
            case "pitm":
               this.main = in.getInt() >>> 24 == 0 ? in.getShort() & 65535 : in.getInt();
               break;
            case "iinf":
               int skip = in.getInt() >>> 24 == 0 ? 6 : 8;
               this.boxes(a + skip, b, (kind, c, d) -> {
                  ByteBuffer entry = ByteBuffer.wrap(this.data, c, d - c);
                  int version = entry.getInt() >>> 24;
                  if (kind.equals("infe") && version >= 2) {
                     int id = version == 2 ? entry.getShort() & 65535 : entry.getInt();
                     entry.getShort();
                     this.types.put(id, name(this.data, entry.position()));
                  }
               });
               break;
            case "iref":
               boolean large = in.getInt() >>> 24 != 0;
               this.boxes(a + 4, b, (kind, c, d) -> {
                  if (kind.equals("dimg")) {
                     ByteBuffer entry = ByteBuffer.wrap(this.data, c, d - c);
                     int id = large ? entry.getInt() : entry.getShort() & 65535;
                     List<Integer> of = new ArrayList<>();

                     for (int n = entry.getShort() & 65535; n > 0; n--) {
                        of.add(large ? entry.getInt() : entry.getShort() & 65535);
                     }

                     this.parts.put(id, of);
                  }
               });
               break;
            case "iprp":
               this.boxes(a, b, (kind, c, d) -> {
                  if (kind.equals("ipco")) {
                     this.boxes(c, d, (property, e, f) -> this.properties.add(new Property(property, e, f)));
                  }
               });
               this.boxes(a, b, (kind, c, d) -> {
                  if (kind.equals("ipma")) {
                     this.whoHasWhat(ByteBuffer.wrap(this.data, c, d - c));
                  }
               });
               break;
            case "iloc":
               this.places(in, inIdat);
               break;
            case "idat":
               this.idat = a;
               break;
            default:
         }
      });
      inIdat.forEach((id, places) -> {
         for (long[] p : places) {
            p[0] += this.idat;
         }

         this.places.put(id, places);
      });
   }

   private void whoHasWhat(ByteBuffer in) {
      int head = in.getInt();
      boolean large = head >>> 24 != 0;
      boolean wide = (head & 1) != 0;

      for (int n = in.getInt(); n > 0; n--) {
         int id = large ? in.getInt() : in.getShort() & 65535;
         List<Property> of = this.propertiesOf.computeIfAbsent(id, i -> new ArrayList<>());

         for (int m = in.get() & 255; m > 0; m--) {
            int index = wide ? in.getShort() & 32767 : in.get() & 127;
            if (index > 0 && index <= this.properties.size()) {
               of.add(this.properties.get(index - 1));
            }
         }
      }
   }

   private void places(ByteBuffer in, Map<Integer, List<long[]>> inIdat) {
      int version = in.getInt() >>> 24;
      int sizes = in.getShort() & 65535;
      int offsetSize = sizes >> 12;
      int lengthSize = sizes >> 8 & 15;
      int baseSize = sizes >> 4 & 15;
      int indexSize = version == 0 ? 0 : sizes & 15;

      for (int n = version < 2 ? in.getShort() & 65535 : in.getInt(); n > 0; n--) {
         int id = version < 2 ? in.getShort() & 65535 : in.getInt();
         int method = version == 0 ? 0 : in.getShort() & 15;
         in.getShort();
         long base = number(in, baseSize);
         List<long[]> of = new ArrayList<>();

         for (int m = in.getShort() & 65535; m > 0; m--) {
            number(in, indexSize);
            long from = base + number(in, offsetSize);
            of.add(new long[]{from, number(in, lengthSize)});
         }

         if (method < 2) {
            (method == 1 ? inIdat : this.places).put(id, of);
         }
      }
   }

   private static long number(ByteBuffer in, int size) {
      long value = 0L;

      for (int i = 0; i < size; i++) {
         value = value << 8 | in.get() & 255;
      }

      return value;
   }

   private byte[] item(int id) throws IOException {
      ByteArrayOutputStream out = new ByteArrayOutputStream();

      for (long[] place : this.places.getOrDefault(id, List.of())) {
         if (place[0] < 0L || place[1] < 0L || place[0] + place[1] > this.data.length) {
            throw new IOException("the file is cut off");
         }

         // a length of 0 means all that is left
         out.write(this.data, (int)place[0], place[1] == 0L ? this.data.length - (int)place[0] : (int)place[1]);
      }

      return out.toByteArray();
   }

   @Nullable
   private Property property(int item, String type) {
      for (Property p : this.propertiesOf.getOrDefault(item, List.of())) {
         if (p.type.equals(type)) {
            return p;
         }
      }

      return null;
   }

   @Nullable
   private ByteBuffer of(int item, String type) {
      Property p = this.property(item, type);
      return p == null ? null : ByteBuffer.wrap(this.data, p.from, p.to - p.from).slice();
   }

   private interface Box {
      void found(String type, int from, int to);
   }

   private void boxes(int from, int to, Box box) {
      for (long at = from; at + 8L <= to; ) {
         ByteBuffer in = ByteBuffer.wrap(this.data, (int)at, (int)(to - at));
         long size = in.getInt() & 0xFFFFFFFFL;
         in.getInt();
         int head = 8;
         if (size == 1L) {
            size = in.getLong();
            head = 16;
         } else if (size == 0L) {
            size = to - at;
         }

         if (size < head || at + size > to) {
            return; // what comes from here on is cut off
         }

         box.found(name(this.data, (int)at + 4), (int)at + head, (int)(at + size));
         at += size;
      }
   }

   private static String name(byte[] data, int at) {
      return new String(data, at, 4, StandardCharsets.ISO_8859_1);
   }
}
