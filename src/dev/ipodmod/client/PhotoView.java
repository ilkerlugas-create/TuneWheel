package dev.ipodmod.client;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;

/** The photo that is looked at, as a texture: upright as it was taken, and moving if it is a .gif that does. */
final class PhotoView {
   private static final Logger LOG = LogUtils.getLogger();
   /** How far a moving picture may be behind before it goes on from where it is. */
   private static final long LATE = 100000000L;
   private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "iPod photo loader");
      t.setDaemon(true);
      t.setPriority(4);
      return t;
   });
   /** How often it is looked whether there is another photo under the same name now. */
   private static final long LOOK_EVERY = 1000000000L;
   /** Those that can't be shown, with the reason if there is one to tell. */
   private static final Map<PhotoView.Photo, Optional<Component>> BROKEN = new ConcurrentHashMap<>();
   private static final Map<Path, PhotoView.Seen> SEEN = new ConcurrentHashMap<>();
   static final PhotoView HAND = new PhotoView("hand", 512);
   static final PhotoView SCREEN = new PhotoView("screen", 1024);
   final ResourceLocation texture;
   final ResourceLocation blur;
   private final int maxSide;
   @Nullable
   private PhotoView.Photo loaded;
   @Nullable
   private volatile PhotoView.Photo wanted;
   private final AtomicReference<PhotoView.Decoded> done = new AtomicReference<>();
   int width;
   int height;
   @Nullable
   private RawTexture picture;
   @Nullable
   private volatile GifFrames moving;
   private final AtomicReference<PhotoView.Frame> next = new AtomicReference<>();
   private boolean asked;
   private long changeAt;
   /** How many pictures of a moving one were shown. */
   int changes;

   private PhotoView(String name, int maxSide) {
      this.texture = new ResourceLocation("ipodmod", "dynamic/ipod_photo_" + name);
      this.blur = new ResourceLocation("ipodmod", "dynamic/ipod_photo_" + name + "_blur");
      this.maxSide = maxSide;
   }

   boolean ready() {
      return this.loaded != null;
   }

   static boolean broken(Path file) {
      return BROKEN.containsKey(now(file));
   }

   /** The file as it is now, or as it was the last time if it can't be reached. */
   private static PhotoView.Photo now(Path file) {
      PhotoView.Seen seen = SEEN.get(file);
      long time = System.nanoTime();
      if (seen != null && time - seen.at < LOOK_EVERY) {
         return seen.photo;
      }

      PhotoView.Photo photo = seen == null ? new PhotoView.Photo(file, -1L, 0L) : seen.photo;

      try {
         BasicFileAttributes about = Files.readAttributes(file, BasicFileAttributes.class);
         photo = new PhotoView.Photo(file, about.size(), about.lastModifiedTime().toMillis());
      } catch (IOException e) {
         // it was moved away; the page that shows it finds that out itself
      }

      SEEN.put(file, new PhotoView.Seen(photo, time));
      return photo;
   }

   static String brokenText(Path file) {
      String broken = Component.m_237115_("ipodmod.ui.photo_broken").getString();
      return BROKEN.getOrDefault(now(file), Optional.empty()).map(why -> broken + ": " + why.getString()).orElse(broken);
   }

   /** Called for every frame in which the photo is drawn. true: the texture shows this photo. */
   boolean load(Path file) {
      PhotoView.Photo photo = now(file);
      PhotoView.Decoded got = this.done.getAndSet(null);
      if (got != null) {
         if (got.photo.equals(this.wanted)) {
            this.show(got);
         }

         got.free();
      }

      if (photo.equals(this.loaded)) {
         this.move();
         return true;
      }

      if (!photo.equals(this.wanted) && !BROKEN.containsKey(photo)) {
         this.wanted = photo;
         WORKER.execute(() -> {
            if (photo.equals(this.wanted)) {
               PhotoView.Decoded read = decode(photo, this.maxSide);
               if (read != null) {
                  PhotoView.Decoded old = this.done.getAndSet(read);
                  if (old != null) {
                     old.free();
                  }
               }
            }
         });
      }

      return false;
   }

   private void show(PhotoView.Decoded d) {
      this.still();
      TextureManager textures = Minecraft.m_91087_().m_91097_();
      if (this.loaded != null) {
         textures.m_118513_(this.texture);
         textures.m_118513_(this.blur);
      }

      this.picture = new RawTexture(d.width, d.height);
      textures.m_118495_(this.texture, this.picture);
      this.picture.upload(d.pixels);
      RawTexture blurred = new RawTexture(Backdrop.size(d.width), Backdrop.size(d.height));
      textures.m_118495_(this.blur, blurred);
      blurred.upload(d.blur);
      this.width = d.width;
      this.height = d.height;
      this.loaded = d.photo;
      this.moving = d.moving;
      this.changes = 0;
      this.changeAt = System.nanoTime() + d.delay;
   }

   /** The next picture of a moving one, when it is time for it; it was read in advance. */
   private void move() {
      GifFrames gif = this.moving;
      if (gif == null || this.picture == null) {
         return;
      }

      PhotoView.Frame f = this.next.get();
      long now = System.nanoTime();
      if (f != null && (f.of != gif || now >= this.changeAt) && this.next.compareAndSet(f, null)) {
         if (f.of == gif) {
            this.picture.upload(f.pixels);
            this.changeAt = Math.max(this.changeAt, now - LATE) + f.delay;
            this.changes++;
            this.asked = false;
         }

         f.free();
      }

      if (!this.asked) {
         this.asked = true;
         WORKER.execute(() -> {
            if (this.moving == gif) {
               try {
                  PhotoView.Frame old = this.next.getAndSet(new PhotoView.Frame(gif, gif.read(), gif.delayNanos()));
                  if (old != null) {
                     old.free();
                  }
               } catch (IOException | RuntimeException e) {
                  LOG.warn("iPod: a moving photo stops here: {}", e.toString());
               }
            }
         });
      }
   }

   private void still() {
      this.moving = null;
      this.asked = false;
      PhotoView.Frame f = this.next.getAndSet(null);
      if (f != null) {
         f.free();
      }
   }

   void release() {
      this.still();
      this.picture = null;
      if (this.loaded != null) {
         Minecraft.m_91087_().m_91097_().m_118513_(this.texture);
         Minecraft.m_91087_().m_91097_().m_118513_(this.blur);
         this.loaded = null;
      }

      this.wanted = null;
      PhotoView.Decoded got = this.done.getAndSet(null);
      if (got != null) {
         got.free();
      }
   }

   @Nullable
   private static PhotoView.Decoded decode(PhotoView.Photo photo, int maxSide) {
      Path file = photo.file;
      ByteBuffer raw = null;
      ByteBuffer full = null;

      try {
         byte[] data = Files.readAllBytes(file);
         boolean made = PhotoCache.needed(data);
         if (made) {
            data = PhotoCache.png(file, data);
         }

         PhotoView.Decoded gif = made ? null : moving(photo, data, maxSide);
         if (gif != null) {
            return gif;
         }

         raw = MemoryUtil.memAlloc(data.length);
         raw.put(data).flip();
         int w;
         int h;

         try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer pw = stack.mallocInt(1);
            IntBuffer ph = stack.mallocInt(1);
            IntBuffer channels = stack.mallocInt(1);
            full = STBImage.stbi_load_from_memory(raw, pw, ph, channels, 4);
            w = pw.get(0);
            h = ph.get(0);
         }

         if (full == null || w <= 0 || h <= 0) {
            LOG.warn("iPod photo unreadable: {} ({})", file, STBImage.stbi_failure_reason());
            BROKEN.put(photo, Optional.empty());
            return null;
         }

         float scale = Math.min(1.0F, (float)maxSide / Math.max(w, h));
         int sw = Math.max(1, Math.round(w * scale));
         int sh = Math.max(1, Math.round(h * scale));
         int turn = made ? 1 : Exif.orientation(data);
         boolean lying = turn >= 5;
         int dw = lying ? sh : sw;
         int dh = lying ? sw : sh;
         ByteBuffer small = MemoryUtil.memAlloc(dw * dh * 4);

         for (int y = 0; y < sh; y++) {
            int fromY = Math.min(h - 1, (int)(y / scale));
            int toY = Math.max(fromY + 1, Math.min(h, (int)((y + 1) / scale)));

            for (int x = 0; x < sw; x++) {
               int fromX = Math.min(w - 1, (int)(x / scale));
               int toX = Math.max(fromX + 1, Math.min(w, (int)((x + 1) / scale)));
               int step = Math.max(1, (toX - fromX) / 4);
               int r = 0;
               int g = 0;
               int b = 0;
               int a = 0;
               int n = 0;

               for (int v = fromY; v < toY; v += step) {
                  for (int u = fromX; u < toX; u += step) {
                     int at = (v * w + u) * 4;
                     r += full.get(at) & 255;
                     g += full.get(at + 1) & 255;
                     b += full.get(at + 2) & 255;
                     a += full.get(at + 3) & 255;
                     n++;
                  }
               }

               // where this point is when the photo is upright
               int ux = switch (turn) {
                  case 2, 3 -> sw - 1 - x;
                  case 5, 8 -> y;
                  case 6, 7 -> sh - 1 - y;
                  default -> x;
               };
               int uy = switch (turn) {
                  case 3, 4 -> sh - 1 - y;
                  case 5, 6 -> x;
                  case 7, 8 -> sw - 1 - x;
                  default -> y;
               };
               int to = (uy * dw + ux) * 4;
               small.put(to, (byte)(r / n));
               small.put(to + 1, (byte)(g / n));
               small.put(to + 2, (byte)(b / n));
               small.put(to + 3, (byte)(a / n));
            }
         }

         return new PhotoView.Decoded(photo, small, Backdrop.blur(small, dw, dh), dw, dh, null, 0L);
      } catch (Exception e) {
         LOG.warn("iPod photo failed: {}", file, e);
         BROKEN.put(photo, Optional.ofNullable(PhotoCache.reason(e)));
         return null;
      } finally {
         if (full != null) {
            STBImage.stbi_image_free(full);
         }

         if (raw != null) {
            MemoryUtil.memFree(raw);
         }
      }
   }

   @Nullable
   private static PhotoView.Decoded moving(PhotoView.Photo photo, byte[] data, int maxSide) {
      try {
         GifFrames gif = GifFrames.open(data, maxSide);
         if (gif != null) {
            ByteBuffer first = gif.read();
            return new PhotoView.Decoded(photo, first, Backdrop.blur(first, gif.width(), gif.height()), gif.width(), gif.height(), gif, gif.delayNanos());
         }
      } catch (IOException | RuntimeException e) {
         LOG.warn("iPod: {} doesn't move: {}", photo.file.getFileName(), e.toString()); // its first picture can still be shown
      }

      return null;
   }

   private record Frame(GifFrames of, ByteBuffer pixels, long delay) {
      void free() {
         MemoryUtil.memFree(this.pixels);
      }
   }

   /** A file as it was at some time: with another size or time it is another photo. */
   private record Photo(Path file, long size, long time) {
   }

   private record Seen(PhotoView.Photo photo, long at) {
   }

   private record Decoded(PhotoView.Photo photo, ByteBuffer pixels, ByteBuffer blur, int width, int height, @Nullable GifFrames moving, long delay) {
      void free() {
         MemoryUtil.memFree(this.pixels);
         MemoryUtil.memFree(this.blur);
      }
   }
}
