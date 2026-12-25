package dev.ipodmod.client;

import com.mojang.logging.LogUtils;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Photos that the game can't read itself: .heic from phones and .webp from the internet. The first time that one is looked at, a .png is
 * made of it in ipod_cache, by ffmpeg or by what Windows brings along; it takes about a second.
 */
final class PhotoCache {
   private static final Logger LOG = LogUtils.getLogger();
   /** What the made pictures may take up; those that weren't looked at for the longest time go first. */
   private static final long ROOM = 256L << 20;
   /** No side of a made picture is much longer; the iPod shows none larger than this. */
   private static final int SIDE = 1024;

   private PhotoCache() {
   }

   /** What is in the file counts, not its ending: many a .jpg from the internet is a .webp. */
   static boolean needed(byte[] data) {
      return webp(data) || Heif.is(data);
   }

   private static boolean webp(byte[] data) {
      return data.length > 16 && is(data, 0, "RIFF") && is(data, 8, "WEBP");
   }

   private static boolean is(byte[] data, int at, String name) {
      return data.length >= at + 4 && new String(data, at, 4, StandardCharsets.ISO_8859_1).equals(name);
   }

   /** The photo as a .png, upright. */
   static byte[] png(Path photo, byte[] data) throws Exception {
      Path root = FMLPaths.GAMEDIR.get().resolve("ipod_cache").resolve("photos");
      Path made = VideoCache.cacheDir(root, photo);
      made = made.resolveSibling(made.getFileName() + ".png");
      if (Files.isRegularFile(made)) {
         try {
            Files.setLastModifiedTime(made, FileTime.fromMillis(System.currentTimeMillis()));
         } catch (IOException e) {
         }

         return Files.readAllBytes(made);
      }

      long begun = System.nanoTime();
      Files.createDirectories(root);
      Path temp = made.resolveSibling(made.getFileName() + ".tmp.png");

      try {
         make(data, temp);
         Files.move(temp, made, StandardCopyOption.REPLACE_EXISTING);
      } finally {
         Files.deleteIfExists(temp);
      }

      LOG.info("iPod: {} made readable in {} ms", photo.getFileName(), (System.nanoTime() - begun) / 1000000L);
      SoundCache.tidy(root, ROOM, made);
      return Files.readAllBytes(made);
   }

   private static void make(byte[] data, Path to) throws Exception {
      Ffmpeg ffmpeg = Ffmpeg.find();
      Heif heif = null;
      Exception why = null;
      if (Heif.is(data)) {
         try {
            heif = Heif.read(data);
            if (ffmpeg != null) {
               tiles(ffmpeg, heif, to);
               return;
            }
         } catch (IOException e) {
            why = e;
            LOG.warn("iPod: the tiles of a photo don't come out: {}", e.toString());
         }
      }

      // under a name of its own, as the photo's may be wrong, or one that a program can't be told
      Path source = to.resolveSibling(to.getFileName() + (webp(data) ? ".webp" : ".heic"));

      try {
         Files.write(source, webp(data) ? firstPicture(data) : data);
         if (ffmpeg != null && heif == null) {
            List<String> args = new ArrayList<>(List.of("-hide_banner", "-y"));
            if (webp(data)) {
               args.addAll(List.of("-f", "webp_pipe"));
            }

            String size = "scale='min(" + SIDE + ",iw)':'min(" + SIDE + ",ih)':force_original_aspect_ratio=decrease";
            args.addAll(List.of("-i", source.toString(), "-frames:v", "1", "-vf", size, to.toString()));
            int code = VideoCache.run(ffmpeg, args, line -> {});
            if (code == 0 && Files.isRegularFile(to) && Files.size(to) > 64L) {
               return;
            }

            why = new VideoCache.Problem("ipodmod.error.picture", code);
         }

         if (VideoTool.available()) {
            try {
               VideoTool.run("picture", source, to, part -> {});
            } catch (Exception e) {
               throw why != null ? why : e; // not "it needs ffmpeg" if that couldn't read it either
            }

            if (heif != null) {
               upright(to, heif);
            }
         } else {
            throw why != null ? why : new VideoCache.Problem("ipodmod.error.no_ffmpeg");
         }
      } finally {
         Files.deleteIfExists(source);
      }
   }

   /** Reads the tiles of a .heic as a video and puts them together. */
   private static void tiles(Ffmpeg ffmpeg, Heif heif, Path to) throws Exception {
      int part = 1;

      while (Math.max(heif.width, heif.height) / (part * 2) >= SIDE) {
         part *= 2;
      }

      int tw = Math.max(1, heif.tileWidth / part);
      int th = Math.max(1, heif.tileHeight / part);
      int width = Math.max(1, Math.min(heif.width / part, tw * heif.columns));
      int height = Math.max(1, Math.min(heif.height / part, th * heif.rows));
      Path stream = to.resolveSibling(to.getFileName() + ".hevc");
      Path points = to.resolveSibling(to.getFileName() + ".rgb");

      try {
         Files.write(stream, heif.stream());
         StringBuilder said = new StringBuilder();
         int code = VideoCache.run(
            ffmpeg,
            List.of(
               // the tiles are one after the other, but ffmpeg takes them for the same moment and would leave most of them out
               "-hide_banner", "-y", "-r", "25", "-f", "hevc", "-i", stream.toString(), "-an", "-vf",
               "setpts=N/25/TB,scale=" + tw + ":" + th + ":flags=area", "-pix_fmt", "rgb24", "-f", "rawvideo", points.toString()
            ),
            line -> {
               if (said.length() < 2000) {
                  said.append(line).append('\n');
               }
            }
         );
         long size = (long)tw * th * 3L * heif.count();
         if (code != 0 || !Files.isRegularFile(points) || Files.size(points) != size) {
            throw new IOException("ffmpeg " + code + ", " + (Files.isRegularFile(points) ? Files.size(points) : 0L) + " of " + size + " bytes: " + said);
         }

         byte[] rgb = Files.readAllBytes(points);
         BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
         int[] pixels = ((DataBufferInt)image.getRaster().getDataBuffer()).getData();

         for (int y = 0; y < height; y++) {
            int row = y / th;

            for (int x = 0; x < width; x++) {
               int at = (((row * heif.columns + x / tw) * th + y % th) * tw + x % tw) * 3;
               pixels[y * width + x] = (rgb[at] & 255) << 16 | (rgb[at + 1] & 255) << 8 | rgb[at + 2] & 255;
            }
         }

         write(turned(image, heif.turns), to);
      } finally {
         Files.deleteIfExists(stream);
         Files.deleteIfExists(points);
      }
   }

   /** Windows leaves it to the program to turn a .heic, but if it lies the way it should already, it was done. */
   private static void upright(Path picture, Heif heif) throws IOException {
      if (!heif.turns.isEmpty()) {
         BufferedImage image = ImageIO.read(picture.toFile());
         boolean quarter = heif.turns.contains(Heif.Turn.LEFT) != heif.turns.contains(Heif.Turn.RIGHT);
         if (image != null && !(quarter && heif.width != heif.height && heif.width > heif.height != image.getWidth() > image.getHeight())) {
            write(turned(image, heif.turns), picture);
         }
      }
   }

   static BufferedImage turned(BufferedImage image, List<Heif.Turn> turns) {
      for (Heif.Turn turn : turns) {
         int w = image.getWidth();
         int h = image.getHeight();
         boolean quarter = turn == Heif.Turn.LEFT || turn == Heif.Turn.RIGHT;
         // where the point (x, y) goes: x' = a x + c y + e, y' = b x + d y + f
         AffineTransform where = switch (turn) {
            case LEFT -> new AffineTransform(0, -1, 1, 0, 0, w);
            case RIGHT -> new AffineTransform(0, 1, -1, 0, h, 0);
            case HALF -> new AffineTransform(-1, 0, 0, -1, w, h);
            case TOP_TO_BOTTOM -> new AffineTransform(1, 0, 0, -1, 0, h);
            case LEFT_TO_RIGHT -> new AffineTransform(-1, 0, 0, 1, w, 0);
         };
         BufferedImage made = new BufferedImage(quarter ? h : w, quarter ? w : h, image.getType());
         Graphics2D g = made.createGraphics();
         g.drawImage(image, where, null);
         g.dispose();
         image = made;
      }

      return image;
   }

   private static void write(BufferedImage image, Path to) throws IOException {
      if (!ImageIO.write(image, "png", to.toFile())) {
         throw new IOException("the .png can't be written");
      }
   }

   /** The first picture of a .webp that moves as one that doesn't: many programs can only read those. */
   private static byte[] firstPicture(byte[] data) throws IOException {
      for (int at = 12; at + 8 <= data.length; ) {
         int length = length(data, at + 4);
         if (length < 0 || length > data.length - at - 8) {
            break;
         }

         if (is(data, at, "ANMF") && length > 24) {
            int from = at + 8;
            ByteArrayOutputStream body = new ByteArrayOutputStream(length + 32);
            if (is(data, from + 16, "ALPH")) {
               // the size in this chunk is written the same way as in the one of the frame
               body.write(new byte[]{'V', 'P', '8', 'X', 10, 0, 0, 0, 16, 0, 0, 0});
               body.write(data, from + 6, 6);
            }

            body.write(data, from + 16, length - 16);
            ByteArrayOutputStream out = new ByteArrayOutputStream(body.size() + 12);
            int size = body.size() + 4;
            out.write(new byte[]{'R', 'I', 'F', 'F', (byte)size, (byte)(size >> 8), (byte)(size >> 16), (byte)(size >> 24), 'W', 'E', 'B', 'P'});
            body.writeTo(out);
            return out.toByteArray();
         }

         at += 8 + length + (length & 1);
      }

      return data;
   }

   private static int length(byte[] data, int at) {
      return data[at] & 255 | (data[at + 1] & 255) << 8 | (data[at + 2] & 255) << 16 | (data[at + 3] & 255) << 24;
   }

   /** What the player is told about a photo that can't be shown. */
   @Nullable
   static Component reason(Exception e) {
      return e instanceof VideoCache.Problem ? VideoCache.Problem.of(e) : null;
   }
}
