package dev.ipodmod.client;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import org.w3c.dom.NodeList;

/** A moving .gif, read one picture after the other and over again: as a whole it could take up hundreds of megabytes. */
final class GifFrames {
   private static final int LARGEST = 4096;
   private final byte[] file;
   private final ImageReader reader;
   private final BufferedImage canvas;
   /** What was there before a picture that is to be taken away again. */
   @Nullable
   private BufferedImage before;
   private final BufferedImage small;
   private int next;
   private String after = "none";
   private int[] place = new int[4];
   /** How long the picture that was read last stays. */
   private long delayNanos;

   private GifFrames(byte[] file, ImageReader reader, int width, int height, int maxSide) {
      this.file = file;
      this.reader = reader;
      this.canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
      float scale = Math.min(1.0F, (float)maxSide / Math.max(width, height));
      this.small = scale == 1.0F
         ? this.canvas
         : new BufferedImage(Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale)), BufferedImage.TYPE_INT_ARGB);
   }

   /** null if it isn't a .gif or has only one picture. */
   @Nullable
   static GifFrames open(byte[] file, int maxSide) throws IOException {
      if (file.length < 13 || file[0] != 'G' || file[1] != 'I' || file[2] != 'F') {
         return null;
      }

      int width = file[6] & 255 | (file[7] & 255) << 8;
      int height = file[8] & 255 | (file[9] & 255) << 8;
      if (width == 0 || height == 0 || width > LARGEST || height > LARGEST) {
         return null;
      }

      ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
      reader.setInput(new MemoryCacheImageInputStream(new ByteArrayInputStream(file)));
      if (reader.getNumImages(true) < 2) {
         reader.dispose();
         return null;
      }

      return new GifFrames(file, reader, width, height, maxSide);
   }

   int width() {
      return this.small.getWidth();
   }

   int height() {
      return this.small.getHeight();
   }

   long delayNanos() {
      return this.delayNanos;
   }

   /** The next picture as RGBA; whoever gets it has to free it. */
   ByteBuffer read() throws IOException {
      BufferedImage part;
      IIOMetadataNode about;

      try {
         part = this.reader.read(this.next);
         about = (IIOMetadataNode)this.reader.getImageMetadata(this.next).getAsTree("javax_imageio_gif_image_1.0");
      } catch (IndexOutOfBoundsException end) {
         if (this.next == 0) {
            throw new IOException("no picture", end);
         }

         this.reader.setInput(new MemoryCacheImageInputStream(new ByteArrayInputStream(this.file)));
         this.next = 0;
         this.after = "none";
         this.before = null;
         this.clear(0, 0, this.canvas.getWidth(), this.canvas.getHeight());
         return this.read();
      }

      this.next++;
      if (this.after.equals("restoreToBackgroundColor")) {
         this.clear(this.place[0], this.place[1], this.place[2], this.place[3]);
      } else if (this.after.equals("restoreToPrevious") && this.before != null) {
         this.before.copyData(this.canvas.getRaster());
      }

      int left = number(about, "ImageDescriptor", "imageLeftPosition", 0);
      int top = number(about, "ImageDescriptor", "imageTopPosition", 0);
      int hundredths = number(about, "GraphicControlExtension", "delayTime", 10);
      this.after = text(about, "GraphicControlExtension", "disposalMethod", "none");
      this.place = new int[]{left, top, part.getWidth(), part.getHeight()};
      this.delayNanos = (hundredths < 2 ? 10 : hundredths) * 10000000L; // like browsers: such short times are not meant
      if (this.after.equals("restoreToPrevious")) {
         if (this.before == null) {
            this.before = new BufferedImage(this.canvas.getWidth(), this.canvas.getHeight(), BufferedImage.TYPE_INT_ARGB);
         }

         this.canvas.copyData(this.before.getRaster());
      }

      Graphics2D g = this.canvas.createGraphics();
      g.drawImage(part, left, top, null);
      g.dispose();
      if (this.small != this.canvas) {
         Graphics2D s = this.small.createGraphics();
         s.setComposite(AlphaComposite.Src);
         s.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
         s.drawImage(this.canvas, 0, 0, this.small.getWidth(), this.small.getHeight(), null);
         s.dispose();
      }

      int[] argb = ((DataBufferInt)this.small.getRaster().getDataBuffer()).getData();
      ByteBuffer out = MemoryUtil.memAlloc(argb.length * 4);

      for (int i = 0; i < argb.length; i++) {
         int c = argb[i];
         out.put(i * 4, (byte)(c >> 16)).put(i * 4 + 1, (byte)(c >> 8)).put(i * 4 + 2, (byte)c).put(i * 4 + 3, (byte)(c >>> 24));
      }

      return out;
   }

   private void clear(int x, int y, int w, int h) {
      Graphics2D g = this.canvas.createGraphics();
      g.setComposite(AlphaComposite.Clear);
      g.fillRect(x, y, w, h);
      g.dispose();
   }

   private static int number(IIOMetadataNode in, String node, String name, int otherwise) {
      String s = text(in, node, name, "");
      return s.isEmpty() ? otherwise : Integer.parseInt(s);
   }

   private static String text(IIOMetadataNode in, String node, String name, String otherwise) {
      NodeList found = in.getElementsByTagName(node);
      String s = found.getLength() == 0 ? "" : ((IIOMetadataNode)found.item(0)).getAttribute(name);
      return s.isEmpty() ? otherwise : s;
   }
}
