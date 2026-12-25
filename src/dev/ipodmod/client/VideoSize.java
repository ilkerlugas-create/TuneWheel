package dev.ipodmod.client;

import java.util.Locale;

/** How large the frames of a prepared video are. {@link WinVideo} asks here too, so nothing but plain Java may be used. */
final class VideoSize {
   static final int FPS = 24;
   /** About as large as the window shows a video on a usual screen; more would only take time and room. */
   private static final double WIDTH = 960.0;
   private static final double HEIGHT = 720.0;
   /** Long films are smaller, so that one of them takes up no more than about this. */
   private static final double BYTES = 3.0E9;
   private static final double BYTES_PER_POINT = 0.115;
   private static final double SMALLEST = 480.0 * 270.0;

   private VideoSize() {
   }

   /** How many points a frame may have, by the video's length and the free room on the disk. */
   private static double points(double seconds, long free) {
      double bytes = Math.min(BYTES, free / 4.0); // while they are written the frames are there twice
      return Math.max(SMALLEST, Math.min(WIDTH * HEIGHT, bytes / (BYTES_PER_POINT * FPS * Math.max(1.0, seconds))));
   }

   /** Width and height, both even, for a video that is meant to be seen in the given size: never larger than it is. */
   static int[] of(double width, double height, double seconds, long free) {
      double scale = Math.min(Math.min(1.0, Math.sqrt(points(seconds, free) / (width * height))), Math.min(WIDTH / width, HEIGHT / height));
      return new int[]{even(width * scale), even(height * scale)};
   }

   private static int even(double side) {
      return (int)Math.max(2L, Math.round(side / 2.0) * 2L);
   }

   /** The same for ffmpeg, which knows the size itself. */
   static String filter(double seconds, long free) {
      String scale = String.format(Locale.ROOT, "min(min(1,sqrt(%.0f/(iw*sar*ih))),min(%.0f/(iw*sar),%.0f/ih))", points(seconds, free), WIDTH, HEIGHT);
      return "fps=" + FPS + ",scale=w='max(2,2*round(iw*sar*" + scale + "/2))':h='max(2,2*round(ih*" + scale + "/2))'";
   }
}
