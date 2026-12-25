package dev.ipodmod.client;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraftforge.fml.loading.FMLPaths;

public enum Media {
   MUSIC("ipod_music", "ipodmod.gui.title", "ipodmod.gui.empty", "ipodmod.gui.open_folder", Set.of("mp3", "ogg", "m4a", "wav", "flac")),
   VIDEOS("ipod_videos", "ipodmod.ui.videos", "ipodmod.gui.empty.videos", "ipodmod.gui.folder.videos", Set.of("mp4", "mkv", "webm", "mov", "avi", "m4v")),
   PHOTOS("ipod_photos", "ipodmod.ui.photos", "ipodmod.gui.empty.photos", "ipodmod.gui.folder.photos", Set.of("png", "jpg", "jpeg", "jfif", "bmp", "gif", "heic", "heif", "webp")),
   PODCASTS("ipod_podcasts", "ipodmod.ui.podcasts", "ipodmod.gui.empty.podcasts", "ipodmod.gui.folder.podcasts", Set.of("mp3", "ogg", "m4a", "wav", "flac"));

   private final String dir;
   final String titleKey;
   final String emptyKey;
   final String folderKey;
   private final Set<String> exts;

   Media(String var3, String var4, String var5, String var6, Set<String> var7) {
      this.dir = var3;
      this.titleKey = var4;
      this.emptyKey = var5;
      this.folderKey = var6;
      this.exts = var7;
   }

   public Path folder() {
      return FMLPaths.GAMEDIR.get().resolve(this.dir);
   }

   boolean playable() {
      return this == MUSIC || this == PODCASTS;
   }

   /** Where the file is in this folder, as a name for it. */
   String inside(Path file) {
      return this.folder().toAbsolutePath().normalize().relativize(file.toAbsolutePath().normalize()).toString();
   }

   List<String> extensions() {
      return this.exts.stream().sorted().toList();
   }

   boolean accepts(Path var1) {
      String var2 = var1.getFileName().toString().toLowerCase(Locale.ROOT);
      int var3 = var2.lastIndexOf(46);
      return var3 > 0 && this.exts.contains(var2.substring(var3 + 1));
   }

   String countKey(int var1) {
      String var2 = this == MUSIC ? "ipodmod.gui.count" : "ipodmod.gui.count." + this.name().toLowerCase(Locale.ROOT);
      return var1 == 1 ? var2 + "_one" : var2;
   }

   public List<MusicLibrary.Track> scan() {
      if (this == VIDEOS) {
         VideoCache.forget();
      } else if (this.playable()) {
         SoundCache.forget();
      }

      return MusicLibrary.scan(this);
   }
}
