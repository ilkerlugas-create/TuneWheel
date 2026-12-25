package dev.ipodmod;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod("ipodmod")
public class IpodMod {
   public static final String MODID = "ipodmod";
   public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "ipodmod");
   public static final RegistryObject<Item> IPOD = ITEMS.register("ipod", () -> new IpodItem(new Properties().m_41487_(1)));
   public static final RegistryObject<Item> STICKERS = ITEMS.register("stickers", () -> new StickerItem(new Properties()));
   public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "ipodmod");
   public static final RegistryObject<EntityType<IpodItemEntity>> IPOD_ENTITY = ENTITIES.register(
      "ipod", () -> Builder.m_20704_(IpodItemEntity::new, MobCategory.MISC).m_20699_(0.25F, 0.25F).m_20702_(6).m_20717_(20).m_20712_("ipodmod:ipod")
   );
   public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.f_279569_, "ipodmod");
   /** The mod's own tab in the creative inventory. */
   public static final RegistryObject<CreativeModeTab> TAB = TABS.register(
      "main",
      () -> CreativeModeTab.builder()
         .m_257941_(Component.m_237115_("itemGroup.ipodmod"))
         .m_257737_(() -> new ItemStack(IPOD.get()))
         .m_257501_((parameters, output) -> {
            output.m_246326_(IPOD.get());
            output.m_246326_(STICKERS.get());
         })
         .m_257652_()
   );

   public IpodMod() {
      IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
      ITEMS.register(modBus);
      ENTITIES.register(modBus);
      TABS.register(modBus);
      modBus.addListener(this::addToCreativeTab);
   }

   private void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
      if (event.getTabKey() == CreativeModeTabs.f_256869_) {
         event.accept(IPOD);
      }
   }
}
