package dev.ipodmod.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.ipodmod.IpodMod;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.minecraftforge.client.event.EntityRenderersEvent.AddLayers;
import net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.minecraftforge.client.event.InputEvent.Key;
import net.minecraftforge.client.event.InputEvent.MouseButton;
import net.minecraftforge.client.event.InputEvent.MouseScrollingEvent;
import net.minecraftforge.client.event.ModelEvent.RegisterAdditional;
import net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.RenderTickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class ClientEvents {
   private ClientEvents() {
   }

   @EventBusSubscriber(modid = "ipodmod", value = Dist.CLIENT, bus = Bus.FORGE)
   public static final class Game {
      @SubscribeEvent
      public static void onClientTick(ClientTickEvent event) {
         if (event.phase == Phase.END) {
            IpodControls.tick();
            IpodPlayer.tick();
            WebPlayer.tick();
            MenuMusic.tick();
            IpodAnim.tick();
            IpodCable.tick();
            Warmup.tick();
         }
      }

      @SubscribeEvent
      public static void onFrame(RenderTickEvent event) {
         if (event.phase == Phase.START) {
            ScreenTexture.drawAll();
            Supersampler.freeUnused();
         }
      }

      @SubscribeEvent
      public static void onStage(RenderLevelStageEvent event) {
         if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            IpodCrowd.open();
         } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            IpodCrowd.flush();
         }
      }

      @SubscribeEvent
      public static void onRenderHand(RenderHandEvent event) {
         Player p = Minecraft.m_91087_().f_91074_;
         if (p != null) {
            HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND ? p.m_5737_() : p.m_5737_().m_20828_();
            IpodAnim.setVanillaEquip(arm == HumanoidArm.RIGHT, event.getEquipProgress());
         }
      }

      @SubscribeEvent
      public static void onOverlay(Pre event) {
         if (event.getOverlay() == VanillaGuiOverlay.CROSSHAIR.type() && IpodControls.holdingIpod()) {
            event.setCanceled(true);
         }
      }

      @SubscribeEvent
      public static void onScroll(MouseScrollingEvent event) {
         if (IpodControls.onScroll(event.getScrollDelta())) {
            event.setCanceled(true);
         }
      }

      @SubscribeEvent(priority = EventPriority.HIGHEST)
      public static void onKey(Key event) {
         if (event.getAction() != 0) {
            SharedKeys.pressed(InputConstants.m_84827_(event.getKey(), event.getScanCode()));
         }
      }

      @SubscribeEvent(priority = EventPriority.HIGHEST)
      public static void onMouseButton(MouseButton.Post event) {
         if (event.getAction() != 0) {
            SharedKeys.pressed(InputConstants.Type.MOUSE.m_84895_(event.getButton()));
         }
      }

      @SubscribeEvent
      public static void onPlaySound(PlaySoundEvent event) {
         if ((IpodPlayer.anyPlaying() || WebPlayer.anyPlaying() || MenuMusic.isPlaying()) && event.getOriginalSound() != null && event.getOriginalSound().m_8070_() == SoundSource.MUSIC) {
            event.setSound(null);
         }
      }

      @SubscribeEvent
      public static void onLogout(LoggingOut event) {
         IpodPlayer.stop();
         WebPlayer.leaveWorld();
         MenuMusic.stop();
         Ipods.reset();
         IpodControls.reset();
      }
   }

   @EventBusSubscriber(modid = "ipodmod", value = Dist.CLIENT, bus = Bus.MOD)
   public static final class ModBus {
      @SubscribeEvent
      public static void registerModels(RegisterAdditional event) {
         event.register(IpodItemRenderer.MODEL_BODY);
         event.register(IpodItemRenderer.MODEL_WHEEL);
         event.register(IpodItemRenderer.MODEL_CENTER);
         event.register(IpodItemRenderer.MODEL_ICON);
      }

      @SubscribeEvent
      public static void clientSetup(FMLClientSetupEvent event) {
         IpodFont.warmUpAsync();
         Warmup.start();
         // when the game has started and its player has something else to look at
         CompletableFuture.delayedExecutor(90L, TimeUnit.SECONDS).execute(VideoCache::tidySoon);
      }

      @SubscribeEvent
      public static void registerRenderers(RegisterRenderers event) {
         event.registerEntityRenderer(IpodMod.IPOD_ENTITY.get(), IpodEntityRenderer::new);
      }

      @SubscribeEvent
      public static void addLayers(AddLayers event) {
         SkinArms.forget();
         for (String skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer pr) {
               pr.m_115326_(new IpodEarphonesLayer(pr));
            }
         }
      }

      @SubscribeEvent
      public static void registerKeys(RegisterKeyMappingsEvent event) {
         for (KeyMapping k : IpodControls.ALL) {
            event.register(k);
         }
      }

      @SubscribeEvent
      public static void registerShaders(RegisterShadersEvent event) {
         IpodRenderTypes.shapeShader = null;
         IpodRenderTypes.glassShader = null;

         try {
            event.registerShader(
               new ShaderInstance(event.getResourceProvider(), new ResourceLocation("ipodmod", "rendertype_ipod_shape"), IpodRenderTypes.SHAPE_FORMAT),
               s -> IpodRenderTypes.shapeShader = s
            );
         } catch (Exception e) {
            LogUtils.getLogger().warn("iPod shape shader unavailable, using plain edges", e);
         }

         try {
            event.registerShader(
               new ShaderInstance(event.getResourceProvider(), new ResourceLocation("ipodmod", "rendertype_ipod_glass"), IpodRenderTypes.SHAPE_FORMAT),
               s -> IpodRenderTypes.glassShader = s
            );
         } catch (Exception e) {
            LogUtils.getLogger().warn("iPod glass shader unavailable, using the plain glass", e);
         }
      }
   }
}
