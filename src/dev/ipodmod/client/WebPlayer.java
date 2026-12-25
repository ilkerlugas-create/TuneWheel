package dev.ipodmod.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.NativeImage.Format;
import com.mojang.logging.LogUtils;
import com.sun.jna.NativeLibrary;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Spotify and Apple Music with the player's own account. The service's own web player runs in a window of its own, where the
 * player signs in and chooses the music, and which goes out of sight once a song plays; the iPod shows what plays and controls
 * it. {@link WinWeb}, a small program next to the game, looks after that window. The mod never sees the password or anything
 * else of the account.
 * <p>
 * There is one such window, and it belongs to the iPod that opened it last. All of this runs on the game's main thread, only
 * talking to the program doesn't.
 */
final class WebPlayer {
   enum Service {
      SPOTIFY("Spotify", "spotify", "https://open.spotify.com/"),
      APPLE_MUSIC("Apple Music", "apple-music", "https://music.apple.com/");

      final String title;
      final String folder;
      String address;

      Service(String title, String folder, String address) {
         this.title = title;
         this.folder = folder;
         this.address = address;
      }
   }

   private static final Logger LOG = LogUtils.getLogger();
   private static final int COVER = 320;
   private static final long TRUST = 1200000000L;
   /** A song's length can come a little after its name. */
   private static final long SETTLES = 1500000000L;
   private static final long LEFT_ALONE = 300000000000L;

   @Nullable
   private static Path browser;
   private static boolean looked;

   @Nullable
   private static WebPlayer.Link link;
   @Nullable
   private static WebPlayer.Service service;
   @Nullable
   private static UUID owner;
   private static boolean window;
   private static boolean away;
   private static boolean failed;
   private static String title = "";
   private static String artist = "";
   @Nullable
   private static ResourceLocation cover;
   private static Lyrics lyrics = Lyrics.EMPTY;
   private static long songAt;
   private static long lyricsFor = -1L;
   private static long worldLeft;
   /** The window was brought in front of the running game, which then opens its pause menu by itself. */
   private static boolean interrupted;
   private static long backUntil;

   // what the window last said about the song
   private static int state = WinWeb.NONE;
   private static long length;
   private static boolean canSeek;
   private static long position;
   private static long positionAt;
   // what it was just told to do, shown until it had the time to do it
   private static int askedState;
   private static long askedStateUntil;
   private static long askedPosition;
   private static long askedPositionAt;
   private static long askedPositionUntil;
   private static float toldVolume = 1.0F;

   /** The music of this iPod comes from here and not from its own songs: the play key belongs to it on every page. */
   private static boolean leads;
   private static boolean afterVideo;
   private static boolean whenHeld;
   private static boolean scrubbing;
   private static boolean playAfterScrub;
   private static int scrubDir;
   private static int scrubTicks;

   private WebPlayer() {
   }

   // ---------------------------------------------------------------- what the rest of the mod asks

   /** Only Windows has the controls this needs; Edge comes with it. */
   static boolean available() {
      if (!looked) {
         looked = true;
         browser = VideoTool.available() ? browser() : null;
      }

      return browser != null;
   }

   @Nullable
   private static Path browser() {
      for (String way : List.of("Microsoft\\Edge\\Application\\msedge.exe", "Google\\Chrome\\Application\\chrome.exe")) {
         for (String place : List.of("ProgramFiles(x86)", "ProgramFiles", "LOCALAPPDATA")) {
            String folder = System.getenv(place);
            if (folder != null && !folder.isBlank()) {
               Path file = Path.of(folder, way.split("\\\\"));
               if (Files.isRegularFile(file)) {
                  return file;
               }
            }
         }
      }

      return null;
   }

   static boolean mine() {
      return owner != null && owner.equals(Ipods.viewing());
   }

   static boolean mine(@Nullable WebPlayer.Service which) {
      return which != null && which == service && mine();
   }

   @Nullable
   static UUID owner() {
      return owner;
   }

   @Nullable
   static WebPlayer.Service service() {
      return service;
   }

   /** The window is open, or will be in a moment. */
   static boolean running() {
      return link != null;
   }

   static boolean windowOpen() {
      return window;
   }

   /** The window is there but hidden, because a song was chosen in it. */
   static boolean windowAway() {
      return away;
   }

   static boolean failed() {
      return failed;
   }

   static boolean hasSong() {
      return mine() && link != null && state != WinWeb.NONE;
   }

   static boolean leads() {
      return leads && hasSong();
   }

   static boolean isPlaying() {
      return mine() && anyPlaying();
   }

   static boolean anyPlaying() {
      return link != null && now() == WinWeb.PLAYING;
   }

   private static int now() {
      return state != WinWeb.NONE && System.nanoTime() < askedStateUntil ? askedState : state;
   }

   static String title() {
      return title;
   }

   static String artist() {
      return artist;
   }

   @Nullable
   static ResourceLocation cover() {
      return cover;
   }

   static Lyrics lyrics() {
      return lyrics;
   }

   static long lengthMs() {
      return length;
   }

   static long positionMs() {
      long time = System.nanoTime();
      long at;
      if (scrubbing) {
         at = askedPosition;
      } else if (time < askedPositionUntil) {
         at = askedPosition + (now() == WinWeb.PLAYING ? (time - askedPositionAt) / 1000000L : 0L);
      } else {
         at = position + (now() == WinWeb.PLAYING ? (time - positionAt) / 1000000L : 0L);
      }

      return Math.max(0L, length > 0L ? Math.min(at, length) : at);
   }

   // ---------------------------------------------------------------- what the iPod does

   /** Opens the service for the iPod in the hand; its window comes up if it isn't there yet. */
   static void open(WebPlayer.Service which) {
      boolean another = !mine();
      if (another) {
         leads = false;
         afterVideo = false;
         whenHeld = false;
         owner = Ipods.viewing();
      }

      if (link == null || service != which) {
         start(which);
      }
   }

   /** Brings the window in front of the game, to choose something else in it. */
   static void front(WebPlayer.Service which) {
      open(which);
      letPrograms();
      tell("front");
      interrupted = Minecraft.m_91087_().f_91080_ == null;
   }

   static void toggle() {
      if (hasSong() && !scrubbing) {
         ask(!isPlaying());
      }
   }

   static void pause() {
      if (anyPlaying()) {
         ask(false);
      }
   }

   static void resume() {
      if (link != null && state != WinWeb.NONE && !anyPlaying()) {
         ask(true);
      }
   }

   private static void ask(boolean play) {
      tell(play ? "play" : "pause");
      askedState = play ? WinWeb.PLAYING : WinWeb.PAUSED;
      askedStateUntil = System.nanoTime() + TRUST;
   }

   static void skip(int dir) {
      if (hasSong()) {
         tell(dir > 0 ? "next" : "previous");
      }
   }

   static boolean isScrubbing() {
      return scrubbing;
   }

   static int scrubDir() {
      return scrubDir;
   }

   static int scrubSpeed() {
      return 2 << Math.min(length > 5400000L ? 7 : (length > 2400000L ? 6 : 5), scrubTicks / 20);
   }

   static boolean beginScrub(int dir) {
      if (!hasSong() || !canSeek || length <= 0L || scrubbing) {
         return false;
      }

      askedPosition = positionMs();
      playAfterScrub = isPlaying();
      pause();
      scrubbing = true;
      scrubDir = dir;
      scrubTicks = 0;
      return true;
   }

   static void endScrub() {
      if (scrubbing) {
         scrubbing = false;
         askedPositionAt = System.nanoTime();
         askedPositionUntil = askedPositionAt + TRUST;
         tell("seek " + askedPosition);
         if (playAfterScrub) {
            ask(true);
         }
      }
   }

   // ---------------------------------------------------------------- only one thing plays at a time

   /** One of the iPod's own files begins to play. */
   static void ownStarted(boolean song) {
      if (anyPlaying()) {
         ask(false);
         afterVideo = !song;
      }

      if (song) {
         leads = false;
         afterVideo = false;
      }
   }

   /** Into Videos or Podcasts, where only their own sound is wanted, and out again. */
   static void inSoundCategory(boolean inside) {
      if (inside) {
         if (isPlaying()) {
            ask(false);
            afterVideo = true;
         }
      } else if (afterVideo && mine()) {
         afterVideo = false;
         resume();
      }
   }

   /** Another iPod was taken in the hand, or this one again. */
   static void held(UUID id) {
      if (owner != null) {
         if (!owner.equals(id)) {
            endScrub();
            if (anyPlaying()) {
               ask(false);
               whenHeld = true;
            }
         } else if (whenHeld) {
            whenHeld = false;
            resume();
         }
      }
   }

   static void leaveWorld() {
      scrubbing = false;
      pause();
      leads = false;
      afterVideo = false;
      whenHeld = false;
      owner = null;
      interrupted = false;
      worldLeft = System.nanoTime();
   }

   static void tick() {
      back();
      searchLyrics();
      Minecraft game = Minecraft.m_91087_();
      if (link != null && away && owner == null && game.f_91074_ == null && System.nanoTime() - worldLeft > LEFT_ALONE) {
         // nobody plays any more, and a browser takes a lot of memory
         link.tell("quit");
         link = null;
         forget();
      }

      if (scrubbing) {
         scrubTicks++;
         askedPosition = Math.max(0L, Math.min(Math.max(0L, length - 500L), askedPosition + scrubDir * 50L * scrubSpeed()));
      }

      if (link != null) {
         // as loud as the iPod's own songs would be, so the game's own sliders count too
         float loud = owner == null ? toldVolume : IpodVolume.gain(owner) * IpodVolume.game();
         if (loud != toldVolume) {
            toldVolume = loud;
            tell(String.format(Locale.ROOT, "volume %.4f", loud));
         }
      }
   }

   /** After a song was chosen the game goes on where it was, without the pause menu that came up when the window did. */
   private static void back() {
      if (backUntil != 0L) {
         Minecraft game = Minecraft.m_91087_();
         if (System.nanoTime() > backUntil) {
            backUntil = 0L;
         } else if (game.m_91302_()) {
            backUntil = 0L;
            if (game.f_91080_ instanceof PauseScreen) {
               game.m_91152_(null);
            }
         }
      }
   }

   private static void searchLyrics() {
      if (link != null && !title.isEmpty() && state != WinWeb.NONE && System.nanoTime() - songAt > SETTLES && (owner == null || IpodSettings.of(owner).looksUpLyrics())) {
         if (lyricsFor < 0L || Math.abs(length - lyricsFor) > 3000L) {
            lyricsFor = length;
            lyrics = Lyrics.EMPTY;
            String song = title + "\n" + artist;
            long found = length;
            LyricsFinder.find(artist, title, length, got -> {
               if (song.equals(title + "\n" + artist) && lyricsFor == found) {
                  lyrics = got;
               }
            });
         }
      }
   }

   private static void noLyrics() {
      lyrics = Lyrics.EMPTY;
      lyricsFor = -1L;
      songAt = System.nanoTime();
   }

   // ---------------------------------------------------------------- the program that looks after the window

   private static void tell(String order) {
      if (link != null) {
         link.tell(order);
      }
   }

   /** Lets the window come up in front: Windows only allows that to a program that the game in front has allowed it to. */
   private static void letPrograms() {
      try {
         NativeLibrary.getInstance("user32").getFunction("AllowSetForegroundWindow").invokeInt(new Object[]{-1});
      } catch (UnsatisfiedLinkError e) {
         // then it only blinks in the taskbar
      }
   }

   private static void start(WebPlayer.Service which) {
      if (!available()) {
         return;
      }

      if (link != null) {
         link.tell("quit"); // the other service
      }

      forget();
      failed = false;
      service = which;
      toldVolume = -1.0F;
      interrupted = Minecraft.m_91087_().f_91080_ == null;
      letPrograms();
      link = new WebPlayer.Link(which);
      Thread thread = new Thread(link, "iPod " + which.title);
      thread.setDaemon(true);
      thread.start();
   }

   private static void forget() {
      window = false;
      away = false;
      state = WinWeb.NONE;
      length = 0L;
      position = 0L;
      canSeek = false;
      title = "";
      artist = "";
      leads = false;
      afterVideo = false;
      whenHeld = false;
      scrubbing = false;
      askedStateUntil = 0L;
      askedPositionUntil = 0L;
      noLyrics();
      show(null);
   }

   private static void show(@Nullable NativeImage picture) {
      Minecraft game = Minecraft.m_91087_();
      if (cover != null) {
         game.m_91097_().m_118513_(cover);
      }

      cover = picture == null ? null : game.m_91097_().m_118490_("ipodmod_web_cover", new DynamicTexture(picture));
   }

   private static void said(String line) {
      String[] words = line.split(" ");
      switch (words[0]) {
         case "W" -> {
            if (!words[1].equals("0")) {
               window = true;
               boolean hidden = words[1].equals("2");
               if (hidden && !away && interrupted) {
                  interrupted = false;
                  backUntil = System.nanoTime() + 6000000000L; // until then the game must be in front again
               }

               away = hidden;
            } else {
               // closed; the program only tidies up now
               boolean came = window;
               link = null;
               forget();
               failed = !came;
            }
         }
         case "T" -> {
            String was = title + "\n" + artist;
            title = text(words[1]);
            artist = text(words[2]);
            if (!was.equals(title + "\n" + artist)) {
               scrubbing = false;
               askedPositionUntil = 0L;
               noLyrics();
            }
         }
         case "S" -> {
            int before = state;
            state = Integer.parseInt(words[1]);
            length = Long.parseLong(words[2]);
            canSeek = (Integer.parseInt(words[3]) & WinWeb.CAN_SEEK) != 0;
            position = Long.parseLong(words[4]);
            positionAt = System.nanoTime();
            if (state == askedState) {
               askedStateUntil = 0L;
            }

            if (!scrubbing && Math.abs(position - positionAsked()) < 2500L) {
               askedPositionUntil = 0L;
            }

            if (state == WinWeb.PLAYING && before != WinWeb.PLAYING && positionAt >= askedStateUntil) {
               leads = true;
               afterVideo = false;
               IpodPlayer.pauseAny();
               Minecraft.m_91087_().m_91397_().m_120186_();
            } else if (state == WinWeb.NONE) {
               scrubbing = false;
            }
         }
      }
   }

   private static long positionAsked() {
      return askedPosition + (state == WinWeb.PLAYING ? (System.nanoTime() - askedPositionAt) / 1000000L : 0L);
   }

   private static String text(String coded) {
      return new String(Base64.getDecoder().decode(coded.substring(1)), StandardCharsets.UTF_8);
   }

   /** The cover, cut to a square and not larger than the iPod can show. */
   @Nullable
   private static NativeImage picture(String coded) {
      try (NativeImage image = NativeImage.m_85048_(Format.RGBA, new ByteArrayInputStream(Base64.getDecoder().decode(coded)))) {
         int side = Math.min(image.m_84982_(), image.m_85084_());
         int size = Math.min(side, COVER);
         NativeImage square = new NativeImage(Format.RGBA, size, size, false);
         image.m_85034_((image.m_84982_() - side) / 2, (image.m_85084_() - side) / 2, side, side, square);
         return square;
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }

   private static final class Link implements Runnable {
      private final WebPlayer.Service which;
      private final StringBuilder early = new StringBuilder();
      @Nullable
      private Writer orders;
      private boolean over;

      Link(WebPlayer.Service which) {
         this.which = which;
      }

      synchronized void tell(String order) {
         if (this.orders == null) {
            this.early.append(order).append('\n');
         } else if (!this.over) {
            try {
               this.orders.write(order + "\n");
               this.orders.flush();
            } catch (IOException e) {
               this.over = true; // it is gone, which its last line says too
            }
         }
      }

      @Override
      public void run() {
         StringBuilder odd = new StringBuilder();
         int code = 1;

         try {
            Path program = browser;
            String kind = program.getFileName().toString().toLowerCase(Locale.ROOT).startsWith("chrome") ? "-chrome" : "";
            Path profile = Path.of(System.getenv("LOCALAPPDATA"), "TuneWheel", this.which.folder + kind);
            Process process = VideoTool.outside(WinWeb.class, "-Xmx64m").redirectErrorStream(true).start();

            synchronized (this) {
               Writer to = process.outputWriter(StandardCharsets.UTF_8);
               to.write(program + "\n" + profile + "\n" + this.which.address + "\n" + this.early);
               to.flush();
               this.orders = to;
            }

            try (BufferedReader from = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
               for (String line; (line = from.readLine()) != null; ) {
                  String said = line;
                  if (line.startsWith("C ") || line.equals("C")) {
                     NativeImage picture = line.length() > 2 ? picture(line.substring(2)) : null;
                     this.onGame(() -> show(picture));
                  } else if (line.matches("[WST] .*")) {
                     this.onGame(() -> said(said));
                  } else if (odd.length() < 4000) {
                     odd.append(line).append('\n');
                  }
               }
            }

            code = process.waitFor();
         } catch (IOException | InterruptedException | RuntimeException e) {
            odd.append(e);
         }

         if (code != 0) {
            LOG.warn("iPod: {} couldn't be opened ({}): {}", this.which.title, code, odd.toString().trim());
         }

         boolean bad = code != 0;
         this.onGame(() -> {
            link = null;
            forget();
            failed = bad;
         });
      }

      /** On the game's own thread, and only as long as this is still the window in use. */
      private void onGame(Runnable task) {
         Minecraft.m_91087_().execute(() -> {
            if (link == this) {
               task.run();
            }
         });
      }
   }
}
