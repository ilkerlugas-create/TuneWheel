package dev.ipodmod.client;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.FloatByReference;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import com.sun.jna.ptr.PointerByReference;
import dev.ipodmod.client.WinVideo.Com;
import dev.ipodmod.client.WinVideo.MediaException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Keeps the window with a music service's own web player open, says what plays in it and passes the iPod's keys on to it.
 * <p>
 * Like {@link WinVideo} this is a program of its own, started by {@link WebPlayer}, and must not use anything from Minecraft,
 * Forge or the rest of the mod. The player signs in on the service's own page, in a browser window that has a profile of its
 * own; nothing of that is read here. What plays, and the keys, go through the media controls of Windows, the same that a
 * keyboard's play key uses.
 * <p>
 * The window is only there to sign in and to choose. Once a song begins it is hidden, not closed, for the music comes from it;
 * hidden it is also not drawn any more, which spares the game the work.
 * <p>
 * Its input: the browser, the folder for the profile and the address, one per line, then orders. It ends when its input does,
 * so the window never outlives the game.
 */
public final class WinWeb {
   static final int NONE = 0;
   static final int PAUSED = 1;
   static final int PLAYING = 2;
   static final int CAN_SEEK = 1;

   private static final String END = "\0end";
   private static final String UNSEEN = "TuneWheel";
   /** Marks the window as hidden by us, for whoever finds it after this program was ended by force. */
   private static final WString AWAY = new WString("TuneWheel.away");
   private static final long TO_1601 = 116444736000000000L;
   private static final int CLOSE_MESSAGE = 0x10;
   private static final int SHOW = 5;
   private static final int RESTORE = 9;
   private static final int HIDE = 0;
   private static final int EXPIRED = 2;

   private static final Pointer SESSIONS = WinVideo.guid("2050c4ee-11a0-57de-aed7-c97c70338245");
   private static final Pointer ASYNC_INFO = WinVideo.guid("00000036-0000-0000-c000-000000000046");
   private static final Pointer STREAM = WinVideo.guid("0000000c-0000-0000-c000-000000000046");
   private static final Pointer DEVICES_CLASS = WinVideo.guid("bcde0395-e52f-467c-8e3d-c4579291692e");
   private static final Pointer DEVICES = WinVideo.guid("a95664d2-9614-4f35-a746-de8db63617e6");
   private static final Pointer AUDIO_SESSIONS = WinVideo.guid("77aa99a0-1bd6-484f-8bc7-2c654c9a9b6f");
   private static final Pointer AUDIO_SESSION = WinVideo.guid("bfb7ff88-7239-4fc9-8fa2-07c950be9c6d");
   private static final Pointer AUDIO_VOLUME = WinVideo.guid("87ce5498-68d6-44e5-9215-6da47ef883d8");

   private static final NativeLibrary USER = NativeLibrary.getInstance("user32");
   private static final NativeLibrary BASE = NativeLibrary.getInstance("combase");

   private static final LinkedBlockingQueue<String> ORDERS = new LinkedBlockingQueue<>();
   private static final PrintStream OUT = new PrintStream(System.out, false, StandardCharsets.UTF_8);
   private static volatile long alive = System.nanoTime();

   private static String profile;
   private static Pointer opened;
   private static boolean away;
   /** The game's window, to go back to. */
   private static Pointer game;
   private static boolean played;
   private static String playedTitle = "";
   private static long chosenAt;
   private static long orderedAt;
   private static long endedAt;
   private static FileLock turn;
   private static FileLock use;
   /** What Windows calls the program that plays: with a profile of its own that is the browser's file name. */
   private static String appId;
   private static Com manager;
   private static float volume = 1.0F;
   /** How loud Windows had this browser before the iPod touched it; -1 while that is not known. */
   private static float before = -1.0F;
   private static final Set<Integer> LEFT_ALONE = new HashSet<>();
   private static final Set<Integer> PRESENT = new HashSet<>();
   /** Programs with a sound, and those with a browser's mark: whether they are ours or the same browser. Asked once for each. */
   private static final Map<Integer, Boolean> OURS = new HashMap<>();
   private static final Map<Integer, Boolean> SAME = new HashMap<>();
   private static final Set<Integer> HEARD = new HashSet<>();
   private static final Map<Integer, Boolean> MARKED = new HashMap<>();
   private static int oursOf;
   private static String saidState = "";
   private static long saidAt;
   private static long saidPosition;
   private static long saidLength;
   private static String saidTitle = "";
   private static int saidCover;
   private static long titleNew;
   private static long coverAt;
   private static long timeRaw = Long.MIN_VALUE;
   private static long timeUpdated;
   private static long timeBase;
   private static long timeAt;
   private static boolean timeRan;
   private static long titleSoon;
   private static boolean others;
   private static long othersAt;
   private static List<Seen> seen = new ArrayList<>();
   private static boolean unsure;
   private static long soundAt;
   private static boolean sounding;
   private static boolean othersSounding;
   private static long soundsSince;

   private WinWeb() {
   }

   public static void main(String[] args) {
      int code = 1;

      try {
         BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
         String browser = in.readLine();
         profile = in.readLine();
         String address = in.readLine();
         appId = browser.substring(browser.lastIndexOf('\\') + 1);
         thread("orders", () -> {
            try {
               for (String line; (line = in.readLine()) != null; ) {
                  ORDERS.add(line);
               }
            } catch (Exception e) {
               // the game is gone
            }

            ORDERS.add(END);
         });
         thread("watch", WinWeb::watch);
         turn = lock("open.lock"); // one after the other: the window before this one may still be closing
         use = lock(Path.of(profile).getFileName() + ".lock");
         WinVideo.check("RoInitialize", BASE.getFunction("RoInitialize").invokeInt(new Object[]{1}));
         manager = manager();
         recall();
         if (!ended()) {
            close(); // still there from a game that was ended by force
            session();

            for (Seen before : seen) {
               before.ours = false;
            }

            open(browser, address);
            run();
         }

         close();
         setBack(browser);
         linger();
         code = 0;
      } catch (Throwable e) {
         e.printStackTrace(OUT);
         giveUp();
      }

      OUT.flush();
      Runtime.getRuntime().halt(code);
   }

   private static void thread(String name, Runnable task) {
      Thread thread = new Thread(task, name);
      thread.setDaemon(true);
      thread.start();
   }

   /** Windows not answering any more must not leave this program behind for good. */
   private static void watch() {
      while (System.nanoTime() - alive < 30_000_000_000L) {
         sleep(2000L);
      }

      giveUp();
      Runtime.getRuntime().halt(1);
   }

   /** Nobody looks after the window from now on, so the player must be able to see it and to close it. */
   private static void giveUp() {
      if (away) {
         user("ShowWindowAsync", opened, SHOW);
      }
   }

   private static boolean ended() {
      return ORDERS.contains(END) || ORDERS.contains("quit");
   }

   /** Held as long as this program runs, or until it lets go of it. */
   private static FileLock lock(String name) throws Exception {
      Path file = Path.of(profile).resolveSibling(name);
      Files.createDirectories(file.getParent());
      FileChannel channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE);

      for (int i = 0; i < 150; i++) {
         alive = System.nanoTime();
         FileLock lock = channel.tryLock();
         if (lock != null) {
            return lock;
         }

         sleep(100L);
      }

      throw new IllegalStateException("another game uses " + profile);
   }

   private static void run() throws Exception {
      long begun = System.nanoTime();
      long windowSeen = 0L;
      long volumeAt = 0L;
      long titleAt = 0L;
      boolean window = false;

      while (true) {
         alive = System.nanoTime();
         String order = ORDERS.poll(pause(), TimeUnit.MILLISECONDS);
         boolean asked = order != null;

         for (; order != null; order = ORDERS.poll()) {
            if (order.equals(END) || order.equals("quit")) {
               return;
            }

            obey(order);
         }

         long now = System.nanoTime();
         if (window() != null) {
            windowSeen = now;
            if (!window) {
               window = true;
               say(away ? "W 2" : "W 1");
            }
         } else if (window ? now - windowSeen > 1_500_000_000L : now - begun > 40_000_000_000L) {
            say("W 0"); // closed by the player, or it never came up
            return;
         }

         boolean playing = state(asked || now < titleSoon || now - titleAt > 1_000_000_000L);
         if (now - titleAt > 1_000_000_000L) {
            titleAt = now;
         }

         chosen(playing);
         if (asked || now - volumeAt > (unsure ? 400_000_000L : (others ? 1_000_000_000L : (playing && !away ? 2_000_000_000L : 5_000_000_000L)))) {
            volumeAt = now;
            volume(volume);
         }

         if (OUT.checkError()) {
            return; // nobody listens any more
         }
      }
   }

   /** How long to wait for an order before looking again what plays. Looking costs time, so not more often than anybody notices. */
   private static long pause() {
      boolean soon = chosenAt != 0L || unsure || System.nanoTime() - orderedAt < 2_000_000_000L && orderedAt != 0L;
      return !away || soon ? 250L : (played ? 500L : 1000L);
   }

   /**
    * Hides the window a moment after the player has started something in it. A song that follows by itself, or because of a key
    * on the iPod, doesn't count: the player may just have brought the window back to look for another one.
    */
   private static void chosen(boolean playing) {
      long now = System.nanoTime();
      boolean plays = playing && !saidTitle.isEmpty();
      if (!plays) {
         chosenAt = 0L;
      } else if (!away && (!played || !saidTitle.equals(playedTitle))) {
         Pointer window = window();
         boolean ended = endedAt != 0L && now - endedAt < 8_000_000_000L;
         boolean ordered = orderedAt != 0L && now - orderedAt < 4_000_000_000L;
         // a radio doesn't say when its songs end
         boolean radio = played && saidLength <= 0L && (window == null || !window.equals(foreground()));
         if (!ended && !ordered && !radio) {
            chosenAt = now;
         } else if (ended) {
            endedAt = Math.min(endedAt, now - 6_000_000_000L); // that was the one that followed; two seconds more until its title is there
         }
      }

      played = plays;
      playedTitle = saidTitle;
      if (plays && saidLength > 0L && saidLength - saidPosition - (now - saidAt) / 1000000L < 4000L) {
         endedAt = now;
      }

      if (chosenAt != 0L && now - chosenAt > 900_000_000L) {
         chosenAt = 0L;
         leave();
      }
   }

   private static void say(String line) {
      OUT.print(line + "\n");
      OUT.flush();
   }

   private static void obey(String order) throws MediaException {
      String[] words = order.split(" ");
      switch (words[0]) {
         case "front" -> front();
         case "hide" -> leave();
         case "volume" -> volume = Math.max(0.0F, Math.min(1.0F, Float.parseFloat(words[1])));
         default -> {
            orderedAt = System.nanoTime();

            try (Com session = session()) {
               if (session != null) {
                  switch (words[0]) {
                     case "play" -> ask(session, 10);
                     case "pause" -> ask(session, 11);
                     case "next" -> ask(session, 16);
                     case "previous" -> ask(session, 17);
                     case "seek" -> ask(session, 24, Long.parseLong(words[1]) * 10000L);
                  }
               }
            }
         }
      }
   }

   private static void ask(Com session, int place, Object... args) throws MediaException {
      PointerByReference out = new PointerByReference();
      Object[] all = Arrays.copyOf(args, args.length + 1);
      all[args.length] = out;
      if (session.call(place, all) >= 0 && out.getValue() != null) {
         try (Com asked = new Com(out.getValue())) {
            settle(asked, 1000L);
         }
      }
   }

   // ---------------------------------------------------------------- what plays

   private static Com manager() throws MediaException {
      Pointer name = string("Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager");
      PointerByReference out = new PointerByReference();

      try {
         WinVideo.check("no media controls", BASE.getFunction("RoGetActivationFactory").invokeInt(new Object[]{name, SESSIONS, out}));
      } finally {
         BASE.getFunction("WindowsDeleteString").invokeInt(new Object[]{name});
      }

      try (Com factory = new Com(out.getValue())) {
         factory.run("RequestAsync", 6, out);
         Com result = result(new Com(out.getValue()));
         if (result == null) {
            throw new MediaException("no media controls", 0);
         }

         return result;
      }
   }

   /** Something that plays in a browser of this kind, in our window or in another one. */
   private static final class Seen {
      Com session;
      long address;
      long updated;
      long length;
      Boolean ours;
      long playsSince;
      long silentSince;
   }

   /**
    * The session of our window. Windows only tells the browser's file name with it, so while the player has another window of
    * the same browser open, theirs must be told apart: a song in that one is none of the iPod's business.
    */
   private static Com session() throws MediaException {
      List<Seen> now = new ArrayList<>();
      PointerByReference out = new PointerByReference();
      if (manager.call(7, out) >= 0 && out.getValue() != null) {
         try (Com list = new Com(out.getValue())) {
            IntByReference count = new IntByReference();
            list.call(7, count);

            for (int i = 0; i < count.getValue(); i++) {
               if (list.call(6, i, out) >= 0 && out.getValue() != null) {
                  Com session = new Com(out.getValue());
                  if (appId.equalsIgnoreCase(text(session, 6))) {
                     now.add(again(session, now));
                  } else {
                     session.close();
                  }
               }
            }
         }
      }

      for (Seen old : seen) {
         if (!now.contains(old)) {
            old.session.close();
         }
      }

      seen = now;
      sort();
      Com ours = null;
      unsure = false;

      for (Seen one : seen) {
         ours = Boolean.TRUE.equals(one.ours) ? one.session : ours;
         unsure |= one.ours == null;
      }

      unsure &= ours == null;
      if (ours != null) {
         ours.call(1); // the caller closes it
      }

      return ours;
   }

   /** Windows hands out new objects for the old sessions whenever one comes or goes; the time in them stays the same. */
   private static Seen again(Com session, List<Seen> taken) {
      long address = Pointer.nativeValue(session.pointer);
      long updated = 0L;
      long length = 0L;
      PointerByReference out = new PointerByReference();
      if (session.call(8, out) >= 0 && out.getValue() != null) {
         try (Com times = new Com(out.getValue())) {
            updated = number(times, 11);
            length = number(times, 7);
         }
      }

      Seen same = null;

      for (Seen old : seen) {
         if (!taken.contains(old)) {
            if (old.address == address) {
               same = old;
               break;
            }

            if (updated != 0L && old.updated == updated || same == null && length != 0L && old.length == length) {
               same = old;
            }
         }
      }

      if (same == null) {
         same = new Seen();
      } else {
         same.session.close();
      }

      same.session = session;
      same.address = address;
      same.updated = updated;
      same.length = length;
      return same;
   }

   /**
    * Which session is ours. Rather none than a wrong one: whatever the player watches in a browser window of their own must
    * never be stopped or skipped by the iPod.
    */
   private static void sort() throws MediaException {
      long now = System.nanoTime();
      boolean alone = !othersOpen();
      boolean fresh = now - soundAt < 1_500_000_000L;
      List<Seen> playing = new ArrayList<>();
      Seen right = null;

      for (Seen one : seen) {
         if (!playing(one.session)) {
            one.playsSince = 0L;
            one.silentSince = 0L;
         } else {
            playing.add(one);
            one.playsSince = one.playsSince == 0L ? now : one.playsSince;
            one.silentSince = sounding || !fresh ? 0L : (one.silentSince == 0L ? now : one.silentSince);
            if (one.silentSince != 0L && now - one.silentSince > 4_000_000_000L && !alone) {
               one.ours = false; // it plays, and nothing comes out of our window
            }
         }
      }

      if (alone) {
         right = seen.size() == 1 ? seen.get(0) : null;
      } else if (sounding && fresh) {
         if (!othersSounding) {
            // the only sound of this browser is that of our window, and has been for a moment
            if (playing.size() == 1 && playing.get(0).playsSince < soundAt - 500_000_000L && now - soundsSince > 500_000_000L) {
               right = playing.get(0);
            }
         } else if (seen.stream().noneMatch(s -> Boolean.TRUE.equals(s.ours))) {
            // both can be heard: known by the song in our window's name, or because all others were there before
            Seen named = null;
            Seen left = null;
            int names = 0;
            int unknown = 0;
            Pointer window = window();
            String shown = window == null ? "" : title(window);

            for (Seen one : playing) {
               if (one.ours == null) {
                  unknown++;
                  left = one;
               }
            }

            for (Seen one : playing) {
               if (one.ours == null || unknown == 0) {
                  String title = songTitle(one.session);
                  if (title.length() > 1 && shown.contains(title)) {
                     names++;
                     named = one;
                  }
               }
            }

            if (names == 1) {
               right = named;
            } else if (names == 0 && unknown == 1 && playing.size() > 1 && now - soundsSince > 3_000_000_000L && now - left.playsSince > 3_000_000_000L) {
               right = left;
            }
         }
      }

      if (right != null) {
         for (Seen one : seen) {
            one.ours = one == right;
         }
      }
   }

   private static String songTitle(Com session) throws MediaException {
      PointerByReference out = new PointerByReference();
      if (session.call(7, out) >= 0 && out.getValue() != null) {
         try (Com about = result(new Com(out.getValue()))) {
            return about == null ? "" : text(about, 6).trim();
         }
      }

      return "";
   }

   private static boolean playing(Com session) {
      PointerByReference out = new PointerByReference();
      if (session.call(9, out) < 0 || out.getValue() == null) {
         return false;
      }

      try (Com info = new Com(out.getValue())) {
         IntByReference value = new IntByReference();
         return info.call(7, value) >= 0 && value.getValue() == 4;
      }
   }

   /** Whether the same browser also runs with another profile, usually the player's own. */
   private static boolean othersOpen() {
      long now = System.nanoTime();
      if (othersAt == 0L || now - othersAt > 1_000_000_000L) {
         othersAt = now;
         others = false;
         int browser = browserId();
         Function next = USER.getFunction("FindWindowExW");
         Pointer mark = null;
         Set<Integer> there = new HashSet<>();

         while ((mark = (Pointer)next.invoke(Pointer.class, new Object[]{Pointer.createConstant(-3L), mark, new WString("Chrome_MessageWindow"), null})) != null) {
            int id = owner(mark);
            there.add(id);
            others |= id != 0 && id != browser && MARKED.computeIfAbsent(id, i -> sameBrowser(i, true));
         }

         MARKED.keySet().retainAll(there);
      }

      return others;
   }

   private static boolean state(boolean withTitle) throws MediaException {
      try (Com session = session()) {
         if (session == null) {
            if (!unsure) {
               tell(NONE, 0L, 0L, 0);
            }

            return false;
         }

         PointerByReference out = new PointerByReference();
         int status = 0;
         int able = 0;
         if (session.call(9, out) >= 0 && out.getValue() != null) {
            try (Com info = new Com(out.getValue())) {
               IntByReference value = new IntByReference();
               info.call(7, value);
               status = value.getValue();
               if (info.call(6, out) >= 0 && out.getValue() != null) {
                  try (Com controls = new Com(out.getValue())) {
                     Memory yes = new Memory(8L);
                     yes.clear();
                     controls.call(20, yes);
                     able |= yes.getByte(0L) != 0 ? CAN_SEEK : 0;
                  }
               }
            }
         }

         boolean playing = status == 4;
         long length = 0L;
         long position = 0L;
         if (session.call(8, out) >= 0 && out.getValue() != null) {
            try (Com times = new Com(out.getValue())) {
               length = number(times, 7) - number(times, 6);
               position = time(number(times, 10), number(times, 11), playing);
               position = length > 0L ? Math.min(position, length) : position;
            }
         }

         if (withTitle && session.call(7, out) >= 0 && out.getValue() != null) {
            try (Com about = result(new Com(out.getValue()))) {
               if (about != null) {
                  title(about);
               }
            }
         }

         // a page tells its title a moment after its sound began; until then there is nothing to show
         tell(saidTitle.isEmpty() || status < 3 ? NONE : (playing ? PLAYING : PAUSED), position / 10000L, Math.max(0L, length) / 10000L, able);
         return playing;
      }
   }

   /**
    * How far the song is, in Windows' unit of a ten millionth of a second. The browser says so when a song starts or is wound,
    * but often not when it is paused, so the time in between is counted here.
    */
   private static long time(long position, long updated, boolean playing) {
      long now = System.nanoTime();
      if (position != timeRaw || updated != timeUpdated) {
         timeRaw = position;
         timeUpdated = updated;
         timeBase = position + (playing && updated > 0L ? Math.max(0L, System.currentTimeMillis() * 10000L + TO_1601 - updated) : 0L);
         titleSoon = now + 3_000_000_000L; // most likely another song
      } else if (timeRan) {
         timeBase += (now - timeAt) / 100L;
      }

      timeAt = now;
      timeRan = playing;
      return timeBase;
   }

   private static void tell(int state, long position, long length, int able) {
      String now = "S " + state + " " + length + " " + able;
      long time = System.nanoTime();
      long expected = saidPosition + (state == PLAYING ? (time - saidAt) / 1000000L : 0L);
      if (!now.equals(saidState) || Math.abs(expected - position) > 350L) {
         saidState = now;
         saidAt = time;
         saidPosition = position;
         saidLength = length;
         say(now + " " + position);
      }
   }

   private static void title(Com about) throws MediaException {
      String title = text(about, 6);
      String artist = text(about, 9);
      if (artist.isEmpty()) {
         artist = text(about, 8);
      }

      String line = title.isBlank() ? "" : "T " + encode(title) + " " + encode(artist);
      if (!line.equals(saidTitle)) {
         saidTitle = line;
         saidCover = 0; // a new song gets its picture again, even if it is the same
         titleNew = System.nanoTime();
         coverAt = 0L;
         if (!line.isEmpty()) {
            say(line);
         }
      }

      // the picture can come a little after the title; later on it hardly ever changes, and reading it is work
      long now = System.nanoTime();
      if (!line.isEmpty() && (coverAt == 0L || now - titleNew < 6_000_000_000L || now - coverAt > 20_000_000_000L)) {
         coverAt = now;
         byte[] cover = cover(about);
         int hash = cover.length == 0 ? 0 : Arrays.hashCode(cover) | 1;
         if (hash != saidCover) {
            saidCover = hash;
            say("C " + Base64.getEncoder().encodeToString(cover));
         }
      }
   }

   private static String encode(String text) {
      return "=" + Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
   }

   private static byte[] cover(Com about) throws MediaException {
      PointerByReference out = new PointerByReference();
      if (about.call(15, out) < 0 || out.getValue() == null) {
         return new byte[0];
      }

      try (Com picture = new Com(out.getValue())) {
         if (picture.call(6, out) < 0 || out.getValue() == null) {
            return new byte[0];
         }

         try (Com opened = result(new Com(out.getValue()))) {
            if (opened == null || NativeLibrary.getInstance("shcore").getFunction("CreateStreamOverRandomAccessStream").invokeInt(new Object[]{opened.pointer, STREAM, out}) < 0) {
               return new byte[0];
            }

            try (Com stream = new Com(out.getValue())) {
               Memory part = new Memory(65536L);
               IntByReference got = new IntByReference();
               byte[] all = new byte[0];

               while (all.length < 8000000 && stream.call(3, part, (int)part.size(), got) >= 0 && got.getValue() > 0) {
                  int before = all.length;
                  all = Arrays.copyOf(all, before + got.getValue());
                  part.read(0L, all, before, got.getValue());
               }

               return all;
            }
         }
      }
   }

   // ---------------------------------------------------------------- the window

   private static void open(String browser, String address) throws Exception {
      Files.createDirectories(Path.of(profile));
      rememberGame();
      start(browser, address, "--window-size=1040,760");
      long begun = System.nanoTime();

      while (window() == null && System.nanoTime() - begun < 15_000_000_000L) {
         alive = System.nanoTime();
         sleep(100L);
      }

      if (window() != null) {
         keep(browser);
      }

      front();
   }

   private static void start(String browser, String address, String... more) throws Exception {
      List<String> words = new ArrayList<>(
         List.of(
            browser,
            "--app=" + address,
            "--user-data-dir=" + profile,
            "--no-first-run",
            "--no-default-browser-check",
            "--disable-background-mode",
            // the player stays signed in also where the page only asks for that until the browser is closed
            "--restore-last-session",
            "--hide-crash-restore-bubble",
            // those of the player's own browser would come along, and greet with their own pages
            "--disable-extensions",
            "--disable-sync",
            "--autoplay-policy=no-user-gesture-required",
            // a paused song must still be there after a long time out of sight
            "--disable-features=msAutomaticTabFreeze,msEnableAutomaticTabFreeze,InfiniteTabsFreezing,InfiniteTabsFreezingOnMemoryPressure"
         )
      );
      words.addAll(List.of(more));
      new ProcessBuilder(words).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
   }

   /** The browser that uses our profile; it marks itself with an unseen window that is named after the profile's folder. */
   private static int browserId() {
      Pointer mark = (Pointer)USER.getFunction("FindWindowExW").invoke(Pointer.class, new Object[]{Pointer.createConstant(-3L), null, new WString("Chrome_MessageWindow"), new WString(profile)});
      return mark == null ? 0 : owner(mark);
   }

   private static int owner(Pointer window) {
      IntByReference id = new IntByReference();
      user("GetWindowThreadProcessId", window, id);
      return id.getValue();
   }

   private static String title(Pointer window) {
      char[] text = new char[512];
      int length = USER.getFunction("GetWindowTextW").invokeInt(new Object[]{window, text, text.length});
      return new String(text, 0, Math.max(0, length));
   }

   private static List<Pointer> windows() {
      return windows(true);
   }

   private static List<Pointer> windows(boolean seen) {
      List<Pointer> found = new ArrayList<>();
      int browser = browserId();
      if (browser != 0) {
         Function next = USER.getFunction("FindWindowExW");
         WString kind = new WString("Chrome_WidgetWin_1");
         Pointer window = null;

         while ((window = (Pointer)next.invoke(Pointer.class, new Object[]{null, window, kind, null})) != null && found.size() < 50) {
            if (owner(window) == browser && user("IsWindowVisible", window) != 0 == seen) {
               found.add(window);
            }
         }
      }

      return found;
   }

   /** The one that was opened here; signing in can open more beside it. */
   private static Pointer window() {
      if (opened == null) {
         List<Pointer> all = windows();
         if (all.isEmpty()) {
            return null;
         }

         opened = all.get(0);
      }

      int id = owner(opened);
      return id != 0 && id == browserId() && (away || user("IsWindowVisible", opened) != 0) ? opened : null;
   }

   private static Pointer foreground() {
      return (Pointer)USER.getFunction("GetForegroundWindow").invoke(Pointer.class, new Object[0]);
   }

   private static void rememberGame() {
      Pointer front = foreground();
      if (front != null && owner(front) == ProcessHandle.current().parent().map(ProcessHandle::pid).orElse(-1L)) {
         game = front;
      }
   }

   /** Out of sight, off the taskbar, and back to the game. */
   private static void leave() {
      Pointer window = window();
      if (window != null && !away) {
         boolean front = window.equals(foreground());
         away = true;
         user("SetPropW", window, AWAY, Pointer.createConstant(1L));
         user("ShowWindow", window, HIDE);
         say("W 2");
         // a game that fills the screen went down to the taskbar when this window came up, and then this one isn't always in front
         boolean down = game != null && user("IsIconic", game) != 0;
         if (down) {
            user("ShowWindow", game, RESTORE);
         }

         if (down || front && game != null) {
            user("SetForegroundWindow", game);
         }
      }
   }

   private static void front() {
      rememberGame();
      Pointer window = window();
      if (window != null) {
         chosenAt = 0L;
         if (away) {
            away = false;
            user("RemovePropW", window, AWAY);
            user("ShowWindow", window, SHOW);
            say("W 1");
         }

         if (user("IsIconic", window) != 0) {
            user("ShowWindow", window, RESTORE);
         }

         user("SetForegroundWindow", window);
         // above the game even where Windows doesn't let one program put another in front
         user("SetWindowPos", window, Pointer.createConstant(-1L), 0, 0, 0, 0, 0x43);
         user("SetWindowPos", window, Pointer.createConstant(-2L), 0, 0, 0, 0, 0x43);

         // while a game that fills the screen goes down, Windows gives the keys to whatever was open behind it
         for (int i = 0; i < 6 && !window.equals(foreground()); i++) {
            sleep(80L);
            user("SetForegroundWindow", window);
         }
      }
   }

   private static void close() throws MediaException {
      volume(1.0F); // Windows remembers it for the browser

      for (Pointer window : open()) {
         user("PostMessageW", window, CLOSE_MESSAGE, 0L, 0L);
      }

      for (int i = 0; i < 40; i++) {
         if (open().isEmpty()) {
            away = false;
            return;
         }

         alive = System.nanoTime();
         sleep(100L);
      }

      end(); // a page that asks whether to leave it
   }

   /** Those the player can see, and the one that was hidden after a song was chosen. */
   private static List<Pointer> open() {
      List<Pointer> all = windows();
      Function mark = USER.getFunction("GetPropW");
      windows(false).stream().filter(w -> mark.invoke(Pointer.class, new Object[]{w, AWAY}) != null).forEach(all::add);
      return all;
   }

   private static void end() {
      int browser = browserId();
      if (browser != 0) {
         ProcessHandle.of(browser).ifPresent(ProcessHandle::destroyForcibly);

         for (int i = 0; i < 30 && browserId() != 0; i++) {
            alive = System.nanoTime();
            sleep(100L);
         }
      }
   }

   /**
    * A window nobody sees keeps the browser going when the player closes the other one. A browser whose last window closes
    * throws away everything a page only wanted to know until then, and with some ways of signing in that is the account.
    */
   private static void keep(String browser) throws Exception {
      if (!unseen().isEmpty()) {
         return;
      }

      start(browser, "data:text/html,<title>" + UNSEEN + "</title>");

      // the browser makes it unseen, shows it, and may show it once more
      for (int i = 0, quiet = -1; i < 400 && quiet < 40; i++) {
         alive = System.nanoTime();
         quiet = hide() ? 0 : (quiet < 0 ? -1 : quiet + 1);
         sleep(10L);
      }
   }

   private static boolean hide() {
      boolean any = false;

      for (Pointer window : windows()) {
         if (!window.equals(opened) && title(window).contains(UNSEEN)) {
            user("ShowWindow", window, HIDE);
            any = true;
         }
      }

      return any;
   }

   private static List<Pointer> unseen() {
      return windows(false).stream().filter(w -> title(w).contains(UNSEEN)).toList();
   }

   /**
    * The browser writes down who is signed in every half minute. So it stays a little longer without a window, and is then
    * ended without the chance to forget anything, unless the player has opened the service again.
    */
   private static void linger() throws Exception {
      long closed = System.nanoTime();
      turn.release();
      use.release();

      while (browserId() != 0 && System.nanoTime() - closed < 33_000_000_000L) {
         alive = System.nanoTime();
         sleep(300L);
         if (!open().isEmpty()) {
            return;
         }
      }

      if (use.channel().tryLock() != null && open().isEmpty()) {
         end();
      }
   }

   private static int user(String function, Object... args) {
      return USER.getFunction(function).invokeInt(args);
   }

   // ---------------------------------------------------------------- how loud it is

   private static void volume(float loud) throws MediaException {
      int browser = browserId();
      if (browser == 0) {
         return;
      }

      boolean[] heard = new boolean[2];
      PRESENT.clear();
      HEARD.clear();
      if (oursOf != browser) {
         oursOf = browser;
         OURS.clear();
      }

      PointerByReference out = new PointerByReference();
      if (NativeLibrary.getInstance("ole32").getFunction("CoCreateInstance").invokeInt(new Object[]{DEVICES_CLASS, null, 23, DEVICES, out}) < 0) {
         return;
      }

      try (Com devices = new Com(out.getValue())) {
         if (devices.call(3, 0, 1, out) < 0) {
            return;
         }

         try (Com list = new Com(out.getValue())) {
            IntByReference count = new IntByReference();
            list.call(3, count);

            for (int i = 0; i < count.getValue(); i++) {
               if (list.call(4, i, out) >= 0) {
                  try (Com device = new Com(out.getValue())) {
                     if (device.call(3, AUDIO_SESSIONS, 23, null, out) >= 0) {
                        try (Com sessions = new Com(out.getValue())) {
                           volume(sessions, loud, heard);
                        }
                     }
                  }
               }
            }
         }
      }

      LEFT_ALONE.retainAll(PRESENT);
      OURS.keySet().retainAll(HEARD);
      SAME.keySet().retainAll(HEARD);
      long at = System.nanoTime();
      soundsSince = !heard[0] ? 0L : (soundsSince == 0L ? at : soundsSince);
      sounding = heard[0];
      othersSounding = heard[1];
      soundAt = at;
   }

   private static void volume(Com sessions, float loud, boolean[] heard) {
      PointerByReference out = new PointerByReference();
      if (sessions.call(5, out) < 0) {
         return;
      }

      try (Com list = new Com(out.getValue())) {
         IntByReference count = new IntByReference();
         list.call(3, count);

         for (int i = 0; i < count.getValue(); i++) {
            if (list.call(4, i, out) >= 0) {
               try (Com plain = new Com(out.getValue()); Com session = as(plain, AUDIO_SESSION)) {
                  IntByReference id = new IntByReference();
                  if (session != null && session.call(14, id) >= 0 && heard(id.getValue()) && OURS.computeIfAbsent(id.getValue(), WinWeb::ours)) {
                     IntByReference active = new IntByReference();
                     heard[0] |= session.call(3, active) >= 0 && active.getValue() == 1;
                     try (Com knob = as(plain, AUDIO_VOLUME)) {
                        FloatByReference now = new FloatByReference();
                        if (knob != null && knob.call(4, now) >= 0) {
                           if (before < 0.0F) {
                              before = now.getValue();
                           }

                           remember(loud < 1.0F);
                           if (Math.abs(now.getValue() - before * loud) > 0.0005F) {
                              knob.call(3, before * loud, null);
                           }
                        }
                     }
                  } else if (session != null && id.getValue() != 0 && SAME.computeIfAbsent(id.getValue(), other -> sameBrowser(other, false))) {
                     IntByReference active = new IntByReference();
                     int state = session.call(3, active) >= 0 ? active.getValue() : EXPIRED;
                     heard[1] |= state == 1;
                     if (state != EXPIRED && before >= 0.0F && loud < 1.0F && PRESENT.add(id.getValue()) && LEFT_ALONE.add(id.getValue())) {
                        giveBack(plain, loud);
                     }
                  }
               }
            }
         }
      }
   }

   /**
    * Windows remembers how loud a program is and starts its next window with it. Another window of this browser that opens
    * while the iPod is turned down would be just as quiet, so it gets the old level back.
    */
   private static void giveBack(Com session, float loud) {
      try (Com knob = as(session, AUDIO_VOLUME)) {
         FloatByReference now = new FloatByReference();
         if (knob != null && knob.call(4, now) >= 0 && Math.abs(now.getValue() - before * loud) < 0.002F) {
            knob.call(3, before, null);
         }
      }
   }

   private static boolean sameBrowser(int id, boolean unknown) {
      return ProcessHandle.of(id).flatMap(p -> p.info().command()).map(c -> c.toLowerCase(Locale.ROOT).endsWith("\\" + appId.toLowerCase(Locale.ROOT))).orElse(unknown);
   }

   private static boolean heard(int id) {
      HEARD.add(id);
      return true;
   }

   private static boolean ours(int id) {
      return id == oursOf || ProcessHandle.of(oursOf).map(p -> p.descendants().anyMatch(c -> c.pid() == id)).orElse(false);
   }

   /**
    * A browser that has been silent for some seconds, or was closed by the player, is no longer in Windows' list, and the level
    * can't be set back. So it makes one more sound, one that can't be heard, from a window outside the screen.
    */
   private static void setBack(String browser) throws Exception {
      if (!Files.exists(note())) {
         return;
      }

      start(
         browser,
         "data:text/html,<title>" + UNSEEN + "</title><script>a=new(AudioContext);o=a.createOscillator();g=a.createGain();g.gain.value=0;o.connect(g).connect(a.destination);o.start()</script>",
         "--window-position=-32000,-32000",
         "--window-size=200,100"
      );

      for (int i = 0; i < 160 && Files.exists(note()); i++) {
         alive = System.nanoTime();
         hide();
         sleep(50L);
         volume(1.0F);
      }

      for (Pointer window : unseen().stream().skip(1L).toList()) {
         user("PostMessageW", window, CLOSE_MESSAGE, 0L, 0L);
      }
   }

   /** Beside the profiles: Windows has one level for the browser, whichever of its profiles is open. */
   private static Path note() {
      return Path.of(profile).resolveSibling("volume-" + appId + ".txt");
   }

   /** Keeps the old level in a file as long as it is changed, in case the computer goes off before it is set back. */
   private static void remember(boolean changed) {
      try {
         Path file = note();
         if (changed) {
            if (!Files.exists(file)) {
               Files.writeString(file, Float.toString(before));
            }
         } else {
            Files.deleteIfExists(file);
         }
      } catch (Exception e) {
         // then it stays as loud as it is
      }
   }

   private static void recall() {
      try {
         before = Math.max(0.0F, Math.min(1.0F, Float.parseFloat(Files.readString(note()).trim())));
      } catch (Exception e) {
         before = -1.0F;
      }
   }

   // ---------------------------------------------------------------- Windows

   private static Com as(Com object, Pointer what) {
      PointerByReference out = new PointerByReference();
      return object.call(0, what, out) >= 0 && out.getValue() != null ? new Com(out.getValue()) : null;
   }

   /** Waits for what was asked for; true once it is there. */
   private static boolean settle(Com asked, long millis) {
      try (Com info = as(asked, ASYNC_INFO)) {
         if (info == null) {
            return false;
         }

         IntByReference status = new IntByReference();
         long begun = System.nanoTime();

         while (info.call(7, status) >= 0 && status.getValue() == 0) {
            if (System.nanoTime() - begun > millis * 1000000L) {
               info.call(9);
               return false;
            }

            sleep(2L);
         }

         return status.getValue() == 1;
      }
   }

   private static Com result(Com asked) {
      try (asked) {
         PointerByReference out = new PointerByReference();
         return settle(asked, 3000L) && asked.call(8, out) >= 0 && out.getValue() != null ? new Com(out.getValue()) : null;
      }
   }

   private static long number(Com object, int place) {
      LongByReference value = new LongByReference();
      return object.call(place, value) >= 0 ? value.getValue() : 0L;
   }

   private static Pointer string(String text) throws MediaException {
      PointerByReference out = new PointerByReference();
      WinVideo.check("WindowsCreateString", BASE.getFunction("WindowsCreateString").invokeInt(new Object[]{new WString(text), text.length(), out}));
      return out.getValue();
   }

   private static String text(Com object, int place) {
      PointerByReference out = new PointerByReference();
      if (object.call(place, out) < 0 || out.getValue() == null) {
         return "";
      }

      IntByReference length = new IntByReference();
      Pointer letters = (Pointer)BASE.getFunction("WindowsGetStringRawBuffer").invoke(Pointer.class, new Object[]{out.getValue(), length});
      String text = letters == null || length.getValue() == 0 ? "" : new String(letters.getCharArray(0L, length.getValue()));
      BASE.getFunction("WindowsDeleteString").invokeInt(new Object[]{out.getValue()});
      return text;
   }

   private static void sleep(long millis) {
      try {
         Thread.sleep(millis);
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }
   }
}
