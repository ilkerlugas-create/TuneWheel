package dev.ipodmod.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.platform.NativeImage.Format;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL30;

/** A picture of the mod's own that stays smooth however small it is drawn. */
final class SmoothTexture extends AbstractTexture {
   private static final int MIP_LEVELS = 5;
   private static final Map<ResourceLocation, ResourceLocation> READY = new HashMap<>();
   private static final Map<ResourceLocation, CompletableFuture<NativeImage>> COMING = new HashMap<>();
   private final ResourceLocation file;
   /** Read beforehand; only the first time. */
   @Nullable
   private NativeImage image;

   private SmoothTexture(ResourceLocation file, @Nullable NativeImage image) {
      this.file = file;
      this.image = image;
   }

   /** Reads it at once if it isn't there yet; for the small ones. */
   static ResourceLocation now(ResourceLocation file) {
      ResourceLocation ready = READY.get(file);
      return ready != null ? ready : register(file, null);
   }

   /** Null as long as it is being read, which happens next to the game. */
   @Nullable
   static ResourceLocation soon(ResourceLocation file) {
      ResourceLocation ready = READY.get(file);
      if (ready != null) {
         return ready;
      }

      CompletableFuture<NativeImage> coming = COMING.computeIfAbsent(file, f -> {
         ResourceManager manager = Minecraft.m_91087_().m_91098_();
         return CompletableFuture.supplyAsync(() -> {
            try {
               return read(manager, f);
            } catch (IOException e) {
               LogUtils.getLogger().warn("iPod: {} can't be read", f, e);
               return null;
            }
         }, Util.m_183991_());
      });
      if (!coming.isDone()) {
         return null;
      }

      COMING.remove(file);
      return register(file, coming.join());
   }

   private static ResourceLocation register(ResourceLocation file, @Nullable NativeImage image) {
      ResourceLocation name = new ResourceLocation(file.m_135827_(), "dynamic/" + file.m_135815_());
      Minecraft.m_91087_().m_91097_().m_118495_(name, new SmoothTexture(file, image));
      READY.put(file, name);
      return name;
   }

   private static NativeImage read(ResourceManager manager, ResourceLocation file) throws IOException {
      try (InputStream in = manager.m_215595_(file)) {
         return NativeImage.m_85048_(Format.RGBA, in);
      }
   }

   @Override
   public void m_6704_(ResourceManager manager) throws IOException {
      NativeImage img = this.image != null ? this.image : read(manager, this.file);
      this.image = null;
      int w = img.m_84982_();
      int h = img.m_85084_();
      int levels = Math.max(MIP_LEVELS, 32 - Integer.numberOfLeadingZeros(Math.max(w, h)) - 5);
      TextureUtil.prepareImage(this.m_117963_(), levels, w, h);
      img.m_85013_(0, 0, 0, 0, 0, w, h, true, true, true, true);
      GL30.glGenerateMipmap(3553);
   }
}