package dev.ipodmod.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

final class RawTexture extends AbstractTexture {
   final int width;
   final int height;
   private final int levels;

   RawTexture(int var1, int var2) {
      this(var1, var2, 0);
   }

   /** levels: how many smaller ones are made of it, for where it is seen much smaller than it is. */
   RawTexture(int var1, int var2, int levels) {
      this.width = var1;
      this.height = var2;
      this.levels = levels;
      TextureUtil.prepareImage(this.m_117963_(), levels, var1, var2);
      this.m_117960_(true, levels > 0);
      GlStateManager._texParameter(3553, 10242, 33071);
      GlStateManager._texParameter(3553, 10243, 33071);
   }

   void upload(ByteBuffer var1) {
      this.m_117966_();
      GlStateManager._pixelStore(3314, 0);
      GlStateManager._pixelStore(3316, 0);
      GlStateManager._pixelStore(3315, 0);
      GlStateManager._pixelStore(3317, 4);
      GlStateManager._texSubImage2D(3553, 0, 0, 0, this.width, this.height, 6408, 5121, MemoryUtil.memAddress(var1));
      if (this.levels > 0) {
         GL30.glGenerateMipmap(3553);
      }
   }

   @Override
   public void m_6704_(ResourceManager var1) {
   }
}
