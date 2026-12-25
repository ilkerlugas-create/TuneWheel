package dev.ipodmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

public class IpodScreen extends Screen {
   private static final int BACKDROP_TOP = 436207616;
   private static final int BACKDROP_BOTTOM = 1291845632;
   private static final int PLAIN_TOP = Integer.MIN_VALUE;
   private static final int PLAIN_BOTTOM = -1509949440;
   private static final int GLASS_TOP = -1641140685;
   private static final int GLASS_BOTTOM = -1340203486;
   private static final int RIM_TOP = 1308622847;
   private static final int RIM_BOTTOM = 352321535;
   private static final int SHADOW = 1073741824;
   private static final int HAIRLINE = 536870911;
   private static final int TEXT = -657929;
   private static final int TEXT_2 = -6645087;
   private static final int TEXT_3 = -9539979;
   private static final int ACCENT = -51361;
   private static final int ROW_NOW = 536870911;
   private static final int ROW_HOVER = 318767103;
   private static final int ROW_PRESS = 452984831;
   private static final int CHIP = 452984831;
   private static final int CHIP_HOVER = 872415231;
   private static final int CHIP_RIM = 536870911;
   private static final int BUTTON_HOVER = 536870911;
   private static final int PLAY_DISC = -1184272;
   private static final int PLAY_DISC_HOVER = -1;
   private static final int PLAY_ICON = -14935010;
   private static final int BAR_TRACK = 788529151;
   private static final int BAR_FILL = -419430401;
   private static final int COVER_EMPTY = 536870911;
   private static final int COVER_RIM = 452984831;
   private static final int NOTE = -1711276033;
   private static final int SCROLL_BAR = 1728053247;
   private static final int MAX_W = 340;
   private static final int MAX_H = 330;
   private static final int MARGIN = 14;
   private static final int PAD = 12;
   private static final int RADIUS = 14;
   private static final int HEADER = 44;
   private static final int FOOTER = 50;
   private static final int ROW_H = 24;
   private static final float TITLE_EM = 12.0F;
   private static final float ROW_EM = 8.5F;
   private static final float SMALL_EM = 7.5F;
   private static final float CHIP_EM = 7.5F;
   private static final float NOW_EM = 8.5F;
   private static final float CAP = 0.716F;
   private static final long OPEN = 220000000L;
   private static final long BACKDROP_IN = 180000000L;
   private static final long CLOSE = 140000000L;
   private static final long ROW_IN = 180000000L;
   private static final long ROW_FIRST = 40000000L;
   private static final long ROW_STAGGER = 20000000L;
   private static final long COVER_IN = 160000000L;
   private static final long ICON_MORPH = 140000000L;
   private static final long SCROLL_BAR_HOLD = 700000000L;
   private static final long SCROLL_BAR_OUT = 300000000L;
   private static final int STAGGERED = 8;
   private static final float RISE = 10.0F;
   private static final int HOLD_TICKS = 6;
   private static final float SINK = 8.0F;
   private static final float ROW_RISE = 6.0F;
   private static final float FROM_SCALE = 0.95F;
   private static final float SCROLL_OMEGA = 28.0F;
   private static final float HOVER_TAU = 0.025F;
   private final Media media;
   private List<MusicLibrary.Track> files = List.of();
   @Nullable
   private MusicLibrary.Track photo;
   private long photoAt;
   private int photoIndex;
   @Nullable
   private MusicLibrary.Track video;
   @Nullable
   private VideoCache.Job videoJob;
   private boolean videoStarted;
   @Nullable
   private MusicLibrary.Track podcast;
   private boolean direct;
   private int viewIndex;
   private long switchAt;
   private final IpodScreen.Control folder = new IpodScreen.Control(this::openFolder);
   private final IpodScreen.Control add = new IpodScreen.Control(this::openForAdding);
   private final String addLabel;
   private float addW;
   @Nullable
   private String notice;
   private long noticeAt;
   private float noticeFor = 2.5F;
   @Nullable
   private Set<String> known;
   private final Map<String, Long> waiting = new HashMap<>();
   /** What is in the folder now; it is looked through beside the game, as there may be thousands of files. */
   @Nullable
   private CompletableFuture<List<MusicLibrary.Found>> looking;
   private int watchTicks;
   private static volatile boolean busy;
   private static volatile boolean copying;
   private final IpodScreen.Control refresh = new IpodScreen.Control(this::reload);
   private final IpodScreen.Control prev = new IpodScreen.Control(() -> {
      IpodControls.wakeUp();
      IpodPlayer.previous();
   });
   private final IpodScreen.Control play = new IpodScreen.Control(this::playPause);
   private final IpodScreen.Control next = new IpodScreen.Control(() -> {
      IpodControls.wakeUp();
      IpodPlayer.next();
   });
   private final IpodScreen.Control[] controls = new IpodScreen.Control[]{this.folder, this.refresh, this.prev, this.play, this.next, this.add};
   private final String folderLabel;
   private final String refreshLabel = Component.m_237115_("ipodmod.gui.refresh").getString();
   private final Map<String, String> fitted = new HashMap<>();
   private int px0;
   private int py0;
   private int px1;
   private int py1;
   private int lx0;
   private int ly0;
   private int lx1;
   private int ly1;
   private int fy0;
   private long openedAt;
   private long closingAt;
   private long rowsAt;
   private long lastFrame;
   private long scrolledAt;
   private float dt;
   private final Motion.Spring scroll = new Motion.Spring(0.0F, 28.0F);
   private final Motion.Spring highlight = new Motion.Spring(0.0F, 24.0F);
   private int highlightIndex = -1;
   private float highlightShown;
   private float eqLevel;
   private float[] hover = new float[0];
   private int pressedRow = -1;
   private long pressedRowAt;
   private boolean wasPlaying;
   private long playChangedAt;
   private final Set<Integer> keysDown = new HashSet<>();
   private int holdDir;
   private int holdTicks;
   private final Map<MusicLibrary.Track, Long> coverSeen = new HashMap<>();

   public IpodScreen() {
      this(Media.MUSIC);
   }

   public IpodScreen(Media var1) {
      super(Component.m_237115_(var1.titleKey));
      this.media = var1;
      this.folderLabel = Component.m_237115_(var1.folderKey).getString();
      this.addLabel = var1 == Media.MUSIC ? "" : Component.m_237115_("ipodmod.gui.add." + var1.name().toLowerCase(Locale.ROOT)).getString();
   }

   private boolean live() {
      return this.media.playable() && this.media == IpodPlayer.source();
   }

   private List<MusicLibrary.Track> items() {
      return this.live() ? IpodPlayer.tracks() : this.files;
   }

   /** Which row plays; -1: none, or one that isn't in the folder any more. */
   private int nowIndex() {
      MusicLibrary.Track var1 = IpodPlayer.current();
      if (this.media == Media.VIDEOS && var1 != null && IpodPlayer.source() == Media.VIDEOS) {
         for (int var2 = 0; var2 < this.files.size(); var2++) {
            if (VideoCache.audio(this.files.get(var2).audio()).equals(var1.audio())) {
               return var2;
            }
         }

         return -1;
      } else {
         int now = IpodPlayer.index();
         return this.live() && var1 != null && now >= 0 && now < this.items().size() && this.items().get(now).audio().equals(var1.audio()) ? now : -1;
      }
   }

   private void openFolder() {
      Util.m_137581_().m_137644_(this.media.folder().toFile());
   }

   private void rescan() {
      if (this.live()) {
         IpodPlayer.refresh();
      } else {
         this.files = this.media.scan();
      }
   }

   @Override
   protected void m_7856_() {
      boolean var1 = this.openedAt == 0L;
      if (var1) {
         this.rescan();
         this.openedAt = this.rowsAt = System.nanoTime();
         this.wasPlaying = IpodPlayer.isPlaying();
         this.known = this.names();
         this.openDirect();
      }

      int var2 = Math.min(340, this.f_96543_ - 28);
      int var3 = Math.min(330, this.f_96544_ - 28);
      this.px0 = (this.f_96543_ - var2) / 2;
      this.px1 = this.px0 + var2;
      this.py0 = (this.f_96544_ - var3) / 2;
      this.py1 = this.py0 + var3;
      this.lx0 = this.px0 + 6;
      this.lx1 = this.px1 - 6;
      this.ly0 = this.py0 + 44 + 2;
      this.fy0 = this.py1 - 50;
      this.ly1 = this.fy0 - 2;
      this.fitted.clear();
      float var4 = 16.0F;
      float var5 = this.py0 + 20;
      float var6 = this.textWidth(this.refreshLabel, 7.5F, false) + 18.0F;
      float var7 = this.textWidth(this.folderLabel, 7.5F, false) + 18.0F;
      this.refresh.place(this.px1 - 12 - var6 / 2.0F, var5, var6, var4);
      this.folder.place(this.refresh.left() - 6.0F - var7 / 2.0F, var5, var7, var4);
      this.addW = this.addLabel.isEmpty() ? 0.0F : this.textWidth(this.addLabel, 7.5F, false) + 18.0F;
      this.placeAdd();
      float var8 = this.fy0 + 25.0F;
      this.next.place(this.px1 - 12 - 11, var8, 22.0F, 22.0F);
      this.play.place(this.next.cx - 27.0F, var8, 28.0F, 28.0F);
      this.prev.place(this.play.cx - 27.0F, var8, 22.0F, 22.0F);
      if (var1) {
         int var9 = this.nowIndex();
         this.scroll.snap(this.clampScroll(var9 < 0 ? 0.0F : (var9 + 0.5F) * 24.0F - (this.ly1 - this.ly0) / 2.0F));
      } else {
         this.scroll.snap(this.clampScroll(this.scroll.target()));
      }
   }

   private void openDirect() {
      if (this.media != Media.MUSIC) {
         this.files = this.media.scan();
         if (!this.files.isEmpty()) {
            int var1 = IpodUi.shownIndex(this.media);
            if (var1 < 0) {
               var1 = IpodUi.playingIndex(this.media, this.files);
            }

            this.direct = true;
            this.view(Mth.m_14045_(var1, 0, this.files.size() - 1), true);
         }
      }
   }

   private boolean viewing() {
      return this.photo != null || this.video != null || this.podcast != null;
   }

   /** How much of the list is covered by what is being viewed: its glass is see-through, so the list has to go. */
   private float covered() {
      if (!this.viewing()) {
         return 0.0F;
      } else if (this.direct) {
         return 1.0F;
      } else {
         return this.photo != null && !PhotoView.SCREEN.ready() && !PhotoView.broken(this.photo.audio()) ? 0.0F : Motion.decelerate(Motion.progress(this.photoAt, 180000000L));
      }
   }

   private void view(int var1, boolean var2) {
      MusicLibrary.Track var3 = this.files.get(var1);
      this.viewIndex = var1;
      if (var2) {
         this.photoAt = System.nanoTime();
      }

      if (this.media == Media.PHOTOS) {
         if (!PhotoView.broken(var3.audio())) {
            PhotoView.SCREEN.load(var3.audio());
         }

         this.photo = var3;
         this.photoIndex = var1;
      } else {
         if (this.media == Media.VIDEOS) {
            this.video = var3;
            this.videoJob = null;
            this.videoStarted = false;
         } else {
            this.podcast = var3;
         }

         if (var2) {
            this.startView();
         } else {
            this.switchAt = System.nanoTime() + 300000000L;
         }
      }
   }

   private void step(int var1) {
      if (!this.files.isEmpty()) {
         int var2 = Mth.m_14045_(this.viewIndex + var1, 0, this.files.size() - 1);
         if (var2 != this.viewIndex) {
            if (IpodPlayer.isScrubbing()) {
               IpodPlayer.endScrub();
            }

            IpodSfx.play(IpodSfx.Sfx.TICK);
            this.view(var2, false);
         }
      }
   }

   private void startView() {
      this.switchAt = 0L;
      IpodControls.wakeUp();
      if (this.video != null) {
         this.videoJob = VideoCache.request(this.video.audio());
         this.videoStarted = false;
         if (this.videoJob.state == VideoCache.State.READY) {
            this.videoStarted = IpodUi.playVideo(this.video.audio());
            this.prefetch();
         } else if (IpodPlayer.source() == Media.VIDEOS && IpodPlayer.isPlaying()) {
            IpodPlayer.togglePause();
         }
      } else if (this.podcast != null) {
         if (IpodUi.isPlayingFile(Media.PODCASTS, this.podcast.audio())) {
            if (!IpodPlayer.isPlaying()) {
               IpodPlayer.togglePause();
            }

            return;
         }

         IpodPlayer.useSource(Media.PODCASTS);
         List var1 = IpodPlayer.tracks();

         for (int var2 = 0; var2 < var1.size(); var2++) {
            if (((MusicLibrary.Track)var1.get(var2)).audio().equals(this.podcast.audio())) {
               IpodUi.playOrGoOn(var2);
               break;
            }
         }
      }
   }

   private void placeAdd() {
      if (this.addW > 0.0F) {
         if (this.viewing()) {
            this.add.place(this.px1 - 12 - this.addW / 2.0F, this.py0 + 15, this.addW, 16.0F);
         } else {
            this.add.place(this.refresh.left() - 6.0F - this.addW / 2.0F, this.py0 + 20, this.addW, 16.0F);
         }
      }
   }

   private void openForAdding() {
      Path var1 = this.media.folder();

      try {
         Files.createDirectories(var1);
      } catch (IOException var3) {
         LogUtils.getLogger().warn("iPod: could not make {}", var1, var3);
      }

      Util.m_137581_().m_137644_(var1.toFile());
      this.notice = Component.m_237115_("ipodmod.gui.folder_opened").getString();
      this.noticeAt = System.nanoTime();
      this.noticeFor = 5.0F;
   }

   private Set<String> names() {
      Set<String> names = new HashSet<>();

      try {
         for (MusicLibrary.Found f : MusicLibrary.look(this.media).files()) {
            names.add(this.media.inside(f.file()));
         }
      } catch (IOException e) {
      }

      return names;
   }

   void tagsRead(Media media) {
      if (this.media == media && !this.live()) {
         this.files = media.scan();
      }
   }

   private void watchFolder() {
      if (this.looking == null) {
         if (++this.watchTicks >= 20) {
            this.watchTicks = 0;
            this.looking = CompletableFuture.supplyAsync(() -> {
               try {
                  return MusicLibrary.look(this.media).files();
               } catch (IOException e) {
                  throw new CompletionException(e);
               }
            }, Util.m_183991_());
         }
      } else if (this.looking.isDone()) {
         CompletableFuture<List<MusicLibrary.Found>> looked = this.looking;
         this.looking = null;
         if (!looked.isCompletedExceptionally()) {
            this.watch(looked.join());
         }
      }
   }

   /** A file that is new counts as soon as it has stopped growing. */
   private void watch(List<MusicLibrary.Found> files) {
      List<Path> added = new ArrayList<>();
      Set<String> there = new HashSet<>();

      for (MusicLibrary.Found f : files) {
         String name = this.media.inside(f.file());
         there.add(name);
         if (!this.known.contains(name)) {
            try {
               long size = Files.size(f.file());
               Long before = this.waiting.put(name, size);
               if (before != null && before == size && size > 0L) {
                  added.add(f.file());
               }
            } catch (IOException e) {
               // gone again
            }
         }
      }

      boolean gone = this.known.retainAll(there);
      this.waiting.keySet().retainAll(there);
      if (!added.isEmpty()) {
         imported(this.media, added, added.size());
      } else if (gone && this.media == Media.MUSIC) {
         this.rescan();
      }
   }

   @Override
   public void m_7400_(List<Path> var1) {
      if (!busy && !var1.isEmpty()) {
         busy = true;
         Media var2 = this.media;
         List var3 = List.copyOf(var1);
         Thread var4 = new Thread(() -> importFiles(var2, var3), "iPod add files");
         var4.setDaemon(true);
         var4.start();
      }
   }

   private static void importFiles(Media var0, List<Path> var1) {
      ArrayList var2 = new ArrayList();
      copying = !var1.isEmpty();

      try {
         Path var3 = var0.folder().toAbsolutePath().normalize();
         Files.createDirectories(var3);

         for (Path var5 : var1) {
            try {
               Path var6 = var5.toAbsolutePath().normalize();
               if (Files.isRegularFile(var6) && var0.accepts(var6)) {
                  if (var3.equals(var6.getParent())) {
                     var2.add(var6);
                  } else {
                     Path var7 = freeName(var3, var6.getFileName().toString());
                     Files.copy(var6, var7);
                     var2.add(var7);
                  }
               }
            } catch (Exception var12) {
               LogUtils.getLogger().warn("iPod: could not add {}", var5, var12);
            }
         }
      } catch (Exception var13) {
         LogUtils.getLogger().warn("iPod: could not add files", var13);
      } finally {
         copying = false;
         busy = false;
      }

      int var15 = var1.size();
      Minecraft.m_91087_().execute(() -> imported(var0, var2, var15));
   }

   private static Path freeName(Path var0, String var1) {
      Path var2 = var0.resolve(var1);
      int var3 = var1.lastIndexOf(46);
      String var4 = var3 > 0 ? var1.substring(0, var3) : var1;
      String var5 = var3 > 0 ? var1.substring(var3) : "";

      for (int var6 = 2; Files.exists(var2); var6++) {
         var2 = var0.resolve(var4 + " (" + var6 + ")" + var5);
      }

      return var2;
   }

   private static void imported(Media var0, List<Path> var1, int var2) {
      if (var2 != 0) {
         if (var0 == Media.VIDEOS) {
            for (Path var4 : var1) {
               VideoCache.request(var4);
            }
         }

         IpodUi.filesChanged(var0);
         if (var0.playable() && IpodPlayer.source() == var0) {
            IpodPlayer.refresh();
         }

         if (Minecraft.m_91087_().f_91080_ instanceof IpodScreen var5 && var5.media == var0) {
            var5.showImported(var1);
         }
      }
   }

   private void showImported(List<Path> var1) {
      this.notice = var1.isEmpty()
         ? Component.m_237115_("ipodmod.gui.added_none").getString()
         : Component.m_237110_("ipodmod.gui.added", var1.size()).getString();
      this.noticeAt = System.nanoTime();
      this.noticeFor = 2.5F;
      if (this.known != null) {
         for (Path var3 : var1) {
            this.known.add(this.media.inside(var3));
            this.waiting.remove(this.media.inside(var3));
         }

         this.looking = null; // it may have begun before these were there
      }

      if (!var1.isEmpty()) {
         boolean first = this.items().size() <= var1.size();
         if (this.media != Media.MUSIC || first) {
            this.rowsAt = System.nanoTime(); // not for every song of an album that is being copied
         }

         if (this.media == Media.MUSIC) {
            this.rescan();
         } else {
            this.files = this.media.scan();
            Path var4 = ((Path)var1.get(0)).toAbsolutePath().normalize();

            for (int var5 = 0; var5 < this.files.size(); var5++) {
               if (this.files.get(var5).audio().toAbsolutePath().normalize().equals(var4)) {
                  this.direct = true;
                  this.view(var5, true);
                  return;
               }
            }
         }
      }
   }

   private void noticeView(GuiGraphics var1, float var2) {
      String var3 = copying ? Component.m_237115_("ipodmod.gui.adding").getString() : this.notice;
      if (var3 != null) {
         float var4 = (float)(System.nanoTime() - this.noticeAt) / 1.0E9F;
         float var5 = copying ? 1.0F : Mth.m_14036_((this.noticeFor - var4) / 0.3F, 0.0F, 1.0F);
         if (!(var5 <= 0.0F)) {
            float var6 = this.textWidth(var3, 7.5F, false);
            float var7 = (this.px0 + this.px1) / 2.0F;
            float var8 = this.fy0 - 14.0F;
            GuiGlass.rect(var1, var7 - var6 / 2.0F - 9.0F, var8 - 8.0F, var7 + var6 / 2.0F + 9.0F, var8 + 8.0F, 8.0F, Motion.fade(-535028706, var2 * var5));
            this.text(var1, var3, var7 - var6 / 2.0F, var8 + 3.0F, 7.5F, false, -657929, var2 * var5);
         }
      }
   }

   /** While an arrow key is held down: which way it goes, how fast, and where in the file it is. */
   private void windView(GuiGraphics g, float alpha) {
      if (IpodPlayer.isScrubbing()) {
         String speed = IpodPlayer.scrubSpeed() + "×";
         String at = clock(IpodPlayer.positionMs()) + " / " + clock(IpodPlayer.durationMs());
         float speedW = this.textWidth(speed, 8.5F, true);
         float w = 9.0F + 5.0F + speedW + 9.0F + this.textWidth(at, 8.5F, false);
         float x = (this.px0 + this.px1 - w) / 2.0F;
         float y = this.fy0 - 14.0F;
         GuiGlass.rect(g, x - 11.0F, y - 9.0F, x + w + 11.0F, y + 9.0F, 9.0F, Motion.fade(-535028706, alpha));
         int dir = IpodPlayer.scrubDir() > 0 ? 1 : -1;

         for (int i = 0; i < 2; i++) {
            float from = x + 4.5F + dir * (i * 4.5F - 4.5F);
            GuiGlass.poly(g, Motion.fade(-657929, alpha), from, y - 3.6F, from + dir * 4.5F, y, from, y + 3.6F);
         }

         this.text(g, speed, x + 14.0F, y + 3.0F, 8.5F, true, -657929, alpha);
         this.text(g, at, x + 14.0F + speedW + 9.0F, y + 3.0F, 8.5F, false, -3289647, alpha);
      }
   }

   private void prefetch() {
      if (this.viewIndex + 1 < this.files.size()) {
         VideoCache.request(this.files.get(this.viewIndex + 1).audio());
      }

      if (this.viewIndex > 0) {
         VideoCache.request(this.files.get(this.viewIndex - 1).audio());
      }
   }

   /** The file that is being looked at; not a photo. */
   @Nullable
   private MusicLibrary.Track viewed() {
      return this.video != null ? this.video : this.podcast;
   }

   /** Whether the arrow keys can wind now: what is on the screen has to be what plays. */
   private boolean canWind() {
      MusicLibrary.Track shown = this.viewed();
      return this.closingAt == 0L
         && (shown == null ? IpodPlayer.current() != null : this.switchAt == 0L && IpodUi.isPlayingFile(this.media, shown.audio()));
   }

   /** An arrow key was let go: after a short press it goes to the next file, after a long one the winding ends. */
   private void letGo(boolean skip) {
      int dir = this.holdDir;
      int ticks = this.holdTicks;
      this.holdDir = 0;
      this.holdTicks = 0;
      if (dir != 0) {
         if (ticks >= HOLD_TICKS) {
            IpodPlayer.endScrub();
         } else if (skip) {
            if (this.viewing()) {
               if (this.direct) {
                  this.step(dir);
               }
            } else {
               IpodSfx.play(IpodSfx.Sfx.BUTTON);
               IpodControls.wakeUp();
               if (dir > 0) {
                  IpodPlayer.next();
               } else {
                  IpodPlayer.previous();
               }
            }
         }
      }
   }

   @Override
   public boolean m_7920_(int var1, int var2, int var3) {
      this.keysDown.remove(var1);
      if (this.holdDir != 0 && (this.holdDir > 0 ? IpodControls.NEXT : IpodControls.PREVIOUS).m_90832_(var1, var2)) {
         this.letGo(true);
         return true;
      } else {
         return super.m_7920_(var1, var2, var3);
      }
   }

   private void playPause() {
      MusicLibrary.Track shown = this.viewed();
      if (shown != null && this.switchAt != 0L) {
         this.startView();
         return;
      }

      // a video that is still being prepared: the song or video from before must not go on instead
      if (shown != null ? !IpodUi.isPlayingFile(this.media, shown.audio()) : (this.media == Media.VIDEOS || this.media == Media.PODCASTS) && !this.live()) {
         return;
      }

      if (IpodControls.wakeUp()) {
         if (!IpodPlayer.isPlaying()) {
            IpodPlayer.togglePause();
         }
      } else {
         IpodPlayer.togglePause();
      }
   }

   private void reload() {
      this.rescan();
      this.rowsAt = System.nanoTime();
      this.scroll.snap(this.clampScroll(this.scroll.target()));
   }

   private float maxScroll() {
      return Math.max(0, this.items().size() * 24 - (this.ly1 - this.ly0));
   }

   private void closePhoto() {
      this.photo = null;
      PhotoView.SCREEN.release();
   }

   private float clampScroll(float var1) {
      return Mth.m_14036_(var1, 0.0F, this.maxScroll());
   }

   @Override
   public boolean m_6375_(double var1, double var3, int var5) {
      if (this.closingAt != 0L) {
         return true;
      }

      if (var5 == 0 && this.addW > 0.0F && this.add.contains(var1, var3)) {
         this.add.pressedAt = System.nanoTime();
         IpodSfx.play(IpodSfx.Sfx.BUTTON);
         this.openForAdding();
         return true;
      }

      if (this.photo != null) {
         if (this.direct) {
            this.step(var1 >= (this.px0 + this.px1) / 2.0 ? 1 : -1);
            if (this.viewIndex != this.photoIndex) {
               this.photoIndex = this.viewIndex;
            }

            return true;
         } else {
            IpodSfx.play(IpodSfx.Sfx.BUTTON);
            this.closePhoto();
            return true;
         }
      } else {
         if (var5 != 0) {
            return super.m_6375_(var1, var3, var5);
         }

         for (IpodScreen.Control var9 : this.controls) {
            boolean var10 = this.video != null || this.podcast != null;
            boolean var11 = var9 == this.folder && this.addW > 0.0F;
            if (!var11 && var9.contains(var1, var3) && (!var10 || var9 != this.folder && var9 != this.refresh)) {
               var9.pressedAt = System.nanoTime();
               if (var10 && this.direct && (var9 == this.prev || var9 == this.next)) {
                  this.step(var9 == this.next ? 1 : -1);
                  return true;
               } else {
                  IpodSfx.play(IpodSfx.Sfx.BUTTON);
                  var9.action.run();
                  return true;
               }
            }
         }

         if (this.video == null && this.podcast == null) {
            int var12 = this.rowAt(var1, var3);
            if (var12 < 0) {
               return super.m_6375_(var1, var3, var5);
            }

            this.pressedRow = var12;
            this.pressedRowAt = System.nanoTime();
            IpodSfx.play(IpodSfx.Sfx.BUTTON);
            MusicLibrary.Track var13 = this.items().get(var12);
            if (this.media.playable()) {
               if (!this.live()) {
                  IpodPlayer.useSource(this.media);
               }

               IpodControls.wakeUp();
               IpodUi.playOrGoOn(var12);
            } else if (this.media == Media.PHOTOS && !PhotoView.broken(var13.audio())) {
               PhotoView.SCREEN.load(var13.audio());
               this.photo = var13;
               this.photoIndex = var12;
               this.photoAt = System.nanoTime();
            } else if (this.media == Media.VIDEOS) {
               this.video = var13;
               this.videoJob = VideoCache.request(var13.audio());
               this.videoStarted = false;
               this.photoAt = System.nanoTime();
            }

            return true;
         } else {
            IpodSfx.play(IpodSfx.Sfx.BUTTON);
            if (this.direct) {
               this.playPause();
            } else {
               this.video = null;
               this.podcast = null;
            }

            return true;
         }
      }
   }

   private int rowAt(double var1, double var3) {
      if (!(var1 < this.lx0) && !(var1 >= this.lx1) && !(var3 < this.ly0) && !(var3 >= this.ly1)) {
         int var5 = (int)Math.floor((var3 - this.ly0 + this.scroll.value()) / 24.0);
         return var5 >= 0 && var5 < this.items().size() ? var5 : -1;
      } else {
         return -1;
      }
   }

   @Override
   public boolean m_6050_(double var1, double var3, double var5) {
      if (this.closingAt != 0L) {
         return true;
      }

      if (this.photo != null) {
         int var7 = Mth.m_14045_(this.photoIndex + (var5 < 0.0 ? 1 : -1), 0, this.files.size() - 1);
         if (var7 != this.photoIndex) {
            PhotoView.SCREEN.load(this.files.get(var7).audio());
            IpodSfx.play(IpodSfx.Sfx.TICK);
            this.photoIndex = var7;
            this.viewIndex = var7;
            this.photo = this.files.get(var7);
         }

         return true;
      } else if (this.direct && (this.video != null || this.podcast != null)) {
         this.step(var5 < 0.0 ? 1 : -1);
         return true;
      } else {
         this.scroll.set(this.clampScroll(this.scroll.target() - (float)var5 * 24.0F * 1.5F), 28.0F);
         this.scrolledAt = System.nanoTime();
         return true;
      }
   }

   @Override
   public void m_7379_() {
      if (this.direct) {
         if (this.closingAt == 0L) {
            this.closingAt = System.nanoTime();
         }
      } else if (this.photo != null) {
         this.closePhoto();
      } else if (this.video != null || this.podcast != null) {
         this.video = null;
         this.podcast = null;
      } else if (this.closingAt == 0L) {
         this.closingAt = System.nanoTime();
      }
   }

   @Override
   public void m_7861_() {
      this.letGo(false);
      this.closePhoto();
      super.m_7861_();
   }

   @Override
   public void m_86600_() {
      super.m_86600_();
      if (this.known != null) {
         this.watchFolder();
      }

      if (this.video != null && !this.videoStarted && this.videoJob != null && this.videoJob.state == VideoCache.State.READY) {
         this.videoStarted = true;
         IpodControls.wakeUp();
         IpodUi.playVideo(this.video.audio());
         this.prefetch();
      }

      if (this.switchAt != 0L && System.nanoTime() >= this.switchAt) {
         this.startView();
      }

      if (this.direct && this.switchAt == 0L && (this.video != null && this.videoStarted || this.podcast != null)) {
         int var1 = IpodUi.playingIndex(this.media, this.files);
         if (var1 >= 0 && var1 != this.viewIndex) {
            this.viewIndex = var1;
            if (this.video != null) {
               this.video = this.files.get(var1);
               this.videoJob = VideoCache.request(this.video.audio());
            } else {
               this.podcast = this.files.get(var1);
            }
         }
      }

      if (this.holdDir != 0 && ++this.holdTicks >= HOLD_TICKS && this.canWind()) {
         IpodPlayer.beginScrub(this.holdDir);
      }

      if (this.closingAt != 0L && System.nanoTime() - this.closingAt >= 140000000L && this.f_96541_ != null) {
         this.f_96541_.m_91152_(null);
      }
   }

   @Override
   public boolean m_7043_() {
      return false;
   }

   @Override
   public void m_280273_(GuiGraphics var1) {
   }

   @Override
   public void m_88315_(GuiGraphics var1, int var2, int var3, float var4) {
      long var5 = System.nanoTime();
      this.dt = this.lastFrame == 0L ? 0.0F : Math.min(0.1F, (float)(var5 - this.lastFrame) / 1.0E9F);
      this.lastFrame = var5;
      CoverArt.beginFrame();
      this.placeAdd();
      float var7 = Motion.decelerate(Motion.progress(this.openedAt, 220000000L));
      float var8 = Motion.decelerate(Motion.progress(this.openedAt, 180000000L));
      float var9 = this.closingAt == 0L ? 0.0F : Motion.accelerate(Motion.progress(this.closingAt, 140000000L));
      float var10 = var7 * (1.0F - var9);
      float var11 = var8 * (1.0F - var9);
      GuiBlur.draw(var1, this.f_96543_, this.f_96544_, var11);
      boolean var12 = GuiBlur.available();
      GuiGlass.rect(
         var1,
         0.0F,
         0.0F,
         this.f_96543_,
         this.f_96544_,
         0.0F,
         Motion.fade(var12 ? 436207616 : Integer.MIN_VALUE, var11),
         Motion.fade(var12 ? 1291845632 : -1509949440, var11)
      );
      if (!(var10 <= 0.003F)) {
         boolean var13 = this.closingAt == 0L && var7 > 0.6F;
         float var14 = 1.0F - (float)Math.exp(-this.dt / 0.025F);

         for (IpodScreen.Control var18 : this.controls) {
            var18.hover = var18.hover + ((var13 && var18.contains(var2, var3) ? 1.0F : 0.0F) - var18.hover) * var14;
         }

         PoseStack var20 = var1.m_280168_();
         var20.m_85836_();
         float var21 = Mth.m_14179_(var7, 0.95F, 1.0F) - 0.02F * var9;
         float var22 = 10.0F * (1.0F - var7) + 8.0F * var9;
         float var23 = (this.px0 + this.px1) / 2.0F;
         float var19 = (this.py0 + this.py1) / 2.0F;
         var20.m_252880_(var23, var19 + var22, 0.0F);
         var20.m_85841_(var21, var21, 1.0F);
         var20.m_252880_(-var23, -var19, 0.0F);
         this.sheet(var1, var10);
         float behind = var10 * (1.0F - this.covered());
         if (behind > 0.003F) {
            this.header(var1, behind);
            this.list(var1, behind, var13 ? this.rowAt(var2, var3) : -1, var21, var22, var23, var19, var14);
         }

         if (this.video != null) {
            this.videoView(var1, var10);
         }

         if (this.podcast != null) {
            this.podcastView(var1, var10);
         }

         float bar = this.photo != null ? behind : var10;
         if (bar > 0.003F) {
            this.bottomBar(var1, bar);
         }

         if (this.photo != null) {
            this.photoView(var1, var10);
         }

         this.noticeView(var1, var10);
         this.windView(var1, var10);
         var20.m_85849_();
      }
   }

   private void sheet(GuiGraphics var1, float var2) {
      GuiGlass.shadow(var1, this.px0, this.py0 + 1, this.px1, this.py1 + 1, 14.0F, 20.0F, Motion.fade(1073741824, var2));
      GuiGlass.rect(var1, this.px0, this.py0, this.px1, this.py1, 14.0F, Motion.fade(-1641140685, var2), Motion.fade(-1340203486, var2));
      GuiGlass.stroke(var1, this.px0, this.py0, this.px1, this.py1, 14.0F, Motion.fade(1308622847, var2), Motion.fade(352321535, var2));
      GuiGlass.hairline(var1, this.px0 + 12, this.px1 - 12, this.py0 + 44, Motion.fade(536870911, var2));
      GuiGlass.hairline(var1, this.px0 + 12, this.px1 - 12, this.fy0, Motion.fade(536870911, var2));
   }

   private void header(GuiGraphics var1, float var2) {
      int var3 = this.px0 + 12 + 2;
      float var4 = (this.addW > 0.0F ? this.add.left() : this.folder.left()) - 8.0F - var3;
      this.text(var1, this.fit(this.f_96539_.getString(), var4, 12.0F, true), var3, this.py0 + 21, 12.0F, true, -657929, var2);
      int var5 = this.items().size();
      MutableComponent var6 = Component.m_237110_(this.media.countKey(var5), var5);
      this.text(var1, this.fit(var6.getString(), var4, 7.5F, false), var3, this.py0 + 32, 7.5F, false, -6645087, var2);
      if (this.addW > 0.0F) {
         this.chip(var1, this.add, this.addLabel, var2);
      } else {
         this.chip(var1, this.folder, this.folderLabel, var2);
      }

      this.chip(var1, this.refresh, this.refreshLabel, var2);
   }

   private void chip(GuiGraphics var1, IpodScreen.Control var2, String var3, float var4) {
      float var5 = 1.0F - 0.06F * Motion.press(var2.pressedAt);
      float var6 = var2.w * var5;
      float var7 = var2.h * var5;
      float var8 = var2.cx - var6 / 2.0F;
      float var9 = var2.cy - var7 / 2.0F;
      float var10 = var2.cx + var6 / 2.0F;
      float var11 = var2.cy + var7 / 2.0F;
      GuiGlass.rect(var1, var8, var9, var10, var11, var7 / 2.0F, Motion.fade(GuiGlass.mix(452984831, 872415231, var2.hover), var4));
      GuiGlass.stroke(var1, var8, var9, var10, var11, var7 / 2.0F, Motion.fade(536870911, var4), Motion.fade(16777215, var4));
      PoseStack var12 = var1.m_280168_();
      var12.m_85836_();
      var12.m_252880_(var2.cx, var2.cy, 0.0F);
      var12.m_85841_(var5, var5, 1.0F);
      this.text(var1, var3, -this.textWidth(var3, 7.5F, false) / 2.0F, 2.6850002F, 7.5F, false, -657929, var4);
      var12.m_85849_();
   }

   private void list(GuiGraphics var1, float var2, int var3, float var4, float var5, float var6, float var7, float var8) {
      List var9 = this.items();
      if (this.hover.length != var9.size()) {
         this.hover = Arrays.copyOf(this.hover, var9.size());
      }

      if (var9.isEmpty()) {
         this.empty(var1, var2);
      } else {
         float var10 = this.ly1 - this.ly0;
         float var11 = this.scroll.value();
         int var12 = (int)Math.floor(var6 + (this.lx0 - var6) * var4);
         int var13 = (int)Math.ceil(var6 + (this.lx1 - var6) * var4);
         int var14 = (int)Math.floor(var7 + var5 + (this.ly0 - var7) * var4);
         int var15 = (int)Math.ceil(var7 + var5 + (this.ly1 - var7) * var4);
         var1.m_280588_(var12, var14, var13, var15);
         int var16 = Math.max(0, (int)(var11 / 24.0F));
         int var17 = Math.min(var9.size() - 1, (int)((var11 + var10) / 24.0F));
         int var18 = this.nowIndex();
         if (var18 != this.highlightIndex) {
            if (this.highlightIndex >= 0 && var18 >= 0 && !(this.highlightShown < 0.05F)) {
               this.highlight.set(var18 * 24, Motion.rowOmega(var18 - this.highlightIndex));
            } else {
               this.highlight.snap(Math.max(var18, 0) * 24);
            }

            this.highlightIndex = var18;
         }

         this.highlightShown = this.highlightShown + ((var18 >= 0 ? 1.0F : 0.0F) - this.highlightShown) * (1.0F - (float)Math.exp(-this.dt / 0.08F));
         if (this.highlightShown > 0.01F) {
            float var19 = this.ly0 + this.highlight.value() - var11;
            float var20 = var2 * this.rowIn(var18 < 0 ? var16 : var18, var16);
            GuiGlass.rect(var1, this.lx0, var19 + 1.0F, this.lx1, var19 + 24.0F - 1.0F, 8.0F, Motion.fade(536870911, var20 * this.highlightShown));
         }

         boolean var26 = IpodPlayer.isPlaying();
         this.eqLevel = this.eqLevel + ((var26 ? 1.0F : 0.0F) - this.eqLevel) * (1.0F - (float)Math.exp(-this.dt / 0.12F));

         for (int var27 = 0; var27 < var9.size(); var27++) {
            if (var27 >= var16 && var27 <= var17) {
               this.hover[var27] = this.hover[var27] + ((var27 == var3 ? 1.0F : 0.0F) - this.hover[var27]) * var8;
               float var21 = this.rowIn(var27, var16);
               float var22 = var2 * var21;
               if (!(var22 <= 0.003F)) {
                  float var23 = this.ly0 + var27 * 24 - var11 + 6.0F * (1.0F - var21);
                  float var24 = var27 == this.pressedRow ? Motion.press(this.pressedRowAt) : 0.0F;
                  int var25 = GuiGlass.mix(16777215, 318767103, this.hover[var27]);
                  if (var24 > 0.0F) {
                     var25 = GuiGlass.mix(var25, 452984831, var24);
                  }

                  GuiGlass.rect(var1, this.lx0, var23 + 1.0F, this.lx1, var23 + 24.0F - 1.0F, 8.0F, Motion.fade(var25, var22));
                  this.row(var1, (MusicLibrary.Track)var9.get(var27), var27 == var18, var23, var22);
               }
            } else {
               this.hover[var27] = 0.0F;
            }
         }

         float var28 = this.maxScroll();
         if (var28 > 0.0F && this.scrolledAt != 0L) {
            float var29 = 1.0F - Motion.accelerate(Motion.progress(this.scrolledAt + 700000000L, 300000000L));
            if (this.scroll.moving()) {
               var29 = 1.0F;
            }

            float var30 = var9.size() * 24;
            float var31 = Math.max(16.0F, var10 * var10 / var30);
            float var32 = this.ly0 + (var10 - var31) * Mth.m_14036_(var11 / var28, 0.0F, 1.0F);
            GuiGlass.rect(var1, this.lx1 - 3.5F, var32 + 2.0F, this.lx1 - 1.5F, var32 + var31 - 2.0F, 1.0F, Motion.fade(1728053247, var2 * var29));
         }

         var1.m_280618_();
      }
   }

   private float rowIn(int var1, int var2) {
      int var3 = Mth.m_14045_(var1 - var2, 0, 7);
      return Motion.decelerate(Motion.progress(this.rowsAt + 40000000L + 20000000L * var3, 180000000L));
   }

   private void row(GuiGraphics var1, MusicLibrary.Track var2, boolean var3, float var4, float var5) {
      float var6 = this.lx0 + 5;
      float var7 = var4 + 12.0F;
      boolean var8 = this.media != Media.PODCASTS;
      if (var8) {
         this.cover(var1, var2, var6, var7 - 9.0F, 18.0F, 4.0F, var5);
      }

      float var9 = var8 ? var6 + 25.0F : var6 + 2.0F;
      float var10 = this.lx1 - (var3 ? 20 : 16);
      boolean var11 = !var2.artist().isEmpty();
      int var12 = var3 ? GuiGlass.mix(-657929, -51361, this.highlightShown) : -657929;
      float var13 = var11 ? var4 + 10.5F : var7 + 3.043F;
      this.text(var1, this.fit(var2.title(), var10 - var9, 8.5F, false), var9, var13, 8.5F, false, var12, var5);
      if (var11) {
         this.text(var1, this.fit(var2.artist(), var10 - var9, 7.5F, false), var9, var4 + 19.5F, 7.5F, false, -6645087, var5);
      }

      if (var3) {
         this.equalizer(var1, this.lx1 - 15, var7 + 4.5F, var5);
      } else if (var2.lrc() != null) {
         note(var1, this.lx1 - 10, var7, 0.55F, Motion.fade(-9539979, var5));
      }
   }

   private void equalizer(GuiGraphics var1, float var2, float var3, float var4) {
      double var5 = System.nanoTime() % 1000000000000L / 1.0E9;

      for (int var7 = 0; var7 < 3; var7++) {
         float var8 = (float)(0.55 + 0.3 * Math.sin(var5 * (6.3 + 2.1 * var7) + 1.7 * var7) + 0.15 * Math.sin(var5 * (13.1 - 1.9 * var7) + 0.6 * var7));
         float var9 = Mth.m_14179_(this.eqLevel, 2.0F, 2.0F + 7.0F * Mth.m_14036_(var8, 0.0F, 1.0F));
         float var10 = var2 + var7 * 3.5F;
         GuiGlass.rect(var1, var10, var3 - var9, var10 + 2.0F, var3, 1.0F, Motion.fade(-51361, var4));
      }
   }

   private void cover(GuiGraphics var1, @Nullable MusicLibrary.Track var2, float var3, float var4, float var5, float var6, float var7) {
      boolean var8 = var2 != null && (var2.cover() != null || this.media.playable() || var2.equals(IpodPlayer.current()));
      CoverArt.Art var9 = var8 ? CoverArt.get(var2) : null;
      float var10 = 0.0F;
      if (var9 != null) {
         long var11 = this.coverSeen.computeIfAbsent(var2, var0 -> System.nanoTime());
         var10 = Motion.decelerate(Motion.progress(var11, 160000000L));
      }

      if (var10 < 1.0F) {
         GuiGlass.rect(var1, var3, var4, var3 + var5, var4 + var5, var6, Motion.fade(536870911, var7 * (1.0F - var10)));
         int var13 = Motion.fade(-1711276033, var7 * (1.0F - var10));
         boolean var12 = var2 == null || !var2.equals(IpodPlayer.current());
         if (var12 && this.media == Media.VIDEOS) {
            playIcon(var1, var3 + var5 / 2.0F + var5 * 0.04F, var4 + var5 / 2.0F, var5 / 18.0F, var13);
         } else if (var12 && this.media == Media.PHOTOS) {
            photoIcon(var1, var3 + var5 / 2.0F, var4 + var5 / 2.0F, var5 / 18.0F, var13);
         } else {
            note(var1, var3 + var5 / 2.0F, var4 + var5 / 2.0F, var5 / 18.0F, var13);
         }
      }

      if (var9 != null) {
         GuiGlass.image(var1, CoverArt.ATLAS, var3, var4, var3 + var5, var4 + var5, var6, var9.u0(), var9.v0(), var9.u1(), var9.v1(), var7 * var10);
      }

      GuiGlass.stroke(var1, var3, var4, var3 + var5, var4 + var5, var6, Motion.fade(452984831, var7), Motion.fade(452984831, var7));
   }

   private static void note(GuiGraphics var0, float var1, float var2, float var3, int var4) {
      GuiGlass.circle(var0, var1 - 1.8F * var3, var2 + 3.2F * var3, 2.4F * var3, var4);
      GuiGlass.rect(var0, var1 - 0.1F * var3, var2 - 5.0F * var3, var1 + 1.1F * var3, var2 + 3.2F * var3, 0.3F * var3, var4);
      GuiGlass.poly(
         var0,
         var4,
         var1 + 0.5F * var3,
         var2 - 5.0F * var3,
         var1 + 4.6F * var3,
         var2 - 3.4F * var3,
         var1 + 4.6F * var3,
         var2 - 1.4F * var3,
         var1 + 0.5F * var3,
         var2 - 3.0F * var3
      );
   }

   private static void photoIcon(GuiGraphics var0, float var1, float var2, float var3, int var4) {
      GuiGlass.circle(var0, var1 + 2.6F * var3, var2 - 2.4F * var3, 1.4F * var3, var4);
      GuiGlass.poly(var0, var4, var1 - 5.0F * var3, var2 + 3.6F * var3, var1 - 1.2F * var3, var2 - 1.6F * var3, var1 + 2.2F * var3, var2 + 3.6F * var3);
      GuiGlass.poly(var0, var4, var1 + 0.4F * var3, var2 + 3.6F * var3, var1 + 2.8F * var3, var2 + 0.6F * var3, var1 + 5.0F * var3, var2 + 3.6F * var3);
   }

   private void backdrop(GuiGraphics var1, ResourceLocation var2, int var3, int var4, float var5) {
      float var6 = this.px0;
      float var7 = this.py0;
      float var8 = this.px1;
      float var9 = this.py1;
      float var10 = (var8 - var6) / (var9 - var7);
      float var11 = (float)var3 / Math.max(1, var4);
      float var12 = 0.0F;
      float var13 = 0.0F;
      float var14 = 1.0F;
      float var15 = 1.0F;
      if (var11 > var10) {
         float var16 = var10 / var11;
         var12 = 0.5F - var16 / 2.0F;
         var14 = 0.5F + var16 / 2.0F;
      } else {
         float var17 = var11 / var10;
         var13 = 0.5F - var17 / 2.0F;
         var15 = 0.5F + var17 / 2.0F;
      }

      GuiGlass.rect(var1, var6, var7, var8, var9, 14.0F, Motion.fade(-15592942, var5));
      GuiGlass.image(var1, var2, var6, var7, var8, var9, 14.0F, var12, var13, var14, var15, var5);
      GuiGlass.rect(var1, var6, var7, var8, var9, 14.0F, Motion.fade(1275068416, var5), Motion.fade(1711276032, var5));
   }

   @Override
   public boolean m_7933_(int var1, int var2, int var3) {
      boolean first = this.keysDown.add(var1); // (a key that is held down is reported over and over)
      if (this.closingAt == 0L) {
         if (IpodControls.MUTE.m_90832_(var1, var2)) {
            if (first) {
               IpodVolume.toggleMute();
               IpodSfx.play(IpodSfx.Sfx.BUTTON);
            }

            return true;
         }

         if (IpodControls.PLAY_PAUSE.m_90832_(var1, var2)) {
            if (first) {
               IpodSfx.play(IpodSfx.Sfx.BUTTON);
               if (IpodPlayer.current() != null) {
                  this.playPause();
               }
            }

            return true;
         }

         if (IpodControls.MENU.m_90832_(var1, var2)) {
            IpodSfx.play(IpodSfx.Sfx.BUTTON);
            this.m_7379_();
            return true;
         }

         boolean var4 = IpodControls.PREVIOUS.m_90832_(var1, var2) || IpodControls.NEXT.m_90832_(var1, var2);
         if (var4 && this.photo != null) {
            this.m_6050_(0.0, 0.0, IpodControls.NEXT.m_90832_(var1, var2) ? -1.0 : 1.0);
            return true;
         }

         if (var4) {
            if (first) {
               this.letGo(true);
               this.holdDir = IpodControls.NEXT.m_90832_(var1, var2) ? 1 : -1;
            }

            return true;
         }
      }

      return super.m_7933_(var1, var2, var3);
   }

   private void videoView(GuiGraphics var1, float var2) {
      MusicLibrary.Track var3 = this.video;
      if (var3 != null) {
         float var4 = Motion.decelerate(Motion.progress(this.photoAt, 180000000L));
         float var5 = var2 * var4;
         float var6 = this.py0;
         float var7 = this.fy0;
         boolean var8 = this.videoStarted && VideoFrames.showCurrent();
         if (var8) {
            this.backdrop(var1, VideoFrames.BLUR, VideoFrames.width, VideoFrames.height, var5);
         } else {
            GuiGlass.rect(var1, this.px0, this.py0, this.px1, this.py1, 14.0F, Motion.fade(-1641140685, var5), Motion.fade(-1340203486, var5));
         }

         float var9 = (this.px0 + this.px1) / 2.0F;
         this.viewTitle(var1, var3, var6, var5);
         VideoCache.Job var10 = this.videoJob;
         if (var10 == null && this.switchAt != 0L) {
            this.counter(var1, (var6 + var7) / 2.0F, var5);
         } else if (var10 != null && var10.state == VideoCache.State.FAILED) {
            String var20 = this.fit(
               Component.m_237110_("ipodmod.ui.video_failed", var10.error == null ? "?" : var10.error).getString(), this.px1 - this.px0 - 24, 8.5F, false
            );
            this.text(var1, var20, var9 - this.textWidth(var20, 8.5F, false) / 2.0F, (var6 + var7) / 2.0F, 8.5F, false, -6645087, var5);
         } else if (this.videoStarted && VideoFrames.showCurrent()) {
            float var19 = this.px0 + 12;
            float var21 = var6 + 26.0F;
            float var22 = this.px1 - 12;
            float var14 = var7 - 8.0F;
            float var15 = Math.min((var22 - var19) / VideoFrames.width, (var14 - var21) / VideoFrames.height);
            float var16 = VideoFrames.width * var15;
            float var17 = VideoFrames.height * var15;
            float var18 = (var21 + var14) / 2.0F;
            GuiGlass.image(
               var1,
               VideoFrames.TEXTURE,
               var9 - var16 / 2.0F,
               var18 - var17 / 2.0F,
               var9 + var16 / 2.0F,
               var18 + var17 / 2.0F,
               6.0F,
               0.0F,
               0.0F,
               1.0F,
               1.0F,
               var5
            );
         } else {
            float var11 = var10 == null ? 0.0F : Mth.m_14036_(var10.progress, 0.0F, 1.0F);
            String var12 = Component.m_237110_("ipodmod.ui.video_preparing", Math.round(var11 * 100.0F)).getString();
            float var13 = (var6 + var7) / 2.0F;
            this.text(var1, var12, var9 - this.textWidth(var12, 8.5F, false) / 2.0F, var13 - 4.0F, 8.5F, false, -6645087, var5);
            GuiGlass.rect(var1, this.px0 + 40, var13 + 4.0F, this.px1 - 40, var13 + 7.0F, 1.5F, Motion.fade(788529151, var5));
            if (var11 > 0.0F) {
               GuiGlass.rect(
                  var1,
                  this.px0 + 40,
                  var13 + 4.0F,
                  this.px0 + 40 + Math.max(3.0F, (this.px1 - this.px0 - 80) * var11),
                  var13 + 7.0F,
                  1.5F,
                  Motion.fade(-419430401, var5)
               );
            }
         }
      }
   }

   private void viewTitle(GuiGraphics var1, MusicLibrary.Track var2, float var3, float var4) {
      float var5 = (this.px0 + this.px1) / 2.0F;
      float var6 = 0.0F;
      if (this.direct && this.files.size() > 1) {
         String var7 = this.viewIndex + 1 + " / " + this.files.size();
         float var8 = this.textWidth(var7, 7.5F, false);
         this.text(var1, var7, this.px0 + 12, var3 + 18.0F, 7.5F, false, -6645087, var4);
         var6 = var8 + 8.0F;
      }

      if (this.addW > 0.0F) {
         this.chip(var1, this.add, this.addLabel, var4);
         var6 = Math.max(var6, this.addW + 8.0F);
      }

      float var9 = this.px1 - this.px0 - 24 - 2.0F * var6;
      String var10 = this.fit(var2.artist().isEmpty() ? var2.title() : var2.artist() + " - " + var2.title(), var9, 8.5F, true);
      this.text(var1, var10, var5 - this.textWidth(var10, 8.5F, true) / 2.0F, var3 + 18.0F, 8.5F, true, -657929, var4);
   }

   private void counter(GuiGraphics var1, float var2, float var3) {
      String var4 = this.viewIndex + 1 + " / " + this.files.size();
      float var5 = (this.px0 + this.px1) / 2.0F;
      this.text(var1, var4, var5 - this.textWidth(var4, 12.0F, true) / 2.0F, var2 + 4.0F, 12.0F, true, -657929, var3);
   }

   private void podcastView(GuiGraphics var1, float var2) {
      MusicLibrary.Track var3 = this.podcast;
      if (var3 != null) {
         float var4 = Motion.decelerate(Motion.progress(this.photoAt, 180000000L));
         float var5 = var2 * var4;
         float var6 = this.py0;
         float var7 = this.fy0;
         GuiGlass.rect(var1, this.px0, this.py0, this.px1, this.py1, 14.0F, Motion.fade(-1641140685, var5), Motion.fade(-1340203486, var5));
         this.viewTitle(var1, var3, var6, var5);
         if (this.switchAt != 0L) {
            this.counter(var1, (var6 + var7) / 2.0F, var5);
            return;
         }

         float var8 = (this.px0 + this.px1) / 2.0F;
         float var9 = this.px1 - this.px0 - 48;
         List<String> var10 = this.wrap(var3.title(), var9, 12.0F, true, 3);
         boolean var11 = !var3.artist().isEmpty();
         boolean var12 = IpodUi.isPlayingFile(Media.PODCASTS, var3.audio());
         float var13 = var10.size() * 15.0F + (var11 ? 14.0F : 0.0F) + (var12 ? 16.0F : 0.0F);
         float var14 = (var6 + 28.0F + var7) / 2.0F - var13 / 2.0F + 10.0F;

         for (String var16 : var10) {
            this.text(var1, var16, var8 - this.textWidth(var16, 12.0F, true) / 2.0F, var14, 12.0F, true, -657929, var5);
            var14 += 15.0F;
         }

         if (var11) {
            String var17 = this.fit(var3.artist(), var9, 8.5F, false);
            this.text(var1, var17, var8 - this.textWidth(var17, 8.5F, false) / 2.0F, var14, 8.5F, false, -6645087, var5);
            var14 += 14.0F;
         }

         if (var12) {
            String wait = IpodPlayer.notReady();
            String var18 = wait != null ? this.fit(wait, var9, 7.5F, false) : clock(IpodPlayer.positionMs()) + " / " + clock(IpodPlayer.durationMs());
            this.text(var1, var18, var8 - this.textWidth(var18, 7.5F, false) / 2.0F, var14 + 4.0F, 7.5F, false, -9539979, var5);
         }
      }
   }

   private static String clock(long var0) {
      long var2 = Math.max(0L, var0) / 1000L;
      return var2 >= 3600L
         ? String.format(Locale.ROOT, "%d:%02d:%02d", var2 / 3600L, var2 / 60L % 60L, var2 % 60L)
         : String.format(Locale.ROOT, "%d:%02d", var2 / 60L, var2 % 60L);
   }

   private List<String> wrap(String var1, float var2, float var3, boolean var4, int var5) {
      ArrayList<String> var6 = new ArrayList<>();
      String var7 = "";

      for (String var11 : var1.split(" ")) {
         String var12 = var7.isEmpty() ? var11 : var7 + " " + var11;
         if (!var7.isEmpty() && !(this.textWidth(var12, var3, var4) <= var2)) {
            var6.add(var7);
            var7 = var11;
         } else {
            var7 = var12;
         }
      }

      if (!var7.isEmpty()) {
         var6.add(var7);
      }

      if (var6.size() > var5) {
         String var13 = String.join(" ", var6.subList(var5 - 1, var6.size()));
         var6 = new ArrayList(var6.subList(0, var5 - 1));
         var6.add(var13);
      }

      var6.replaceAll(var4x -> this.fit(var4x, var2, var3, var4));
      return var6;
   }

   private void photoView(GuiGraphics var1, float var2) {
      MusicLibrary.Track var3 = this.photo;
      if (var3 != null) {
         PhotoView.SCREEN.load(var3.audio());
         float var4 = Motion.decelerate(Motion.progress(this.photoAt, 180000000L));
         float var5 = var2 * var4;
         boolean unreadable = PhotoView.broken(var3.audio());
         if (unreadable || !PhotoView.SCREEN.ready()) {
            if (this.direct || unreadable) {
               GuiGlass.rect(var1, this.px0, this.py0, this.px1, this.py1, 14.0F, Motion.fade(-1641140685, var2), Motion.fade(-1340203486, var2));
               if (unreadable) {
                  List<String> broken = this.wrap(PhotoView.brokenText(var3.audio()), this.px1 - this.px0 - 24, 8.5F, false, 4);
                  float y = (this.py0 + this.py1) / 2.0F - (broken.size() - 1) * 6.0F;

                  for (String line : broken) {
                     this.text(var1, line, (this.px0 + this.px1) / 2.0F - this.textWidth(line, 8.5F, false) / 2.0F, y, 8.5F, false, -6645087, var2);
                     y += 12.0F;
                  }

                  this.photoCaption(var1, var3, var2);
               }
            }

            return;
         }

         this.backdrop(var1, PhotoView.SCREEN.blur, PhotoView.SCREEN.width, PhotoView.SCREEN.height, var5);
         float var6 = this.px0 + 12;
         float var7 = this.py0 + 12;
         float var8 = this.px1 - 12;
         float var9 = this.py1 - 30;
         float var10 = Math.min((var8 - var6) / PhotoView.SCREEN.width, (var9 - var7) / PhotoView.SCREEN.height);
         float var11 = PhotoView.SCREEN.width * var10 * Mth.m_14179_(var4, 0.96F, 1.0F);
         float var12 = PhotoView.SCREEN.height * var10 * Mth.m_14179_(var4, 0.96F, 1.0F);
         float var13 = (var6 + var8) / 2.0F;
         float var14 = (var7 + var9) / 2.0F;
         GuiGlass.image(
            var1,
            PhotoView.SCREEN.texture,
            var13 - var11 / 2.0F,
            var14 - var12 / 2.0F,
            var13 + var11 / 2.0F,
            var14 + var12 / 2.0F,
            8.0F,
            0.0F,
            0.0F,
            1.0F,
            1.0F,
            var5
         );
         this.photoCaption(var1, var3, var5);
      }
   }

   private void photoCaption(GuiGraphics var1, MusicLibrary.Track var2, float var3) {
      String name = var2.artist().isEmpty() ? var2.title() : var2.artist() + " - " + var2.title();
      String caption = this.direct && this.files.size() > 1
         ? this.photoIndex + 1 + " / " + this.files.size() + "   " + this.fit(name, this.px1 - this.px0 - 70, 8.5F, false)
         : this.fit(name, this.px1 - this.px0 - 24, 8.5F, false);
      this.text(var1, caption, (this.px0 + this.px1) / 2.0F - this.textWidth(caption, 8.5F, false) / 2.0F, this.py1 - 13, 8.5F, false, -657929, var3);
      if (this.addW > 0.0F) {
         this.chip(var1, this.add, this.addLabel, var3);
      }
   }

   private void empty(GuiGraphics var1, float var2) {
      float var3 = (this.lx0 + this.lx1) / 2.0F;
      float var4 = (this.ly0 + this.ly1) / 2.0F - 10.0F;
      float var5 = this.rowIn(0, 0);
      float var6 = var2 * var5;
      float var7 = 6.0F * (1.0F - var5);
      GuiGlass.circle(var1, var3, var4 + var7, 18.0F, Motion.fade(536870911, var6));
      note(var1, var3, var4 + var7, 1.4F, Motion.fade(-855638017, var6));
      MutableComponent var8 = Component.m_237115_(this.media.emptyKey);
      String var9 = this.fit(var8.getString(), this.lx1 - this.lx0 - 16, 8.5F, false);
      this.text(var1, var9, var3 - this.textWidth(var9, 8.5F, false) / 2.0F, var4 + var7 + 32.0F, 8.5F, false, -6645087, var6);
   }

   private void bottomBar(GuiGraphics var1, float var2) {
      MusicLibrary.Track var3 = IpodPlayer.current();
      float var4 = this.px0 + 12;
      float var5 = this.fy0 + 9;
      boolean var6 = var3 == null || IpodPlayer.source() != Media.PODCASTS;
      if (var6) {
         this.cover(var1, var3, var4, var5, 32.0F, 6.0F, var2);
      }

      float var7 = var6 ? var4 + 40.0F : var4;
      float var8 = this.prev.left() - 10.0F - var7;
      if (var3 != null) {
         this.text(var1, this.fit(var3.title(), var8, 8.5F, true), var7, this.fy0 + 18, 8.5F, true, -657929, var2);
         String wait = IpodPlayer.notReady();
         if (wait != null || !var3.artist().isEmpty()) {
            this.text(var1, this.fit(wait != null ? wait : var3.artist(), var8, 7.5F, false), var7, this.fy0 + 28.5F, 7.5F, false, -6645087, var2);
         }

         long var9 = IpodPlayer.durationMs();
         float var11 = wait != null ? Math.max(0.0F, IpodPlayer.preparing()) : var9 > 0L ? Mth.m_14036_((float)IpodPlayer.positionMs() / (float)var9, 0.0F, 1.0F) : 0.0F;
         float var12 = this.fy0 + 35.0F;
         GuiGlass.rect(var1, var7, var12, var7 + var8, var12 + 2.5F, 1.25F, Motion.fade(788529151, var2));
         if (var11 > 0.0F) {
            GuiGlass.rect(var1, var7, var12, var7 + Math.max(2.5F, var8 * var11), var12 + 2.5F, 1.25F, Motion.fade(-419430401, var2));
         }
      } else {
         String var13 = Component.m_237115_("ipodmod.gui.nothing").getString();
         this.text(var1, this.fit(var13, var8, 8.5F, false), var7, this.fy0 + 28, 8.5F, false, -6645087, var2);
      }

      boolean var14 = IpodPlayer.isPlaying();
      if (var14 != this.wasPlaying) {
         this.wasPlaying = var14;
         this.playChangedAt = System.nanoTime();
      }

      this.roundButton(var1, this.prev, var2, false);
      this.skipIcon(var1, this.prev, -1, var2);
      this.roundButton(var1, this.play, var2, true);
      float var10 = Motion.decelerate(Motion.progress(this.playChangedAt, 140000000L));
      float var15 = 1.0F - 0.08F * Motion.press(this.play.pressedAt);
      playIcon(
         var1,
         this.play.cx,
         this.play.cy,
         var15 * (var14 ? 1.0F - 0.4F * var10 : 0.6F + 0.4F * var10),
         Motion.fade(-14935010, var2 * (var14 ? 1.0F - var10 : var10))
      );
      pauseIcon(
         var1,
         this.play.cx,
         this.play.cy,
         var15 * (var14 ? 0.6F + 0.4F * var10 : 1.0F - 0.4F * var10),
         Motion.fade(-14935010, var2 * (var14 ? var10 : 1.0F - var10))
      );
      this.roundButton(var1, this.next, var2, false);
      this.skipIcon(var1, this.next, 1, var2);
   }

   private void roundButton(GuiGraphics var1, IpodScreen.Control var2, float var3, boolean var4) {
      float var5 = Motion.press(var2.pressedAt);
      float var6 = var2.w / 2.0F * (1.0F - 0.08F * var5);
      if (var4) {
         GuiGlass.circle(var1, var2.cx, var2.cy, var6, Motion.fade(GuiGlass.mix(-1184272, -1, var2.hover), var3));
      } else {
         float var7 = Math.max(var2.hover, var5);
         GuiGlass.circle(var1, var2.cx, var2.cy, var6, Motion.fade(536870911, var3 * var7));
      }
   }

   private static void playIcon(GuiGraphics var0, float var1, float var2, float var3, int var4) {
      float var5 = 10.0F * var3;
      GuiGlass.poly(var0, var4, var1 - 0.36F * var5, var2 - 0.5F * var5, var1 + 0.5F * var5, var2, var1 - 0.36F * var5, var2 + 0.5F * var5);
   }

   private static void pauseIcon(GuiGraphics var0, float var1, float var2, float var3, int var4) {
      float var5 = 9.5F * var3;
      float var6 = 0.3F * var5;
      float var7 = 0.24F * var5;
      GuiGlass.rect(var0, var1 - var7 / 2.0F - var6, var2 - var5 / 2.0F, var1 - var7 / 2.0F, var2 + var5 / 2.0F, 0.35F * var6, var4);
      GuiGlass.rect(var0, var1 + var7 / 2.0F, var2 - var5 / 2.0F, var1 + var7 / 2.0F + var6, var2 + var5 / 2.0F, 0.35F * var6, var4);
   }

   private void skipIcon(GuiGraphics var1, IpodScreen.Control var2, int var3, float var4) {
      float var5 = 1.0F - 0.08F * Motion.press(var2.pressedAt);
      float var6 = 7.5F * var5;
      float var7 = 0.52F * var6;
      int var8 = Motion.fade(-657929, var4);

      for (int var9 = 0; var9 < 2; var9++) {
         float var10 = var2.cx - var3 * (var7 - var9 * var7);
         float var11 = var10 + var3 * var7;
         GuiGlass.poly(var1, var8, var10, var2.cy - var6 / 2.0F, var11, var2.cy, var10, var2.cy + var6 / 2.0F);
      }
   }

   private void text(GuiGraphics var1, String var2, float var3, float var4, float var5, boolean var6, int var7, float var8) {
      int var9 = Math.round((var7 >>> 24) * Mth.m_14036_(var8, 0.0F, 1.0F));
      if (var9 >= 3) {
         int var10 = var9 << 24 | var7 & 16777215;
         if (GuiGlass.smoothText()) {
            GuiGlass.text(var1, var2, var3, var4, var5, var6, var10);
         } else if (var9 >= 6) {
            float var11 = mcScale(var5);
            PoseStack var12 = var1.m_280168_();
            var12.m_85836_();
            var12.m_252880_(var3, var4 - 7.0F * var11, 0.0F);
            var12.m_85841_(var11, var11, 1.0F);
            var1.m_280614_(this.f_96547_, var6 ? Component.m_237113_(var2).m_130940_(ChatFormatting.BOLD) : Component.m_237113_(var2), 0, 0, var10, false);
            var12.m_85849_();
         }
      }
   }

   private float textWidth(String var1, float var2, boolean var3) {
      if (GuiGlass.smoothText()) {
         return GuiGlass.textWidth(var1, var2, var3);
      }

      int var4 = var3 ? this.f_96547_.m_92852_(Component.m_237113_(var1).m_130940_(ChatFormatting.BOLD)) : this.f_96547_.m_92895_(var1);
      return var4 * mcScale(var2);
   }

   private static float mcScale(float var0) {
      return 0.716F * var0 / 7.0F;
   }

   private String fit(String var1, float var2, float var3, boolean var4) {
      String var5 = var1 + "\u0000" + var2 + "\u0000" + var3 + (var4 ? "b" : "");
      String var6 = this.fitted.get(var5);
      if (var6 != null) {
         return var6;
      }

      String var7 = var1;
      if (this.textWidth(var1, var3, var4) > var2) {
         String var8 = GuiGlass.smoothText() ? "…" : "...";
         int var9 = var1.length();

         while (var9 > 0 && this.textWidth(var1.substring(0, var9).stripTrailing() + var8, var3, var4) > var2) {
            var9--;
         }

         var7 = var1.substring(0, var9).stripTrailing() + var8;
      }

      if (this.fitted.size() > 512) {
         this.fitted.clear();
      }

      this.fitted.put(var5, var7);
      return var7;
   }

   private final class Control {
      final Runnable action;
      float cx;
      float cy;
      float w;
      float h;
      float hover;
      long pressedAt;

      Control(Runnable var2) {
         this.action = var2;
      }

      void place(float var1, float var2, float var3, float var4) {
         this.cx = var1;
         this.cy = var2;
         this.w = var3;
         this.h = var4;
      }

      boolean contains(double var1, double var3) {
         return Math.abs(var1 - this.cx) <= this.w / 2.0F + 1.0F && Math.abs(var3 - this.cy) <= this.h / 2.0F + 1.0F;
      }

      float left() {
         return this.cx - this.w / 2.0F;
      }
   }
}
