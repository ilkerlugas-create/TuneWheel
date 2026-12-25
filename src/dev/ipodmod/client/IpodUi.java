package dev.ipodmod.client;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

public final class IpodUi {
   private static final Map<UUID, IpodUi.State> STATES = Ipods.map();

   private IpodUi() {
   }

   private static IpodUi.State st() {
      return Ipods.of(STATES, IpodUi.State::new);
   }

   static void forgetAll() {
      STATES.clear();
   }

   static boolean knows(UUID id) {
      return STATES.containsKey(id);
   }

   static IpodUi.Page current() {
      return st().stack.peek();
   }

   @Nullable
   static IpodUi.Page leaving() {
      return slideProgress() < 1.0F ? st().leaving : null;
   }

   static int direction() {
      return st().direction;
   }

   static float slideProgress() {
      IpodUi.State var0 = st();
      return var0.leaving == null ? 1.0F : Motion.decelerate(Motion.progress(var0.slideStart, 320000000L));
   }

   static boolean sliding() {
      return leaving() != null;
   }

   static void update() {
      IpodUi.State var0 = st();
      if (var0.pending != null && System.nanoTime() >= var0.pendingAt) {
         runPending();
      }
   }

   static void playOrGoOn(int var0) {
      List var1 = IpodPlayer.tracks();
      MusicLibrary.Track var2 = IpodPlayer.current();
      if (var2 == null || var0 < 0 || var0 >= var1.size() || !((MusicLibrary.Track)var1.get(var0)).equals(var2)) {
         IpodPlayer.play(var0);
      } else if (!IpodPlayer.isPlaying()) {
         IpodPlayer.togglePause();
      }
   }

   private static void runPending() {
      IpodUi.State var0 = st();
      Runnable var1 = var0.pending;
      var0.pending = null;
      if (var1 != null) {
         var1.run();
      }
   }

   public static boolean back() {
      runPending();
      IpodUi.State var0 = st();
      if (var0.stack.size() <= 1) {
         return false;
      }

      var0.leaving = var0.stack.pop();
      var0.direction = -1;
      var0.slideStart = System.nanoTime();
      return true;
   }

   public static boolean center() {
      runPending();
      IpodUi.Page var0 = current();
      switch (var0.kind) {
         case LIST:
            List var1 = var0.rows.get();
            if (var0.selected < var1.size()) {
               var0.pressedAt = System.nanoTime();
               Runnable var4 = ((IpodUi.Row)var1.get(var0.selected)).action();
               if (var4 != null) {
                  st().pending = var4;
                  st().pendingAt = var0.pressedAt + 70000000L;
                  return true;
               }
            }

            return false;
         case COVER_FLOW:
            int var2 = IpodPlayer.tracks().size();
            if (var2 == 0) {
               return false;
            }

            int var3 = Mth.m_14045_(var0.selected, 0, var2 - 1);
            var0.pressedAt = System.nanoTime();
            st().pending = () -> {
               playOrGoOn(var3);
               open(nowPlaying());
            };
            st().pendingAt = var0.pressedAt + 70000000L;
            return true;
         case NOW_PLAYING:
            IpodPlayer.togglePause();
            return true;
         case MEDIA:
            if (var0.switchAt == 0L && (var0.job != null || playingSelected(var0))) {
               if (var0.job == null) {
                  IpodPlayer.togglePause();
               }
            } else {
               startMedia(var0);
            }

            return true;
         case WEB:
            if (WebPlayer.mine(var0.service) && WebPlayer.hasSong()) {
               WebPlayer.toggle();
            } else {
               WebPlayer.front(var0.service);
            }

            return true;
         case HELP:
            return move(1) || back(); // on to the next page, from the last one back to the menu
         default:
            return false;
      }
   }

   /** The play/pause key: it stops what is open and lets it go on, but never starts a song that nobody chose. */
   static void playPause() {
      if (current().kind == IpodUi.Kind.MEDIA) {
         center();
      } else if (current().kind == IpodUi.Kind.WEB ? WebPlayer.mine(current().service) : current().kind != IpodUi.Kind.NOW_PLAYING && !inSoundCategory() && WebPlayer.leads()) {
         WebPlayer.toggle();
      } else if (current().kind == IpodUi.Kind.WEB) {
         return;
      } else if (IpodPlayer.current() != null && !(inSoundCategory() && IpodPlayer.source() == Media.MUSIC)) {
         IpodPlayer.togglePause();
      }
   }

   /** Whether the file on this page is the one that plays (or waits), so that it can be wound. */
   static boolean windable(IpodUi.Page page) {
      return page == current() && page.switchAt == 0L && page.job == null && playingSelected(page);
   }

   public static boolean move(int var0) {
      runPending();
      IpodUi.Page var1 = current();
      if (var1.kind == IpodUi.Kind.COVER_FLOW) {
         int var6 = IpodPlayer.tracks().size();
         int var9 = var6 == 0 ? 0 : Mth.m_14045_(var1.selected + var0, 0, var6 - 1);
         if (var9 == var1.selected) {
            return false;
         }

         var1.selected = var9;
         var1.highlight.set(var9, Motion.rowOmega(var9 - var1.highlight.value()));
         var1.moved = var0 > 0 ? 1 : -1;
         var1.selectedAt = System.nanoTime();
         return true;
      } else if (var1.kind == IpodUi.Kind.MEDIA) {
         int var5 = var1.files.size();
         int var8 = var5 == 0 ? 0 : Mth.m_14045_(var1.selected + var0, 0, var5 - 1);
         if (var8 == var1.selected) {
            return false;
         }

         if (IpodPlayer.isScrubbing()) {
            IpodPlayer.endScrub();
         }

         var1.selected = var8;
         var1.moved = var0 > 0 ? 1 : -1;
         var1.selectedAt = System.nanoTime();
         var1.switchAt = var1.selectedAt + 350000000L;
         var1.job = null;
         var1.file = null;
         return true;
      } else if (var1.kind == IpodUi.Kind.PHOTO || var1.kind == IpodUi.Kind.HELP) {
         int var4 = var1.kind == IpodUi.Kind.HELP ? IpodHelp.STEPS.size() : var1.files.size();
         int var7 = var4 == 0 ? 0 : Mth.m_14045_(var1.selected + var0, 0, var4 - 1);
         if (var7 == var1.selected) {
            return false;
         }

         var1.selected = var7;
         var1.moved = var0 > 0 ? 1 : -1;
         var1.selectedAt = System.nanoTime();
         return true;
      } else {
         if (var1.kind != IpodUi.Kind.LIST) {
            return false;
         }

         int var2 = var1.rows.get().size();
         int var3 = var2 == 0 ? 0 : Mth.m_14045_(var1.selected + var0, 0, var2 - 1);
         if (var3 == var1.selected) {
            return false;
         }

         var1.selected = var3;
         var1.highlight.set(var3, Motion.rowOmega(var3 - var1.highlight.value()));
         var1.selectedAt = System.nanoTime();
         return true;
      }
   }

   public static boolean wantsWheel() {
      if (current().kind == IpodUi.Kind.PHOTO || current().kind == IpodUi.Kind.MEDIA) {
         return current().files.size() > 1;
      } else if (current().kind == IpodUi.Kind.HELP) {
         return true;
      } else if (current().kind == IpodUi.Kind.WEB) {
         return WebPlayer.mine(current().service) && WebPlayer.hasSong();
      } else if (current().kind == IpodUi.Kind.COVER_FLOW) {
         return !IpodPlayer.tracks().isEmpty();
      } else {
         return current().kind == IpodUi.Kind.NOW_PLAYING
            ? IpodPlayer.current() != null
            : current().kind == IpodUi.Kind.LIST && !current().rows.get().isEmpty();
      }
   }

   static void tick() {
      update();
      if (current().kind == IpodUi.Kind.NOW_PLAYING && IpodPlayer.current() == null) {
         back();
      }

      IpodUi.State var0 = st();
      quietSongs(var0);
      IpodUi.Page var1 = current();
      if (var1.kind == IpodUi.Kind.VIDEO_PREP && var1.job != null && var1.file != null && var1.job.state == VideoCache.State.READY && var0.pending == null) {
         var0.stack.pop();
         var0.leaving = null;
         if (playVideo(var1.file)) {
            open(nowPlaying());
         }
      }

      IpodUi.Page var2 = current();
      if (var2.kind == IpodUi.Kind.MEDIA) {
         if (var2.switchAt != 0L) {
            if (System.nanoTime() >= var2.switchAt) {
               startMedia(var2);
            }
         } else if (var2.job == null || var2.file == null) {
            int var4 = playingIndex(var2.media, var2.files);
            if (var4 >= 0 && var4 != var2.selected) {
               var2.selected = var4;
               var2.highlight.snap(var4);
            }
         } else if (var2.job.state == VideoCache.State.READY) {
            Path var3 = var2.file;
            var2.job = null;
            var2.file = null;
            if (playVideo(var3)) {
               prefetch(var2);
            }
         }
      }

      if (var0.leaving != null && Motion.progress(var0.slideStart, 320000000L) >= 1.0F) {
         var0.leaving = null;
      }
   }

   public static void reset() {
      IpodUi.State var0 = st();
      var0.stack.clear();
      var0.leaving = null;
      var0.pending = null;
      var0.stack.push(mainMenu());
   }

   private static void open(IpodUi.Page var0) {
      IpodUi.State var1 = st();
      var1.leaving = current();
      var1.stack.push(var0);
      var1.direction = 1;
      var1.slideStart = System.nanoTime();
   }

   private static String tr(String var0) {
      return Component.m_237115_(var0).getString();
   }

   private static IpodUi.Page list(String var0, boolean var1, Supplier<List<IpodUi.Row>> var2, @Nullable String var3) {
      return new IpodUi.Page(IpodUi.Kind.LIST, () -> tr(var0), var1, var2, var3);
   }

   private static IpodUi.Page mainMenu() {
      return new IpodUi.Page(IpodUi.Kind.LIST, () -> "TuneWheel", true, () -> {
         ArrayList var0 = new ArrayList();
         var0.add(new IpodUi.Row(tr("ipodmod.ui.music"), null, () -> {
            IpodPlayer.useSource(Media.MUSIC);
            IpodUi.Page var0x = musicMenu();
            var0x.media = Media.MUSIC;
            open(var0x);
         }));
         if (WebPlayer.available()) {
            for (WebPlayer.Service service : WebPlayer.Service.values()) {
               var0.add(new IpodUi.Row(service.title, null, () -> openWeb(service)));
            }
         }

         var0.add(new IpodUi.Row(tr("ipodmod.ui.videos"), null, () -> openMedia(Media.VIDEOS, "ipodmod.ui.no_videos")));
         var0.add(new IpodUi.Row(tr("ipodmod.ui.photos"), null, () -> openMedia(Media.PHOTOS, "ipodmod.ui.no_photos")));
         var0.add(new IpodUi.Row(tr("ipodmod.ui.podcasts"), null, () -> openMedia(Media.PODCASTS, "ipodmod.ui.no_podcasts")));
         var0.add(new IpodUi.Row(tr("ipodmod.ui.settings"), null, () -> open(settings())));
         // among the first eight, which are in view without scrolling: somebody new should see it
         var0.add(new IpodUi.Row(tr("ipodmod.ui.help"), null, () -> open(new IpodUi.Page(IpodUi.Kind.HELP, () -> tr("ipodmod.ui.help"), false, List::of, null))));
         var0.add(new IpodUi.Row(tr("ipodmod.ui.extras"), null, () -> open(extras())));
         var0.add(new IpodUi.Row(tr("ipodmod.ui.shuffle_songs"), null, () -> {
            if (IpodPlayer.shuffleAll()) {
               open(nowPlaying());
            }
         }));
         if (WebPlayer.leads()) {
            var0.add(new IpodUi.Row(tr("ipodmod.ui.now_playing"), null, () -> openWeb(WebPlayer.service())));
         } else if (IpodPlayer.current() != null) {
            var0.add(new IpodUi.Row(tr("ipodmod.ui.now_playing"), null, () -> open(nowPlaying())));
         }

         return var0;
      }, null);
   }

   private static void openWeb(WebPlayer.Service service) {
      IpodUi.Page page = new IpodUi.Page(IpodUi.Kind.WEB, () -> service.title, false, List::of, null);
      page.service = service;
      open(page);
      WebPlayer.open(service);
   }

   private static IpodUi.Page mediaList(Media var0, String var1) {
      List var2 = var0.scan();
      IpodUi.Page var3 = list(var0.titleKey, false, () -> {
         List var2x = var0.playable() && var0 == IpodPlayer.source() ? IpodPlayer.tracks() : var2;
         ArrayList var3x = new ArrayList();

         for (int var4x = 0; var4x < var2x.size(); var4x++) {
            MusicLibrary.Track var5x = (MusicLibrary.Track)var2x.get(var4x);
            String var6x = var5x.artist().isEmpty() ? var5x.title() : var5x.artist() + " - " + var5x.title();
            int var7 = var4x;

            Runnable var8 = switch (var0) {
               case VIDEOS -> () -> startVideo(var5x);
               case PHOTOS -> () -> open(photo(var2, var7));
               default -> () -> {
                  IpodPlayer.useSource(var0);
                  playOrGoOn(var7);
                  open(nowPlaying());
               };
            };
            var3x.add(new IpodUi.Row(var6x, null, var8));
         }

         return var3x;
      }, var1);
      var3.media = var0;
      MusicLibrary.Track var4 = IpodPlayer.current();
      if (var4 != null && var0 == IpodPlayer.source()) {
         int var5 = IpodPlayer.index();
         if (var0 == Media.VIDEOS) {
            var5 = -1;

            for (int var6 = 0; var6 < var2.size(); var6++) {
               if (VideoCache.audio(((MusicLibrary.Track)var2.get(var6)).audio()).equals(var4.audio())) {
                  var5 = var6;
               }
            }
         }

         var3.selected = Math.max(0, var5);
         var3.highlight.snap(var3.selected);
      }

      return var3;
   }

   private static void openMedia(Media var0, String var1) {
      List var2 = var0.scan();
      if (var2.isEmpty()) {
         open(mediaList(var0, var1));
      } else {
         int var3 = Math.max(0, playingIndex(var0, var2));
         if (var0 == Media.PHOTOS) {
            open(photo(var2, var3));
         } else {
            IpodUi.Page var4 = new IpodUi.Page(IpodUi.Kind.MEDIA, () -> tr(var0.titleKey), false, List::of, var1);
            var4.media = var0;
            var4.files = var2;
            var4.selected = var3;
            var4.highlight.snap(var3);
            open(var4);
            startMedia(var4);
         }
      }
   }

   private static void startMedia(IpodUi.Page var0) {
      var0.switchAt = 0L;
      var0.job = null;
      var0.file = null;
      if (!var0.files.isEmpty() && var0.media != null) {
         MusicLibrary.Track var1 = var0.files.get(Mth.m_14045_(var0.selected, 0, var0.files.size() - 1));
         if (isPlayingFile(var0.media, var1.audio())) {
            if (!IpodPlayer.isPlaying()) {
               IpodPlayer.togglePause();
            }
         } else {
            if (var0.media == Media.VIDEOS) {
               VideoCache.Job var2 = VideoCache.request(var1.audio());
               if (var2.state == VideoCache.State.READY && playVideo(var1.audio())) {
                  prefetch(var0);
               } else {
                  if (IpodPlayer.source() == Media.VIDEOS && IpodPlayer.isPlaying()) {
                     IpodPlayer.togglePause();
                  }

                  var0.job = var2;
                  var0.file = var1.audio();
               }
            } else {
               IpodPlayer.useSource(var0.media);
               List var4 = IpodPlayer.tracks();

               for (int var3 = 0; var3 < var4.size(); var3++) {
                  if (((MusicLibrary.Track)var4.get(var3)).audio().equals(var1.audio())) {
                     playOrGoOn(var3);
                     return;
                  }
               }
            }
         }
      }
   }

   private static void prefetch(IpodUi.Page var0) {
      int var1 = var0.selected;
      if (var1 + 1 < var0.files.size()) {
         VideoCache.request(var0.files.get(var1 + 1).audio());
      }

      if (var1 - 1 >= 0) {
         VideoCache.request(var0.files.get(var1 - 1).audio());
      }
   }

   static boolean playingSelected(IpodUi.Page var0) {
      return !var0.files.isEmpty() && isPlayingFile(var0.media, var0.files.get(Mth.m_14045_(var0.selected, 0, var0.files.size() - 1)).audio());
   }

   static boolean isPlayingFile(@Nullable Media var0, Path var1) {
      MusicLibrary.Track var2 = IpodPlayer.current();
      if (var2 != null && var0 != null && var0 != Media.PHOTOS && IpodPlayer.source() == var0) {
         return var0 == Media.VIDEOS ? VideoCache.audio(var1).equals(var2.audio()) : var1.equals(var2.audio());
      } else {
         return false;
      }
   }

   static int playingIndex(@Nullable Media var0, List<MusicLibrary.Track> var1) {
      for (int var2 = 0; var2 < var1.size(); var2++) {
         if (isPlayingFile(var0, ((MusicLibrary.Track)var1.get(var2)).audio())) {
            return var2;
         }
      }

      return -1;
   }

   static void filesChanged(Media var0) {
      for (IpodUi.Page var2 : st().stack) {
         if ((var2.kind == IpodUi.Kind.PHOTO || var2.kind == IpodUi.Kind.MEDIA) && var2.media == var0) {
            Path var3 = var2.files.isEmpty() ? null : var2.files.get(Mth.m_14045_(var2.selected, 0, var2.files.size() - 1)).audio();
            var2.files = var0.scan();
            int var4 = 0;

            for (int var5 = 0; var5 < var2.files.size(); var5++) {
               if (var2.files.get(var5).audio().equals(var3)) {
                  var4 = var5;
               }
            }

            var2.selected = var4;
            var2.highlight.snap(var4);
         }
      }
   }

   static int shownIndex(Media var0) {
      IpodUi.Page var1 = current();
      return (var1.kind == IpodUi.Kind.PHOTO || var1.kind == IpodUi.Kind.MEDIA) && var1.media == var0 ? var1.selected : -1;
   }

   private static IpodUi.Page photo(List<MusicLibrary.Track> var0, int var1) {
      IpodUi.Page var2 = new IpodUi.Page(IpodUi.Kind.PHOTO, () -> tr("ipodmod.ui.photos"), false, List::of, "ipodmod.ui.no_photos");
      var2.media = Media.PHOTOS;
      var2.files = var0;
      var2.selected = var1;
      var2.highlight.snap(var1);
      return var2;
   }

   static void startVideo(MusicLibrary.Track var0) {
      VideoCache.Job var1 = VideoCache.request(var0.audio());
      if (var1.state == VideoCache.State.READY) {
         if (playVideo(var0.audio())) {
            open(nowPlaying());
         }
      } else {
         IpodUi.Page var2 = new IpodUi.Page(IpodUi.Kind.VIDEO_PREP, var0::title, false, List::of, null);
         var2.media = Media.VIDEOS;
         var2.job = var1;
         var2.file = var0.audio();
         open(var2);
      }
   }

   static boolean playVideo(Path var0) {
      IpodPlayer.useSource(Media.VIDEOS);
      Path var1 = VideoCache.audio(var0);
      List var2 = IpodPlayer.tracks();

      for (int var3 = 0; var3 < var2.size(); var3++) {
         if (((MusicLibrary.Track)var2.get(var3)).audio().equals(var1)) {
            VideoCache.watched(var0);
            playOrGoOn(var3);
            return true;
         }
      }

      return false;
   }

   static boolean inMediaCategory() {
      for (IpodUi.Page var1 : st().stack) {
         if (var1.media != null) {
            return var1.media != Media.MUSIC;
         }
      }

      return false;
   }

   static boolean inSoundCategory() {
      for (IpodUi.Page var1 : st().stack) {
         if (var1.media != null) {
            return var1.media == Media.VIDEOS || var1.media == Media.PODCASTS;
         }
      }

      return false;
   }

   private static void quietSongs(IpodUi.State var0) {
      boolean var1 = inSoundCategory();
      if (!var1 && var0.wasInside && IpodPlayer.source() != Media.MUSIC && IpodPlayer.mine()) {
         IpodPlayer.useSource(Media.MUSIC);
         IpodPlayer.resumeSong();
      }

      if (var1 != var0.wasInside) {
         WebPlayer.inSoundCategory(var1);
      }

      var0.wasInside = var1;
      boolean web = current().kind == IpodUi.Kind.WEB;
      if (web && !var0.wasWeb && IpodPlayer.isPlaying()) {
         IpodPlayer.togglePause();
         var0.songWaits = true;
      } else if (!web && var0.songWaits) {
         // back without having started anything there: the song goes on
         var0.songWaits = false;
         if (!WebPlayer.leads() && IpodPlayer.source() == Media.MUSIC && IpodPlayer.current() != null && !IpodPlayer.isPlaying()) {
            IpodPlayer.togglePause();
         }
      }

      var0.wasWeb = web;
      boolean var2 = IpodPlayer.source() == Media.MUSIC && IpodPlayer.current() != null && IpodPlayer.mine();
      if (var1) {
         if (var2 && IpodPlayer.isPlaying()) {
            IpodPlayer.togglePause();
            var0.songPaused = true;
         }
      } else if (var0.songPaused) {
         var0.songPaused = false;
         if (var2 && !IpodPlayer.isPlaying()) {
            IpodPlayer.togglePause();
         }
      }
   }

   public static Media category() {
      for (IpodUi.Page var1 : st().stack) {
         if (var1.media != null) {
            return var1.media;
         }

         if (var1.kind == IpodUi.Kind.NOW_PLAYING) {
            return IpodPlayer.source();
         }
      }

      return Media.MUSIC;
   }

   private static IpodUi.Page musicMenu() {
      return new IpodUi.Page(
         IpodUi.Kind.LIST,
         () -> tr("ipodmod.ui.music"),
         true,
         () -> {
            List<IpodUi.Row> rows = new ArrayList<>();
            rows.add(new IpodUi.Row(tr("ipodmod.ui.cover_flow"), null, () -> open(coverFlow())));
            rows.add(new IpodUi.Row(tr("ipodmod.ui.artists"), null, () -> open(artists())));
            rows.add(new IpodUi.Row(tr("ipodmod.ui.songs"), null, () -> open(songs(null))));
            MusicLibrary.Track now = IpodPlayer.source() == Media.MUSIC ? IpodPlayer.current() : null;
            if (now != null) {
               rows.add(new IpodUi.Row(tr("ipodmod.ui.wrong"), null, () -> open(wrong(now))));
            }

            return rows;
         },
         null
      );
   }

   /** For a song that was given the cover or the lyrics of another one. */
   private static IpodUi.Page wrong(MusicLibrary.Track song) {
      IpodPlayer.refresh(); // its lyrics may only just have been found
      return new IpodUi.Page(IpodUi.Kind.LIST, song::title, false, ofSongs(tracks -> {
         List<IpodUi.Row> rows = new ArrayList<>();

         for (MusicLibrary.Track t : tracks) {
            if (t.audio().equals(song.audio())) {
               for (Rejected.What what : Rejected.What.values()) {
                  String key = "ipodmod.ui.wrong." + what.key();
                  if (what.of(t) != null) {
                     rows.add(new IpodUi.Row(tr(key), null, () -> IpodPlayer.reject(what, t)));
                  } else if (Rejected.any(what, t.audio())) {
                     rows.add(new IpodUi.Row(tr(key + ".back"), null, () -> IpodPlayer.takeBack(what, t)));
                  } else {
                     rows.add(new IpodUi.Row(tr(key + ".none"), null, null));
                  }
               }
            }
         }

         return rows;
      }), "ipodmod.gui.empty");
   }

   private static IpodUi.Page coverFlow() {
      IpodUi.Page var0 = new IpodUi.Page(IpodUi.Kind.COVER_FLOW, () -> tr("ipodmod.ui.cover_flow"), false, List::of, "ipodmod.gui.empty");
      CoverArt.retain(IpodPlayer.tracks());
      MusicLibrary.Track var1 = IpodPlayer.current();
      if (var1 != null) {
         var0.selected = Math.max(0, IpodPlayer.tracks().indexOf(var1));
      }

      var0.highlight.snap(var0.selected);
      return var0;
   }

   /** The rows are asked for several times in every frame, but there are other ones only when the songs have changed. */
   private static Supplier<List<IpodUi.Row>> ofSongs(Function<List<MusicLibrary.Track>, List<IpodUi.Row>> rows) {
      return new Supplier<>() {
         @Nullable
         private List<MusicLibrary.Track> songs;
         private String language = "";
         private List<IpodUi.Row> made = List.of();

         @Override
         public List<IpodUi.Row> get() {
            List<MusicLibrary.Track> now = IpodPlayer.tracks();
            String unknown = tr("ipodmod.ui.unknown_artist");
            if (now != this.songs || !unknown.equals(this.language)) {
               this.songs = now;
               this.language = unknown;
               this.made = rows.apply(now);
            }

            return this.made;
         }
      };
   }

   private static IpodUi.Page songs(@Nullable String var0) {
      Supplier<String> var1 = var0 == null ? () -> tr("ipodmod.ui.songs") : () -> var0.isEmpty() ? tr("ipodmod.ui.unknown_artist") : var0;
      IpodUi.Page var2 = new IpodUi.Page(IpodUi.Kind.LIST, var1, false, ofSongs(var1x -> {
         List<IpodUi.Row> var2x = new ArrayList<>();

         for (int var3x = 0; var3x < var1x.size(); var3x++) {
            MusicLibrary.Track var4x = var1x.get(var3x);
            if (var0 == null || var4x.artist().equalsIgnoreCase(var0)) {
               int var5 = var3x;
               // among all songs with the artist: they are in the order of their files, mostly by artist
               var2x.add(new IpodUi.Row(var4x.title(), var0 == null ? var4x.artist() : null, () -> {
                  playOrGoOn(var5);
                  open(nowPlaying());
               }));
            }
         }

         return var2x;
      }), "ipodmod.gui.empty");
      MusicLibrary.Track var3 = IpodPlayer.current();
      if (var3 != null) {
         int var4 = 0;

         for (MusicLibrary.Track var6 : IpodPlayer.tracks()) {
            if (var0 == null || var6.artist().equalsIgnoreCase(var0)) {
               if (var6.equals(var3)) {
                  var2.selected = var4;
                  break;
               }

               var4++;
            }
         }
      }

      return var2;
   }

   private static IpodUi.Page artists() {
      return list("ipodmod.ui.artists", false, ofSongs(tracks -> {
         TreeSet<String> var0 = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

         for (MusicLibrary.Track var2 : tracks) {
            var0.add(var2.artist());
         }

         List<IpodUi.Row> var4 = new ArrayList<>();

         for (String var3 : var0) {
            var4.add(new IpodUi.Row(var3.isEmpty() ? tr("ipodmod.ui.unknown_artist") : var3, null, () -> open(songs(var3))));
         }

         return var4;
      }), "ipodmod.gui.empty");
   }

   private static IpodUi.Page extras() {
      return list(
         "ipodmod.ui.extras",
         true,
         () -> List.of(
            new IpodUi.Row(tr("ipodmod.ui.clock"), null, () -> open(new IpodUi.Page(IpodUi.Kind.CLOCK, () -> tr("ipodmod.ui.clock"), false, List::of, null)))
         ),
         null
      );
   }

   private static IpodUi.Page settings() {
      return list(
         "ipodmod.ui.settings",
         true,
         () -> {
            return List.of(
               new IpodUi.Row(tr("ipodmod.ui.about"), null, () -> open(new IpodUi.Page(IpodUi.Kind.ABOUT, () -> tr("ipodmod.ui.about"), false, List::of, null))),
               new IpodUi.Row(tr("ipodmod.ui.shuffle"), tr(IpodPlayer.shuffle() ? "ipodmod.ui.shuffle_on" : "ipodmod.ui.off"), IpodPlayer::toggleShuffle),
               new IpodUi.Row(tr("ipodmod.ui.repeat"), tr(switch (IpodPlayer.repeat()) {
                  case OFF -> "ipodmod.ui.off";
                  case ONE -> "ipodmod.ui.repeat_one";
                  case ALL -> "ipodmod.ui.repeat_all";
               }), IpodPlayer::cycleRepeat),
               new IpodUi.Row(tr("ipodmod.ui.automix"), tr(AutoMix.enabled() ? "ipodmod.ui.on" : "ipodmod.ui.off"), AutoMix::toggle),
               new IpodUi.Row(tr("ipodmod.screen.lyrics"), tr(IpodSettings.viewing().lyrics ? "ipodmod.ui.on" : "ipodmod.ui.off"), IpodPlayer::toggleLyrics),
               new IpodUi.Row(tr("ipodmod.ui.online"), tr(IpodSettings.viewing().online ? "ipodmod.ui.on" : "ipodmod.ui.off"), IpodPlayer::toggleOnline),
               new IpodUi.Row(tr("ipodmod.ui.background"), null, () -> open(backgrounds())),
               new IpodUi.Row(
                  tr("ipodmod.ui.menu_music"),
                  MenuMusic.level() == 0 ? tr("ipodmod.ui.off") : Component.m_237110_("ipodmod.ui.percent", MenuMusic.level()).getString(),
                  MenuMusic::cycleLevel
               )
            );
         },
         null
      );
   }

   private static IpodUi.Page backgrounds() {
      return list(
         "ipodmod.ui.background",
         false,
         () -> {
            ArrayList var0 = new ArrayList();
            String var1 = Backgrounds.chosenKey();
            var0.add(
               new IpodUi.Row(tr("ipodmod.ui.background_default"), var1 == null ? tr("ipodmod.ui.background_chosen") : null, () -> Backgrounds.choose(null))
            );

            for (Backgrounds.BuiltIn var3 : Backgrounds.BUILT_IN) {
               String var4 = Backgrounds.key(var3);
               var0.add(new IpodUi.Row(tr(var3.nameKey()), var4.equals(var1) ? tr("ipodmod.ui.background_chosen") : null, () -> Backgrounds.choose(var4)));
            }

            for (Path var6 : Backgrounds.list()) {
               if (Backgrounds.job(var6) == null) {
                  Backgrounds.request(var6);
               }

               String var7 = Backgrounds.key(var6);
               var0.add(new IpodUi.Row(Backgrounds.name(var6), backgroundState(var6, var7.equals(var1)), () -> Backgrounds.choose(var7)));
            }

            return var0;
         },
         null
      );
   }

   @Nullable
   private static String backgroundState(Path var0, boolean var1) {
      VideoCache.Job var2 = Backgrounds.job(var0);
      if (var2 != null && var2.state == VideoCache.State.FAILED) {
         return tr("ipodmod.ui.background_failed");
      } else if (var2 != null && var2.state != VideoCache.State.READY) {
         return Component.m_237110_("ipodmod.ui.background_preparing", Math.round(var2.progress * 100.0F)).getString();
      } else {
         return var1 ? tr("ipodmod.ui.background_chosen") : null;
      }
   }

   private static IpodUi.Page nowPlaying() {
      return new IpodUi.Page(IpodUi.Kind.NOW_PLAYING, () -> tr("ipodmod.screen.now_playing"), false, List::of, null);
   }

   enum Kind {
      LIST,
      COVER_FLOW,
      NOW_PLAYING,
      CLOCK,
      ABOUT,
      PHOTO,
      VIDEO_PREP,
      MEDIA,
      WEB,
      HELP;
   }

   static final class Page {
      final IpodUi.Kind kind;
      final Supplier<String> title;
      final boolean narrow;
      final Supplier<List<IpodUi.Row>> rows;
      @Nullable
      final String emptyKey;
      int selected;
      int scrollTop;
      final Motion.Spring highlight = new Motion.Spring(0.0F, 24.0F);
      final Motion.Spring scroll = new Motion.Spring(0.0F, 24.0F);
      long selectedAt;
      long pressedAt;
      boolean shown;
      int moved;
      @Nullable
      Media media;
      @Nullable
      WebPlayer.Service service;
      List<MusicLibrary.Track> files = List.of();
      @Nullable
      VideoCache.Job job;
      @Nullable
      Path file;
      long switchAt;

      Page(IpodUi.Kind var1, Supplier<String> var2, boolean var3, Supplier<List<IpodUi.Row>> var4, @Nullable String var5) {
         this.kind = var1;
         this.title = var2;
         this.narrow = var3;
         this.rows = var4;
         this.emptyKey = var5;
      }

      void ensureVisible(int var1, int var2) {
         if (this.selected < this.scrollTop) {
            this.scrollTop = this.selected;
         }

         if (this.selected >= this.scrollTop + var1) {
            this.scrollTop = this.selected - var1 + 1;
         }

         this.scrollTop = Mth.m_14045_(this.scrollTop, 0, Math.max(0, var2 - var1));
      }
   }

   record Row(String label, @Nullable String value, @Nullable Runnable action) {
   }

   private static final class State {
      final Deque<IpodUi.Page> stack = new ArrayDeque<>();
      @Nullable
      IpodUi.Page leaving;
      int direction;
      long slideStart;
      @Nullable
      Runnable pending;
      long pendingAt;
      boolean songPaused;
      boolean wasInside;
      boolean wasWeb;
      boolean songWaits;

      State() {
         this.stack.push(IpodUi.mainMenu());
      }
   }
}
