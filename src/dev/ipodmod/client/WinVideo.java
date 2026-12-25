package dev.ipodmod.client;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import com.sun.jna.ptr.PointerByReference;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * Prepares a video, a song or a photo with the decoders that come with Windows (Media Foundation), for players who have no ffmpeg.
 * <p>
 * This is a program of its own, started by {@link VideoTool}: it runs outside the game, so it must not use anything from
 * Minecraft, Forge or the rest of the mod, only Java, JNA and {@link VideoSize}. It reads what to do from its input, one thing per line:
 * the task, the number of cores to use, the video and where the result goes. It prints "P 0.42" as it gets on.
 */
public final class WinVideo {
   /** Exit codes. */
   static final int FAILED = 1;
   static final int CANT_OPEN = 2;
   static final int NO_MEDIA_FOUNDATION = 3;

   private static final int MAGIC = 1230001713;
   private static final int FPS = VideoSize.FPS;
   private static final int THUMB = 240;
   private static final int PHOTO = 1024;
   private static final int LOOP_WIDTH = 640;
   private static final int LOOP_HEIGHT = 466;
   private static final double LOOP_SECONDS = 30.0;
   private static final int RATE = 44100;
   private static final int MP3_BYTES_PER_SECOND = 24000;
   private static final double TICKS = 1.0E7;

   private static final int FIRST_VIDEO = 0xFFFFFFFC;
   private static final int FIRST_AUDIO = 0xFFFFFFFD;
   private static final int ALL_STREAMS = 0xFFFFFFFE;
   private static final int WHOLE_FILE = 0xFFFFFFFF;
   private static final int FLAG_ERROR = 1;
   private static final int FLAG_END = 2;

   private static final Pointer MAJOR_TYPE = guid("48eba18e-f8c9-4687-bf11-0a74c9f96a8f");
   private static final Pointer SUBTYPE = guid("f7e34c9a-42e8-4714-b74b-cb29d72c35e5");
   private static final Pointer FRAME_SIZE = guid("1652c33d-d6b2-4012-b834-72030849a37d");
   private static final Pointer PIXEL_ASPECT = guid("c6376a1e-8d0a-4027-be45-6d9a0ad39bb6");
   private static final Pointer STRIDE = guid("644b4e48-1e02-4516-b0eb-c01ca9d49ac6");
   private static final Pointer APERTURE = guid("d7388766-18fe-48c6-a177-ee894867c8c4");
   private static final Pointer ROTATION = guid("c380465d-2271-428c-9b83-ecea3b4a85c1");
   private static final Pointer INTERLACE = guid("e2724bb8-e676-4806-b4b2-a8d6efb44ccd");
   private static final Pointer CHANNELS = guid("37e48bf5-645e-4c5b-89de-ada9e29b696a");
   private static final Pointer SAMPLE_RATE = guid("5faeeae7-0290-4c31-9e8a-c534f68d9dba");
   private static final Pointer BYTES_PER_SECOND = guid("1aab75c8-cfef-451c-ab95-ac034b8e1731");
   private static final Pointer BLOCK_ALIGN = guid("322de230-9eeb-43bd-ab7a-ff412251541d");
   private static final Pointer BITS = guid("f2deb57f-40fa-4764-aa33-ed4f2d1ff669");
   private static final Pointer INDEPENDENT = guid("c9173739-5e56-461c-b713-46fb995cb95f");
   private static final Pointer VIDEO = guid("73646976-0000-0010-8000-00aa00389b71");
   private static final Pointer AUDIO = guid("73647561-0000-0010-8000-00aa00389b71");
   private static final Pointer RGB32 = guid("00000016-0000-0010-8000-00aa00389b71");
   private static final Pointer PCM = guid("00000001-0000-0010-8000-00aa00389b71");
   private static final Pointer MP3 = guid("00000055-0000-0010-8000-00aa00389b71");
   private static final Pointer SCALE_AND_CONVERT = guid("0f81da2c-b537-4672-a8b2-a681b17307a3");
   private static final Pointer DURATION = guid("6c990d33-bb8e-477a-8598-0d5d96fcd88a");
   private static final Pointer IMAGING = guid("cacaf262-9370-4615-a13b-9f5539da4c0a");
   private static final Pointer IMAGING_FACTORY = guid("ec5ec8a9-c395-4314-9c77-54d7a935ff70");
   private static final Pointer BGRA = guid("6fddc324-4e03-4bfe-b185-3d77768dc90f");

   /** When something last happened; a decoder that hangs must not hold up the videos behind it for good. */
   private static volatile long alive = System.nanoTime();
   private static double told = -1.0;

   private WinVideo() {
   }

   public static void main(String[] args) {
      int code = FAILED;
      Thread watch = new Thread(WinVideo::watch, "watch");
      watch.setDaemon(true);
      watch.start();

      try {
         BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
         String task = in.readLine();
         int cores = Integer.parseInt(in.readLine());
         String video = in.readLine();
         Path to = Path.of(in.readLine());
         stayOutOfTheWay(cores);
         ImageIO.setUseCache(false);
         start(!task.equals("picture"));
         if (task.equals("picture")) {
            preparePicture(video, to);
         } else if (task.equals("video")) {
            prepareVideo(video, to, cores);
         } else if (task.equals("loop")) {
            prepareLoop(video, to);
         } else if (task.equals("sound")) {
            prepareSound(video, to);
         } else {
            throw new IllegalArgumentException(task);
         }

         code = 0;
      } catch (MediaException e) {
         System.out.println(e.getMessage());
         code = CANT_OPEN;
      } catch (UnsatisfiedLinkError e) {
         System.out.println("no Media Foundation: " + e.getMessage());
         code = NO_MEDIA_FOUNDATION;
      } catch (Throwable e) {
         e.printStackTrace(System.out);
      }

      System.out.flush();
      Runtime.getRuntime().halt(code);
   }

   private static void watch() {
      while (System.nanoTime() - alive < 60_000_000_000L) {
         try {
            Thread.sleep(2000L);
         } catch (InterruptedException e) {
            return;
         }
      }

      System.out.println("the decoder hangs");
      System.out.flush();
      Runtime.getRuntime().halt(FAILED);
   }

   private static void progress(double part) {
      alive = System.nanoTime();
      if (part - told >= 0.005) {
         told = part;
         System.out.println(String.format(Locale.ROOT, "P %.3f", Math.max(0.0, Math.min(1.0, part))));
         if (System.out.checkError()) {
            // nobody listens any more: the game was closed
            Runtime.getRuntime().halt(FAILED);
         }
      }
   }

   /** Below normal priority, and only a few cores, so the game keeps its own. */
   private static void stayOutOfTheWay(int cores) {
      NativeLibrary kernel = NativeLibrary.getInstance("kernel32");
      Pointer self = Pointer.createConstant(-1L);
      kernel.getFunction("SetPriorityClass").invokeInt(new Object[]{self, 0x4000});
      LongByReference allowed = new LongByReference();
      LongByReference system = new LongByReference();
      if (kernel.getFunction("GetProcessAffinityMask").invokeInt(new Object[]{self, allowed, system}) != 0) {
         long few = 0L;

         for (int bit = 63; bit >= 0 && cores > 0; bit--) {
            if ((allowed.getValue() >>> bit & 1L) != 0L) {
               few |= 1L << bit;
               cores--;
            }
         }

         if (few != 0L) {
            kernel.getFunction("SetProcessAffinityMask").invokeInt(new Object[]{self, few});
         }
      }
   }

   private static void start(boolean media) throws MediaException {
      if (Native.POINTER_SIZE != 8) {
         throw new UnsatisfiedLinkError("needs 64-bit Windows");
      }

      check("CoInitializeEx", NativeLibrary.getInstance("ole32").getFunction("CoInitializeEx").invokeInt(new Object[]{null, 0}));
      if (media) {
         check("MFStartup", plat("MFStartup", 0x20070, 0));
      }
   }

   // ---------------------------------------------------------------- the four tasks

   /** A photo that Java can't read, made small enough for the iPod, as a .png. This is the work of Windows' Imaging Component. */
   private static void preparePicture(String photo, Path to) throws Exception {
      PointerByReference out = new PointerByReference();
      check("CoCreateInstance", NativeLibrary.getInstance("ole32").getFunction("CoCreateInstance").invokeInt(new Object[]{IMAGING, null, 1, IMAGING_FACTORY, out}));

      try (Com factory = new Com(out.getValue())) {
         factory.run("Windows can't open this picture", 3, new WString(photo), null, 0x80000000, 0, out);

         try (Com decoder = new Com(out.getValue())) {
            decoder.run("there is no picture in this file", 13, 0, out);

            try (Com picture = new Com(out.getValue())) {
               IntByReference w = new IntByReference();
               IntByReference h = new IntByReference();
               picture.run("the picture has no size", 3, w, h);
               double scale = Math.min(1.0, (double)PHOTO / Math.max(1, Math.max(w.getValue(), h.getValue())));
               int width = Math.max(1, (int)Math.round(w.getValue() * scale));
               int height = Math.max(1, (int)Math.round(h.getValue() * scale));
               factory.run("CreateFormatConverter", 10, out);

               try (Com plain = new Com(out.getValue())) {
                  plain.run("Windows can't convert this picture", 8, picture.pointer, BGRA, 0, null, 0.0, 0);
                  factory.run("CreateBitmapScaler", 11, out);

                  try (Com small = new Com(out.getValue())) {
                     small.run("Windows can't make this picture smaller", 8, plain.pointer, width, height, 3);
                     Memory points = new Memory(width * height * 4L);
                     small.run("the picture can't be read", 7, null, width * 4, width * height * 4, points);
                     BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                     points.read(0L, ((DataBufferInt)image.getRaster().getDataBuffer()).getData(), 0, width * height);
                     ImageIO.write(image, "png", to.toFile());
                  }
               }
            }
         }
      }
   }

   /** What the iPod needs to play a video: its sound, a small picture for the list and the frames. */
   private static void prepareVideo(String video, Path dir, int cores) throws Exception {
      try (Com reader = reader(video)) {
         double length = length(reader);
         Shape shape = Shape.of(reader);
         int[] size = VideoSize.of(shape.width, shape.height, length, dir.toFile().getUsableSpace());
         int width = size[0];
         int height = size[1];
         size(reader, shape, width, height);
         sound(video, dir.resolve("audio.tmp.mp3"), length, 0.2);
         BufferedImage[] thumb = new BufferedImage[1];
         ExecutorService packers = Executors.newFixedThreadPool(cores);
         ArrayDeque<Future<byte[]>> packed = new ArrayDeque<>(); // in the order in which they are seen

         try (Clip clip = new Clip(dir.resolve("frames.ipv"), width, height)) {
            frames(reader, width, height, width, height, length, (index, picture) -> {
               packed.add(picture.jpeg(packers));
               if (packed.size() > 2 * cores) {
                  clip.add(packed.remove().get());
               }

               if (index == 0 || index == FPS) {
                  thumb[0] = picture.image();
               }

               progress(0.2 + 0.8 * index / Math.max(1.0, length * FPS));
            });

            while (!packed.isEmpty()) {
               clip.add(packed.remove().get());
            }

            clip.finish();
         } finally {
            packers.shutdown();
         }

         ImageIO.write(cover(thumb[0], THUMB, THUMB), "png", dir.resolve("thumb.png").toFile());
      }
   }

   /** A song or an episode that the iPod can't read itself. */
   private static void prepareSound(String song, Path to) throws Exception {
      double length;

      try (Com reader = reader(song)) {
         length = length(reader);
         if (!select(reader, FIRST_AUDIO)) {
            throw new MediaException("there is no sound in this file", 0);
         }
      }

      sound(song, to, length, 1.0);
   }

   /** A menu background: at most half a minute, its end fading into its start. */
   private static void prepareLoop(String video, Path to) throws Exception {
      try (Com reader = reader(video)) {
         double length = Math.min(length(reader), LOOP_SECONDS);
         Shape shape = Shape.of(reader);
         double scale = Math.max((double)LOOP_WIDTH / shape.width, (double)LOOP_HEIGHT / shape.height);
         int width = Math.max(LOOP_WIDTH, (int)Math.round(shape.width * scale / 2.0) * 2);
         int height = Math.max(LOOP_HEIGHT, (int)Math.round(shape.height * scale / 2.0) * 2);
         size(reader, shape, width, height);
         int count = Math.max(1, (int)Math.round(length * FPS));
         int fade = length >= 2.0 ? (int)Math.round(Math.min(1.0, length * 0.15) * FPS) : 0;
         BufferedImage[] head = new BufferedImage[fade];

         try (Clip clip = new Clip(to, LOOP_WIDTH, LOOP_HEIGHT)) {
            frames(reader, width, height, LOOP_WIDTH, LOOP_HEIGHT, length, (index, picture) -> {
               int fading = index - (count - fade);
               if (index < fade) {
                  head[index] = picture.image();
               } else if (fading < 0 || fading >= fade) {
                  clip.add(picture.jpeg());
               } else {
                  clip.add(jpeg(blend(picture.image(), head[fading], (float)fading / fade)));
               }

               progress((double)index / count);
            });
            clip.finish();
         }
      }
   }

   // ---------------------------------------------------------------- pictures

   private interface FrameTarget {
      void frame(int index, Picture picture) throws Exception;
   }

   /** Width and height as the video is meant to be seen, upright and with square pixels. */
   private static final class Shape {
      double width;
      double height;

      static Shape of(Com reader) throws MediaException {
         select(reader, FIRST_VIDEO);
         PointerByReference out = new PointerByReference();
         reader.run("no picture in this file", 5, FIRST_VIDEO, 0, out);

         try (Com type = new Com(out.getValue())) {
            LongByReference packed = new LongByReference();
            type.run("the picture has no size", 8, FRAME_SIZE, packed);
            Shape shape = new Shape();
            shape.width = packed.getValue() >>> 32;
            shape.height = packed.getValue() & 0xFFFFFFFFL;
            Memory area = new Memory(16L);
            if (type.call(15, APERTURE, area, 16, null) >= 0 && area.getInt(8L) > 0 && area.getInt(12L) > 0) {
               shape.width = area.getInt(8L);
               shape.height = area.getInt(12L);
            }

            if (type.call(8, PIXEL_ASPECT, packed) >= 0 && packed.getValue() >>> 32 != 0L && (packed.getValue() & 0xFFFFFFFFL) != 0L) {
               shape.width *= (double)(packed.getValue() >>> 32) / (packed.getValue() & 0xFFFFFFFFL);
            }

            IntByReference turned = new IntByReference();
            if (type.call(7, ROTATION, turned) >= 0 && turned.getValue() % 180 != 0) {
               double w = shape.width;
               shape.width = shape.height;
               shape.height = w;
            }

            if (!(shape.width >= 1.0) || !(shape.height >= 1.0)) {
               throw new MediaException("the picture has no size", 0);
            }

            return shape;
         }
      }
   }

   /** Asks for the frames in this size, as plain red, green and blue. */
   private static void size(Com reader, Shape shape, int width, int height) throws MediaException {
      try (Com type = mediaType(VIDEO, RGB32)) {
         type.run("SetUINT64", 22, FRAME_SIZE, (long)width << 32 | height);
         // exactly the shape of the video, or Windows fills what the rounding left over with a black line
         type.run("SetUINT64", 22, PIXEL_ASPECT, Math.round(shape.width * height) << 32 | Math.round(shape.height * width));
         type.run("SetUINT32", 21, INTERLACE, 2);
         reader.run("Windows has no decoder for this picture", 7, FIRST_VIDEO, null, type.pointer);
      }
   }

   /** Reads the whole picture and hands it on at {@link #FPS} frames a second, whatever its own speed is. */
   private static void frames(Com reader, int width, int height, int cropWidth, int cropHeight, double length, FrameTarget target) throws Exception {
      int stride = width * 4;
      PointerByReference out = new PointerByReference();
      reader.run("GetCurrentMediaType", 6, FIRST_VIDEO, out);

      try (Com type = new Com(out.getValue())) {
         IntByReference value = new IntByReference();
         if (type.call(7, STRIDE, value) >= 0 && value.getValue() != 0) {
            stride = value.getValue();
         }
      }

      int count = Math.max(1, (int)Math.round(length * FPS));
      int written = 0;
      Picture current = null;
      IntByReference flags = new IntByReference();
      LongByReference time = new LongByReference();

      try {
         while (written < count) {
            out.setValue(null);
            reader.run("the picture can't be read", 9, FIRST_VIDEO, 0, null, flags, time, out);
            alive = System.nanoTime();
            if ((flags.getValue() & FLAG_ERROR) != 0) {
               throw new MediaException("the picture can't be read", 0);
            }

            if (out.getValue() != null) {
               Picture next = new Picture(new Com(out.getValue()), width, height, stride, cropWidth, cropHeight);
               // a frame is shown until the next one comes; of several for the same moment the last one counts
               int from = (int)Math.round(time.getValue() / TICKS * FPS);
               if (current != null) {
                  while (written < Math.min(from, count)) {
                     target.frame(written++, current);
                  }

                  current.close();
               }

               current = next;
            }

            if ((flags.getValue() & FLAG_END) != 0) {
               break;
            }
         }

         if (current == null) {
            throw new MediaException("no picture in this file", 0);
         }

         while (written < count) {
            target.frame(written++, current);
         }
      } finally {
         if (current != null) {
            current.close();
         }
      }
   }

   /** One frame; its pixels are only fetched when somebody wants them. */
   private static final class Picture implements AutoCloseable {
      private final Com sample;
      private final int width;
      private final int height;
      private final int stride;
      private final int cropWidth;
      private final int cropHeight;
      private BufferedImage image;
      private byte[] jpeg;
      private Future<byte[]> packed;

      Picture(Com sample, int width, int height, int stride, int cropWidth, int cropHeight) {
         this.sample = sample;
         this.width = width;
         this.height = height;
         this.stride = stride;
         this.cropWidth = cropWidth;
         this.cropHeight = cropHeight;
      }

      BufferedImage image() throws MediaException {
         if (this.image == null) {
            PointerByReference out = new PointerByReference();
            this.sample.run("ConvertToContiguousBuffer", 41, out);

            try (Com buffer = new Com(out.getValue())) {
               PointerByReference bytes = new PointerByReference();
               IntByReference size = new IntByReference();
               buffer.run("Lock", 3, bytes, null, size);

               try {
                  int row = Math.abs(this.stride);
                  if (row < this.width * 4 || size.getValue() < row * (this.height - 1) + this.width * 4) {
                     throw new MediaException("a frame of another size", 0);
                  }

                  BufferedImage made = new BufferedImage(this.cropWidth, this.cropHeight, BufferedImage.TYPE_INT_RGB);
                  int[] pixels = ((DataBufferInt)made.getRaster().getDataBuffer()).getData();
                  int left = (this.width - this.cropWidth) / 2;
                  int top = (this.height - this.cropHeight) / 2;

                  for (int y = 0; y < this.cropHeight; y++) {
                     // a negative stride means that the bottom row comes first
                     int line = this.stride < 0 ? this.height - 1 - (top + y) : top + y;
                     bytes.getValue().read((long)line * row + left * 4L, pixels, y * this.cropWidth, this.cropWidth);
                  }

                  this.image = made;
               } finally {
                  buffer.call(4);
               }
            }
         }

         return this.image;
      }

      byte[] jpeg() throws IOException, MediaException {
         if (this.jpeg == null) {
            this.jpeg = WinVideo.jpeg(this.image());
         }

         return this.jpeg;
      }

      /** The same, but made beside; a frame that is seen for longer is made only once. */
      Future<byte[]> jpeg(ExecutorService packers) throws MediaException {
         if (this.packed == null) {
            BufferedImage image = this.image();
            this.packed = packers.submit(() -> WinVideo.jpeg(image));
         }

         return this.packed;
      }

      @Override
      public void close() {
         this.sample.close();
      }
   }

   private static final ThreadLocal<ImageWriter> JPEG = ThreadLocal.withInitial(() -> ImageIO.getImageWritersByFormatName("jpeg").next());

   private static byte[] jpeg(BufferedImage image) throws IOException {
      ImageWriter jpegWriter = JPEG.get();
      ImageWriteParam param = jpegWriter.getDefaultWriteParam();
      param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
      param.setCompressionQuality(0.85F);
      ByteArrayOutputStream bytes = new ByteArrayOutputStream(32768);

      try (MemoryCacheImageOutputStream out = new MemoryCacheImageOutputStream(bytes)) {
         jpegWriter.setOutput(out);
         jpegWriter.write(null, new IIOImage(image, null, null), param);
      }

      return bytes.toByteArray();
   }

   private static BufferedImage cover(BufferedImage image, int width, int height) {
      double scale = Math.max((double)width / image.getWidth(), (double)height / image.getHeight());
      int w = (int)Math.ceil(image.getWidth() * scale);
      int h = (int)Math.ceil(image.getHeight() * scale);
      BufferedImage made = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = made.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      g.drawImage(image, (width - w) / 2, (height - h) / 2, w, h, null);
      g.dispose();
      return made;
   }

   private static BufferedImage blend(BufferedImage from, BufferedImage to, float part) {
      int[] a = ((DataBufferInt)from.getRaster().getDataBuffer()).getData();
      int[] b = ((DataBufferInt)to.getRaster().getDataBuffer()).getData();
      BufferedImage made = new BufferedImage(from.getWidth(), from.getHeight(), BufferedImage.TYPE_INT_RGB);
      int[] c = ((DataBufferInt)made.getRaster().getDataBuffer()).getData();
      int t = Math.round(part * 256.0F);

      for (int i = 0; i < c.length; i++) {
         int red = (a[i] >> 16 & 255) * (256 - t) + (b[i] >> 16 & 255) * t >> 8;
         int green = (a[i] >> 8 & 255) * (256 - t) + (b[i] >> 8 & 255) * t >> 8;
         int blue = (a[i] & 255) * (256 - t) + (b[i] & 255) * t >> 8;
         c[i] = red << 16 | green << 8 | blue;
      }

      return made;
   }

   /** The file the iPod plays frames from: a header, the size of every frame, then the frames, all of them jpegs. */
   private static final class Clip implements AutoCloseable {
      private final Path file;
      private final Path data;
      private final OutputStream out;
      private final int width;
      private final int height;
      private int[] sizes = new int[1024];
      private int count;

      Clip(Path file, int width, int height) throws IOException {
         this.file = file;
         this.data = file.resolveSibling(file.getFileName() + ".data.tmp");
         this.out = new BufferedOutputStream(Files.newOutputStream(this.data), 1 << 18);
         this.width = width;
         this.height = height;
      }

      void add(byte[] jpeg) throws IOException {
         if (this.count == this.sizes.length) {
            this.sizes = Arrays.copyOf(this.sizes, this.count * 2);
         }

         this.sizes[this.count++] = jpeg.length;
         this.out.write(jpeg);
      }

      void finish() throws IOException {
         this.out.close();

         try (DataOutputStream to = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(this.file), 65536))) {
            to.writeInt(MAGIC);
            to.writeInt(this.count);
            to.writeInt(this.width);
            to.writeInt(this.height);
            to.writeInt(FPS * 1000);

            for (int i = 0; i < this.count; i++) {
               to.writeInt(this.sizes[i]);
            }

            Files.copy(this.data, to);
         }
      }

      @Override
      public void close() throws IOException {
         this.out.close();
         Files.deleteIfExists(this.data);
      }
   }

   // ---------------------------------------------------------------- sound

   /** The video's sound as an mp3, or silence of the same length if it has none. share: how much of the whole task this is. */
   private static void sound(String video, Path to, double length, double share) throws MediaException {
      try (Com reader = reader(video); Mp3 mp3 = new Mp3(to)) {
         if (select(reader, FIRST_AUDIO)) {
            try (Com type = pcm()) {
               reader.run("Windows has no decoder for this sound", 7, FIRST_AUDIO, null, type.pointer);
            }

            PointerByReference out = new PointerByReference();
            PointerByReference bytes = new PointerByReference();
            IntByReference flags = new IntByReference();
            IntByReference size = new IntByReference();
            LongByReference time = new LongByReference();

            do {
               out.setValue(null);
               reader.run("the sound can't be read", 9, FIRST_AUDIO, 0, null, flags, time, out);
               if ((flags.getValue() & FLAG_ERROR) != 0) {
                  throw new MediaException("the sound can't be read", 0);
               }

               if (out.getValue() != null) {
                  try (Com sample = new Com(out.getValue())) {
                     sample.run("ConvertToContiguousBuffer", 41, out);

                     try (Com buffer = new Com(out.getValue())) {
                        buffer.run("Lock", 3, bytes, null, size);

                        try {
                           // sound that starts late, or has a hole in it, stays in step with the picture
                           long missing = Math.round(time.getValue() / TICKS * RATE) - mp3.frames;
                           if (missing > RATE / 20) {
                              mp3.silence(Math.min(missing, Math.round((length + 1.0) * RATE)));
                           }

                           mp3.add(bytes.getValue(), size.getValue());
                        } finally {
                           buffer.call(4);
                        }
                     }
                  }
               }

               progress(Math.min(share, share * time.getValue() / TICKS / Math.max(0.1, length)));
            } while ((flags.getValue() & FLAG_END) == 0);
         }

         // a sound that ends early would end the video as well
         long missing = Math.round(length * RATE) - mp3.frames;
         if (missing > 0L) {
            mp3.silence(missing);
         }

         mp3.finish();
      }
   }

   private static Com pcm() throws MediaException {
      Com type = mediaType(AUDIO, PCM);
      type.run("SetUINT32", 21, CHANNELS, 2);
      type.run("SetUINT32", 21, SAMPLE_RATE, RATE);
      type.run("SetUINT32", 21, BITS, 16);
      type.run("SetUINT32", 21, BLOCK_ALIGN, 4);
      type.run("SetUINT32", 21, BYTES_PER_SECOND, RATE * 4);
      type.run("SetUINT32", 21, INDEPENDENT, 1);
      return type;
   }

   /** Writes an mp3 with the encoder that comes with Windows. */
   private static final class Mp3 implements AutoCloseable {
      private final Com writer;
      private final int stream;
      long frames;

      Mp3(Path to) throws MediaException {
         PointerByReference out = new PointerByReference();
         check("MFCreateSinkWriterFromURL", NativeLibrary.getInstance("mfreadwrite").getFunction("MFCreateSinkWriterFromURL").invokeInt(new Object[]{new WString(to.toString()), null, null, out}));
         this.writer = new Com(out.getValue());
         IntByReference index = new IntByReference();

         try (Com format = format(); Com input = pcm()) {
            this.writer.run("AddStream", 3, format.pointer, index);
            this.stream = index.getValue();
            this.writer.run("SetInputMediaType", 4, this.stream, input.pointer, null);
         }

         this.writer.run("BeginWriting", 5);
      }

      /** The stereo format nearest to 192 kbit/s among those that the encoder offers. */
      private static Com format() throws MediaException {
         PointerByReference out = new PointerByReference();
         check("Windows has no mp3 encoder", NativeLibrary.getInstance("mf").getFunction("MFTranscodeGetAudioOutputAvailableTypes").invokeInt(new Object[]{MP3, 0x3F, null, out}));

         try (Com list = new Com(out.getValue())) {
            IntByReference value = new IntByReference();
            list.run("GetElementCount", 3, value);
            int count = value.getValue();
            Com best = null;
            int bestAway = Integer.MAX_VALUE;

            for (int i = 0; i < count; i++) {
               list.run("GetElement", 4, i, out);
               Com type = new Com(out.getValue());
               int away = number(type, CHANNELS) == 2 && number(type, SAMPLE_RATE) == RATE ? Math.abs(number(type, BYTES_PER_SECOND) - MP3_BYTES_PER_SECOND) : Integer.MAX_VALUE;
               if (away < bestAway) {
                  if (best != null) {
                     best.close();
                  }

                  best = type;
                  bestAway = away;
               } else {
                  type.close();
               }
            }

            if (best == null) {
               throw new MediaException("Windows has no mp3 encoder", 0);
            }

            return best;
         }
      }

      void silence(long frames) throws MediaException {
         Memory nothing = new Memory(RATE * 4L);
         nothing.clear();

         for (long left = frames; left > 0L; left -= RATE) {
            this.add(nothing, (int)Math.min(left, RATE) * 4);
            alive = System.nanoTime();
         }
      }

      void add(Pointer from, int length) throws MediaException {
         if (length < 4) {
            return;
         }

         PointerByReference out = new PointerByReference();
         check("MFCreateSample", plat("MFCreateSample", out));

         try (Com sample = new Com(out.getValue())) {
            check("MFCreateMemoryBuffer", plat("MFCreateMemoryBuffer", length, out));

            try (Com buffer = new Com(out.getValue())) {
               PointerByReference bytes = new PointerByReference();
               buffer.run("Lock", 3, bytes, null, null);
               bytes.getValue().write(0L, from.getByteArray(0L, length), 0, length);
               buffer.call(4);
               buffer.run("SetCurrentLength", 6, length);
               sample.run("AddBuffer", 42, buffer.pointer);
            }

            int added = length / 4;
            sample.run("SetSampleTime", 36, Math.round(this.frames * TICKS / RATE));
            sample.run("SetSampleDuration", 38, Math.round(added * TICKS / RATE));
            this.writer.run("the sound can't be written", 6, this.stream, sample.pointer);
            this.frames += added;
         }
      }

      void finish() throws MediaException {
         this.writer.run("the sound can't be finished", 11);
      }

      @Override
      public void close() {
         this.writer.close();
      }
   }

   // ---------------------------------------------------------------- Media Foundation

   private static Com reader(String video) throws MediaException {
      PointerByReference out = new PointerByReference();
      check("MFCreateAttributes", plat("MFCreateAttributes", out, 1));

      try (Com options = new Com(out.getValue())) {
         options.run("SetUINT32", 21, SCALE_AND_CONVERT, 1);
         check("Windows can't open this file", NativeLibrary.getInstance("mfreadwrite").getFunction("MFCreateSourceReaderFromURL").invokeInt(new Object[]{new WString(video), options.pointer, out}));
         return new Com(out.getValue());
      }
   }

   /** Reads only this stream; false if the file has no such stream. */
   private static boolean select(Com reader, int stream) throws MediaException {
      reader.run("SetStreamSelection", 4, ALL_STREAMS, 0);
      return reader.call(4, stream, 1) >= 0;
   }

   private static double length(Com reader) throws MediaException {
      Memory value = new Memory(24L);
      value.clear();
      reader.run("the length isn't known", 12, WHOLE_FILE, DURATION, value);
      double seconds = value.getLong(8L) / TICKS;
      if (!(seconds > 0.0)) {
         throw new MediaException("the length isn't known", 0);
      }

      return seconds;
   }

   private static Com mediaType(Pointer major, Pointer sub) throws MediaException {
      PointerByReference out = new PointerByReference();
      check("MFCreateMediaType", plat("MFCreateMediaType", out));
      Com type = new Com(out.getValue());
      type.run("SetGUID", 24, MAJOR_TYPE, major);
      type.run("SetGUID", 24, SUBTYPE, sub);
      return type;
   }

   private static int number(Com attributes, Pointer key) {
      IntByReference value = new IntByReference();
      return attributes.call(7, key, value) >= 0 ? value.getValue() : 0;
   }

   private static int plat(String function, Object... args) {
      return NativeLibrary.getInstance("mfplat").getFunction(function).invokeInt(args);
   }

   static void check(String what, int result) throws MediaException {
      if (result < 0) {
         throw new MediaException(what, result);
      }
   }

   static Pointer guid(String text) {
      String hex = text.replace("-", "");
      Memory memory = new Memory(16L);
      memory.setInt(0L, (int)Long.parseLong(hex.substring(0, 8), 16));
      memory.setShort(4L, (short)Integer.parseInt(hex.substring(8, 12), 16));
      memory.setShort(6L, (short)Integer.parseInt(hex.substring(12, 16), 16));

      for (int i = 8; i < 16; i++) {
         memory.setByte(i, (byte)Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16));
      }

      return memory;
   }

   /** A COM object; its functions are called by their place in its table. */
   static final class Com implements AutoCloseable {
      final Pointer pointer;

      Com(Pointer pointer) {
         this.pointer = pointer;
      }

      int call(int place, Object... args) {
         Object[] all = new Object[args.length + 1];
         all[0] = this.pointer;
         System.arraycopy(args, 0, all, 1, args.length);
         return Function.getFunction(this.pointer.getPointer(0L).getPointer((long)place * Native.POINTER_SIZE)).invokeInt(all);
      }

      void run(String what, int place, Object... args) throws MediaException {
         check(what, this.call(place, args));
      }

      @Override
      public void close() {
         this.call(2);
      }
   }

   static final class MediaException extends Exception {
      MediaException(String what, int result) {
         super(result == 0 ? what : what + String.format(Locale.ROOT, " (0x%08X)", result));
      }
   }
}
