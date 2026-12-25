package dev.ipodmod.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

public final class IpodPlayer {
   private static List<MusicLibrary.Track> tracks = List.of();
   private static int index = -1;
   @Nullable
   private static MusicLibrary.Track current;
   private static Lyrics lyrics = Lyrics.EMPTY;
   private static long durationMs;
   private static boolean playing;
   private static long positionMs;
   private static long carryNanos;
   private static long lastNanos;
   private static long playStartedNanos;
   @Nullable
   private static IpodSoundInstance sound;
   @Nullable
   private static ResourceLocation cover;
   @Nullable
   private static UUID owner;
   @Nullable
   private static MixCore.Transition mix;
   @Nullable
   private static MusicLibrary.Track mixTo;
   @Nullable
   private static Path noMixFor;
   private static int shuffleNext = -1;
   private static int planTicks;
   private static final Map<Path, Long> lyricsAsked = new HashMap<>();
   @Nullable
   private static Beats.Plan clockPlan;
   private static double clockMixS;
   private static final Logger LOGGER = LogUtils.getLogger();
   private static final Random RANDOM = new Random();
   private static boolean scrubbing;
   private static boolean playAfterScrub;
   private static int scrubDir;
   private static int scrubTicks;
   private static int silentStarts;
   /** The game's sound is turned all the way down, and then it doesn't play sounds at all: the song goes on by the clock. */
   private static boolean silent;
   /** The song still has to be made playable (see SoundCache); it begins when that is done. */
   @Nullable
   private static SoundCache.Making making;
   /** Why the song that was chosen can't be played. */
   @Nullable
   private static Component trouble;
   /** It came up because the one before it was over, not because somebody chose it. */
   private static boolean byItself;
   private static int unplayable;
   /** Those that were made playable in advance; one that can't be is not tried over and over. */
   private static final Set<Path> PREPARED = new HashSet<>();
   private static Media source = Media.MUSIC;
   @Nullable
   private static Path savedSong;
   private static long savedAt;
   private static boolean savedPlaying;
   private static final Map<UUID, IpodPlayer.Memory> MEMORIES = new HashMap<>();
   @Nullable
   private static UUID live;

   private IpodPlayer() {
   }

   static boolean mine() {
      return owner == null || owner.equals(Ipods.viewing());
   }

   @Nullable
   static UUID owner() {
      return current != null ? owner : null;
   }

   private static IpodSettings settings() {
      return IpodSettings.of(owner != null ? owner : Ipods.viewing());
   }

   public static List<MusicLibrary.Track> tracks() {
      return tracks;
   }

   public static int index() {
      return mine() ? index : -1;
   }

   @Nullable
   public static MusicLibrary.Track current() {
      return mine() ? current : null;
   }

   public static Lyrics lyrics() {
      return lyrics;
   }

   public static long durationMs() {
      return durationMs;
   }

   public static boolean isPlaying() {
      return mine() && playing;
   }

   @Nullable
   public static ResourceLocation cover() {
      return cover;
   }

   /** 0 to 1 while the song is being made playable, below 0 if there is nothing to do. */
   static float preparing() {
      SoundCache.Making job = making;
      return job == null || !mine() ? -1.0F : job.progress;
   }

   /** What stands in the place of the times as long as the song doesn't play: how far it is, or why it can't. */
   @Nullable
   static String notReady() {
      if (!mine()) {
         return null;
      } else if (trouble != null) {
         return trouble.getString();
      } else {
         return making == null ? null : Component.m_237110_("ipodmod.ui.song_preparing", Math.round(making.progress * 100.0F)).getString();
      }
   }

   /** Whether what plays (or waits) comes out of this folder. */
   static boolean playsFrom(Path dir) {
      MusicLibrary.Track now = current;
      return now != null && now.audio().startsWith(dir);
   }

   static boolean anyPlaying() {
      return playing;
   }

   static boolean anyScrubbing() {
      return scrubbing;
   }

   public static long positionMs() {
      long var0 = positionMs;
      if (playing && making == null && !Minecraft.m_91087_().m_91104_()) {
         long var2 = System.nanoTime();
         if (clockPlan != null) {
            var0 = Math.round(Beats.nextSongTime(clockPlan, clockMixS + (var2 - countFrom(var2)) / 1.0E9) * 1000.0);
         } else {
            var0 += (var2 - countFrom(var2) + carryNanos) / 1000000L;
         }
      }

      return durationMs > 0L ? Math.min(var0, durationMs) : var0;
   }

   static void mixChanged() {
      shuffleNext = -1;
      noMixFor = null;
      if (mix != null && mix.state < 2) {
         if (sound != null && sound.transition() == mix) {
            sound.transition(null);
         }

         mix = null;
         mixTo = null;
      }
   }

   static void settingsChanged() {
      if (mine()) {
         mixChanged();
      }
   }

   private static int upcoming() {
      IpodSettings var0 = settings();
      if (tracks.isEmpty() || var0.repeat == IpodPlayer.Repeat.ONE) {
         return -1;
      }

      if (!var0.shuffle) {
         return index + 1 >= tracks.size() && var0.repeat == IpodPlayer.Repeat.OFF ? -1 : (index + 1) % tracks.size();
      }

      if (shuffleNext < 0 || shuffleNext >= tracks.size()) {
         shuffleNext = randomOther();
      }

      return shuffleNext;
   }

   private static void planMix() {
      if (source == Media.MUSIC && settings().autoMix && mix == null && playing && sound != null && current != null && !scrubbing) {
         MixCore.Transition var0 = sound.transition();
         if (var0 == null || var0.state < 0 || var0.state >= 3) {
            Path var1 = current.audio();
            if (!var1.equals(noMixFor)) {
               int var2 = upcoming();
               if (var2 >= 0) {
                  MusicLibrary.Track var3 = MusicLibrary.sure(tracks.get(var2), source);
                  if (!var3.audio().equals(var1) && SoundCache.playable(var3.audio()) != null) {
                     Beats.Analysis var4 = AutoMix.analysis(var1);
                     Beats.Analysis var5 = AutoMix.analysis(var3.audio());
                     if (var4 != null && var5 != null) {
                        if (var3.lrc() == null && LyricsFinder.saved(var3.audio()) == null && settings().looksUpLyrics()) {
                           Long var6 = lyricsAsked.get(var3.audio());
                           long var7 = System.currentTimeMillis();
                           if (var6 == null) {
                              lyricsAsked.put(var3.audio(), var7);
                              LyricsFinder.find(var3, MusicLibrary.durationMs(var3.audio()), var0x -> {});
                              return;
                           }

                           if (var7 - var6 < 15000L) {
                              return;
                           }
                        }

                        double var12 = AutoMix.vocals(current, var4)[1];
                        double var8 = AutoMix.vocals(var3, var5)[0];
                        Beats.Plan var10 = Beats.plan(var4, var5, var12, var8);
                        if (var10 != null && !(var10.aStartS() * 1000.0 < positionMs + 8000L)) {
                           Path var11 = var3.audio();
                           mix = new MixCore.Transition(var1, var11, var10, () -> AutoMix.open(var11, var10.bStartS()));
                           mixTo = var3;
                           sound.transition(mix);
                           LOGGER.info("iPod AutoMix: {} -> {}: {}", var1.getFileName(), var11.getFileName(), var10.describe());
                        } else {
                           noMixFor = var1;
                        }
                     } else if (AutoMix.unmixable(var1) || AutoMix.unmixable(var3.audio())) {
                        noMixFor = var1;
                     }
                  }
               }
            }
         }
      }
   }

   /** The next song is made playable while this one plays, so that it can follow at once. */
   private static void prepareNext() {
      if (playing && making == null && source.playable()) {
         int next = upcoming();
         if (next >= 0 && next < tracks.size()) {
            Path file = tracks.get(next).audio();
            if (SoundCache.needed(file) && PREPARED.add(file)) {
               SoundCache.request(file, false);
            }
         }
      }
   }

   private static void adopt() {
      MixCore.Transition var0 = mix;
      MusicLibrary.Track var1 = mixTo;
      mix = null;
      mixTo = null;
      if (var0 != null && var1 != null) {
         int var2 = -1;

         for (int var3 = 0; var3 < tracks.size(); var3++) {
            if (tracks.get(var3).audio().equals(var1.audio())) {
               var2 = var3;
            }
         }

         if (var2 >= 0) {
            double var5 = positionMs / 1000.0 - var0.plan.aStartS();
            enter(var2);
            clockPlan = var0.plan;
            clockMixS = var5;
            positionMs = Math.round(Beats.nextSongTime(clockPlan, clockMixS) * 1000.0);
            carryNanos = 0L;
         }
      }
   }

   private static long countFrom(long var0) {
      if (sound == null || silent) {
         return lastNanos;
      } else {
         long var2 = sound.startedNanos();
         if (var2 == 0L) {
            return var0 - playStartedNanos > 2000000000L ? lastNanos : var0;
         } else {
            return Math.min(var0, Math.max(lastNanos, var2));
         }
      }
   }

   public static void refresh() {
      tracks = source == Media.VIDEOS ? VideoCache.readyTracks() : source.scan();

      for (int i = 0; current != null && i < tracks.size(); i++) {
         MusicLibrary.Track now = tracks.get(i);
         if (now.audio().equals(current.audio())) {
            index = i; // files may have come in before it
            if (!now.equals(current)) {
               MusicLibrary.Track before = current;
               current = now;
               if (!Objects.equals(now.cover(), before.cover())) {
                  loadCover(now);
               }

               if (!Objects.equals(now.lrc(), before.lrc())) {
                  lyrics = Lyrics.load(now.lrc());
               }
            }

            break;
         }
      }
   }

   public static Media source() {
      return source;
   }

   public static void useSource(Media var0) {
      if (var0 != Media.PHOTOS) {
         if (var0 != source) {
            if (source == Media.MUSIC) {
               savedSong = current != null ? current.audio() : null;
               savedAt = current != null ? positionMs() : 0L;
               savedPlaying = playing;
            }

            stop();
            source = var0;
            tracks = List.of();
         }

         refresh();
      }
   }

   static void switchTo(UUID var0, boolean var1) {
      UUID var2 = owner != null ? owner : live;
      live = var0;
      if (!var0.equals(var2)) {
         if (var2 != null) {
            if (scrubbing) {
               scrubbing = false;
               playing = playAfterScrub;
            }

            boolean var3 = current != null && (playing || var1);
            MEMORIES.put(
               var2,
               new IpodPlayer.Memory(
                  source, current != null ? current.audio() : null, current != null ? positionMs() : 0L, var3, savedSong, savedAt, savedPlaying
               )
            );
         }

         stop();
         owner = var0;
         IpodPlayer.Memory var7 = MEMORIES.remove(var0);
         source = var7 != null ? var7.source() : Media.MUSIC;
         savedSong = var7 != null ? var7.savedSong() : null;
         savedAt = var7 != null ? var7.savedAt() : 0L;
         savedPlaying = var7 != null && var7.savedPlaying();
         tracks = List.of();
         refresh();
         if (var7 != null && var7.track() != null) {
            for (int var4 = 0; var4 < tracks.size(); var4++) {
               if (tracks.get(var4).audio().equals(var7.track())) {
                  enter(var4);
                  long var5 = var7.at();
                  if (durationMs > 0L) {
                     var5 = Math.min(var5, Math.max(0L, durationMs - 1000L));
                  }

                  if (var7.playing()) {
                     startAt(Math.max(0L, var5));
                  } else {
                     positionMs = Math.max(0L, var5);
                     playing = false;
                  }

                  return;
               }
            }
         }
      }
   }

   static void forgetAll() {
      MEMORIES.clear();
      live = null;
   }

   static void coverFound(Path var0, Path var1) {
      ArrayList var2 = new ArrayList<>(tracks);

      for (int var3 = 0; var3 < var2.size(); var3++) {
         MusicLibrary.Track var4 = (MusicLibrary.Track)var2.get(var3);
         if (var4.audio().equals(var0) && var4.cover() == null) {
            var2.set(var3, withCover(var4, var1));
         }
      }

      tracks = List.copyOf(var2);
      CoverArt.retain(tracks);
      if (current != null && current.audio().equals(var0) && current.cover() == null) {
         current = withCover(current, var1);
         loadCover(current);
      }
   }

   /** More of the songs' own information was read. */
   static void tagsRead(Media media) {
      if (source == media) {
         refresh();
         CoverArt.retain(tracks);
      }

      IpodUi.filesChanged(media);
      if (Minecraft.m_91087_().f_91080_ instanceof IpodScreen screen) {
         screen.tagsRead(media);
      }
   }

   /** The song's cover or lyrics are those of another one. */
   static void reject(Rejected.What what, MusicLibrary.Track song) {
      Path file = what.of(song);
      if (file != null) {
         Rejected.add(what, song.audio(), file.equals(MusicLibrary.coverFile(song.audio())) ? song.audio() : file);
         corrected(song.audio());
      }
   }

   /** They were right, or may be looked for again. */
   static void takeBack(Rejected.What what, MusicLibrary.Track song) {
      Rejected.takeBack(what, song.audio());
      if (what == Rejected.What.COVER) {
         CoverFinder.again(song.audio());
      } else {
         LyricsFinder.again(song.audio());
      }

      corrected(song.audio());
   }

   private static void corrected(Path song) {
      tagsRead(Media.MUSIC);
      if (source == Media.MUSIC && current != null && current.audio().equals(song)) {
         lyrics = Lyrics.load(current.lrc());
         if (current.lrc() == null) {
            lookUpLyrics();
         }

         if (current.cover() == null) {
            CoverFinder.find(current, settings().online);
         }
      }
   }

   private static MusicLibrary.Track withCover(MusicLibrary.Track var0, Path var1) {
      return new MusicLibrary.Track(var0.title(), var0.artist(), var0.audio(), var0.lrc(), var1);
   }

   public static boolean resumeSong() {
      Path var0 = savedSong;
      savedSong = null;
      if (var0 != null && source == Media.MUSIC) {
         if (tracks.isEmpty()) {
            refresh();
         }

         for (int var1 = 0; var1 < tracks.size(); var1++) {
            if (tracks.get(var1).audio().equals(var0)) {
               owner = Ipods.viewing();
               stopSound();
               scrubbing = false;
               clockPlan = null;
               enter(var1);
               long var2 = savedAt;
               if (durationMs > 0L) {
                  var2 = Math.min(var2, Math.max(0L, durationMs - 1000L));
               }

               if (savedPlaying) {
                  startAt(Math.max(0L, var2));
               } else {
                  positionMs = Math.max(0L, var2);
                  playing = false;
               }

               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static void play(int var0) {
      owner = Ipods.viewing();
      playTrack(var0);
   }

   private static void playTrack(int var0) {
      if (tracks.isEmpty()) {
         refresh();
      }

      if (tracks.isEmpty()) {
         notify(Component.m_237115_("ipodmod.msg.no_songs"));
      } else {
         var0 = Math.floorMod(var0, tracks.size());
         stopSound();
         scrubbing = false;
         clockPlan = null;
         byItself = false;
         enter(var0);
         startAt(0L);
      }
   }

   private static void enter(int var0) {
      index = var0;
      silentStarts = 0;
      trouble = null;
      current = MusicLibrary.sure(tracks.get(var0), source);
      if (current != tracks.get(var0)) {
         List<MusicLibrary.Track> known = new ArrayList<>(tracks);
         known.set(var0, current);
         tracks = List.copyOf(known);
      }

      mix = null;
      mixTo = null;
      noMixFor = null;
      shuffleNext = -1;
      durationMs = MusicLibrary.durationMs(current.audio());
      Path var1 = current.lrc() != null ? current.lrc() : LyricsFinder.saved(current.audio());
      lyrics = Lyrics.load(var1);
      if (var1 == null) {
         lookUpLyrics();
      }

      loadCover(current);
   }

   private static void lookUpLyrics() {
      if (current != null && source == Media.MUSIC && settings().looksUpLyrics()) {
         MusicLibrary.Track asked = current;
         LyricsFinder.find(asked, durationMs, found -> {
            if (current != null && current.audio().equals(asked.audio())) {
               lyrics = Lyrics.load(found);
               if (settings().online) {
                  CoverFinder.artistKnown(current);
               }
            }
         });
      }
   }

   static void toggleLyrics() {
      IpodSettings s = IpodSettings.viewing();
      s.lyrics = !s.lyrics;
      IpodSettings.save();
      lookAgain(s);
   }

   static void toggleOnline() {
      IpodSettings s = IpodSettings.viewing();
      s.online = !s.online;
      IpodSettings.save();
      if (s.online) {
         CoverArt.retain(List.of()); // those without a cover are looked up now
      }

      lookAgain(s);
   }

   /** Something may be looked up that wasn't until now. */
   private static void lookAgain(IpodSettings s) {
      if (s.online && mine() && current != null) {
         if (lyrics.isEmpty()) {
            lookUpLyrics();
         }

         if (source == Media.MUSIC) {
            CoverFinder.find(current, true);
         }
      }
   }

   public static void togglePause() {
      if (!scrubbing || !mine()) {
         if (current == null || !mine()) {
            play(0);
         } else if (playing) {
            positionMs = positionMs();
            stopSound();
            playing = false;
         } else {
            startAt(positionMs);
         }
      }
   }

   public static boolean shuffle() {
      return IpodSettings.viewing().shuffle;
   }

   public static IpodPlayer.Repeat repeat() {
      return IpodSettings.viewing().repeat;
   }

   public static long loopChangedAt() {
      return IpodSettings.viewing().loopChangedAt;
   }

   public static void toggleShuffle() {
      IpodSettings var0 = IpodSettings.viewing();
      var0.shuffle = !var0.shuffle;
      IpodSettings.save();
      settingsChanged();
   }

   public static void cycleRepeat() {
      IpodSettings var0 = IpodSettings.viewing();
      IpodPlayer.Repeat var1 = var0.repeat;
      var0.repeat = IpodPlayer.Repeat.values()[(var0.repeat.ordinal() + 1) % IpodPlayer.Repeat.values().length];
      if (var1 == IpodPlayer.Repeat.ONE != (var0.repeat == IpodPlayer.Repeat.ONE)) {
         var0.loopChangedAt = System.nanoTime();
      }

      IpodSettings.save();
      settingsChanged();
   }

   public static void toggleLoop() {
      IpodSettings var0 = IpodSettings.viewing();
      if (var0.repeat == IpodPlayer.Repeat.ONE) {
         var0.repeat = var0.beforeLoop;
      } else {
         var0.beforeLoop = var0.repeat;
         var0.repeat = IpodPlayer.Repeat.ONE;
      }

      var0.loopChangedAt = System.nanoTime();
      IpodSettings.save();
      settingsChanged();
   }

   public static boolean shuffleAll() {
      useSource(Media.MUSIC);
      if (tracks.isEmpty()) {
         notify(Component.m_237115_("ipodmod.msg.no_songs"));
         return false;
      } else {
         IpodSettings.viewing().shuffle = true;
         IpodSettings.save();
         play(randomOther());
         return true;
      }
   }

   private static int randomOther() {
      int var0 = tracks.size();
      if (var0 <= 1) {
         return 0;
      }

      int var1 = RANDOM.nextInt(var0 - 1);
      return index >= 0 && var1 >= index ? var1 + 1 : var1;
   }

   public static void next() {
      if (!mine()) {
         play(0);
      } else {
         playTrack(settings().shuffle ? randomOther() : index + 1);
      }
   }

   private static void finished() {
      if (settings().repeat == IpodPlayer.Repeat.ONE) {
         playTrack(index);
      } else {
         int var0 = upcoming();
         if (var0 < 0) {
            stop();
         } else {
            playTrack(var0);
         }
      }

      byItself = true;
   }

   private static void cantPlay(@Nullable Component why) {
      making = null;
      playing = false;
      Component text = Component.m_237110_("ipodmod.ui.song_failed", why == null ? "?" : why);
      if (byItself && settings().repeat != IpodPlayer.Repeat.ONE && ++unplayable < tracks.size()) {
         notify(text); // nobody chose this one, so the music goes on with the next
         finished();
      } else {
         unplayable = 0;
         trouble = text;
      }
   }

   public static void previous() {
      if (!mine()) {
         play(-1);
      } else if (current != null && positionMs() > 3000L) {
         playTrack(index);
      } else {
         playTrack(index - 1);
      }
   }

   public static void stop() {
      stopSound();
      scrubbing = false;
      playing = false;
      current = null;
      index = -1;
      positionMs = 0L;
      trouble = null;
      lyrics = Lyrics.EMPTY;
      mix = null;
      mixTo = null;
      clockPlan = null;
      releaseCover();
   }

   private static void startAt(long var0) {
      if (current != null) {
         WebPlayer.ownStarted(source == Media.MUSIC);
         Minecraft var2 = Minecraft.m_91087_();
         var2.m_91397_().m_120186_();
         clockPlan = null;
         trouble = null;
         SoundCache.Making job = SoundCache.request(current.audio(), true);
         if (job.state != VideoCache.State.READY) {
            making = job;
            positionMs = var0;
            carryNanos = 0L;
            playing = true;
            return;
         }

         unplayable = 0;
         sound = new IpodSoundInstance(current.audio(), var0);
         if (mix != null) {
            if (mix.from.equals(current.audio()) && mix.plan.aStartS() * 1000.0 > var0 + 6000L) {
               mix = mix.again();
               sound.transition(mix);
            } else {
               mix = null;
               mixTo = null;
            }
         }

         var2.m_91106_().m_120367_(sound);
         positionMs = var0;
         carryNanos = 0L;
         lastNanos = System.nanoTime();
         playStartedNanos = lastNanos;
         playing = true;
         silent = lost(var2);
      }
   }

   private static boolean lost(Minecraft game) {
      return IpodVolume.game() <= 0.0F && (IpodVolume.dropped() || !game.m_91106_().m_120403_(sound));
   }

   /** Whichever iPod it is that plays: Spotify or Apple Music has begun to. */
   static void pauseAny() {
      if (playing) {
         positionMs = positionMs();
         stopSound();
         playing = false;
      }

      playAfterScrub = false;
   }

   private static void stopSound() {
      making = null;
      if (sound != null) {
         sound.end();
         Minecraft.m_91087_().m_91106_().m_120399_(sound);
         sound = null;
         silent = false;
      }
   }

   public static boolean isScrubbing() {
      return scrubbing;
   }

   public static int scrubDir() {
      return scrubDir;
   }

   public static int scrubSpeed() {
      int top = durationMs > 5400000L ? 7 : (durationMs > 2400000L ? 6 : 5); // an hour of podcast needs more than a song
      return 2 << Math.min(top, scrubTicks / 20);
   }

   public static void beginScrub(int var0) {
      if (current != null && !scrubbing) {
         playAfterScrub = playing;
         if (playing) {
            positionMs = positionMs();
            stopSound();
            playing = false;
         }

         scrubbing = true;
         scrubDir = var0;
         scrubTicks = 0;
      }
   }

   public static void endScrub() {
      if (scrubbing) {
         scrubbing = false;
         if (playAfterScrub) {
            startAt(positionMs);
         }
      }
   }

   public static void tick() {
      long var0 = System.nanoTime();
      Minecraft var2 = Minecraft.m_91087_();
      if (making != null && !var2.m_91104_()) {
         if (making.state == VideoCache.State.READY) {
            making = null;
            if (durationMs <= 0L && current != null) {
               durationMs = MusicLibrary.durationMs(current.audio());
            }

            startAt(positionMs);
         } else if (making.state == VideoCache.State.FAILED) {
            cantPlay(making.error);
         }
      }

      if (playing && making == null && !var2.m_91104_()) {
         long var3 = var0 - countFrom(var0) + carryNanos;
         if (clockPlan != null) {
            clockMixS = clockMixS + (var0 - countFrom(var0)) / 1.0E9;
            positionMs = Math.round(Beats.nextSongTime(clockPlan, clockMixS) * 1000.0);
            carryNanos = 0L;
            if (clockMixS > clockPlan.lengthS() + clockPlan.rampS()) {
               clockPlan = null;
            }
         } else {
            positionMs += var3 / 1000000L;
            carryNanos = var3 % 1000000L;
         }
      }

      lastNanos = var0;
      if (mix != null && sound != null && playing && sound.transition() == mix) {
         if (mix.state == -1) {
            LOGGER.info("iPod AutoMix: the mix into {} didn't happen; the song plays to its end", mix.to);
            sound.transition(null);
            noMixFor = current == null ? null : current.audio();
            mix = null;
            mixTo = null;
         } else if (mix.state >= 2 && positionMs >= mix.plan.handoffS() * 1000.0) {
            adopt();
         }
      }

      if (++planTicks >= 10) {
         planTicks = 0;
         prepareNext();
         planMix();
      }

      if (scrubbing) {
         scrubTicks++;
         long var7 = 50L * scrubSpeed();
         positionMs = positionMs + scrubDir * var7;
         long var5 = Math.max(0L, durationMs - 500L);
         if (positionMs < 0L) {
            positionMs = 0L;
         }

         if (durationMs > 0L && positionMs > var5) {
            positionMs = var5;
         }
      }

      if (playing && sound != null && !var2.m_91104_()) {
         if (lost(var2)) {
            silent = true;
            if (durationMs > 0L && positionMs >= durationMs) {
               finished();
            }
         } else if (silent) {
            stopSound();
            startAt(positionMs); // it can be heard again
         } else if (var2.m_91106_().m_120403_(sound)) {
            if (var0 - playStartedNanos > 3000000000L) {
               silentStarts = 0;
            }
         } else if (var0 - playStartedNanos > 1000000000L) {
            if (!sound.over() && silentStarts < 3) {
               // it never got to play (no sound channel was free), or the game stopped all sounds, as it does on the way to another
               // dimension: it is not at its end
               silentStarts++;
               startAt(positionMs);
            } else {
               finished();
            }
         }
      }
   }

   private static void loadCover(MusicLibrary.Track var0) {
      releaseCover();
      if (var0.cover() == null) {
         if (source == Media.MUSIC) {
            CoverFinder.find(var0, settings().online);
         }
      } else {
         try (InputStream var1 = Files.newInputStream(var0.cover())) {
            NativeImage var2 = NativeImage.m_85058_(var1);
            cover = Minecraft.m_91087_().m_91097_().m_118490_("ipodmod_cover", new DynamicTexture(var2));
         } catch (IOException var6) {
            cover = null;
         }
      }
   }

   private static void releaseCover() {
      if (cover != null) {
         Minecraft.m_91087_().m_91097_().m_118513_(cover);
         cover = null;
      }
   }

   private static void notify(Component var0) {
      Minecraft var1 = Minecraft.m_91087_();
      if (var1.f_91074_ != null) {
         var1.f_91074_.m_5661_(var0, true);
      }
   }

   private record Memory(Media source, @Nullable Path track, long at, boolean playing, @Nullable Path savedSong, long savedAt, boolean savedPlaying) {
   }

   public enum Repeat {
      OFF,
      ONE,
      ALL;
   }
}
