package dev.compactmods.compacttunnels.modules.compactmachines;

import dev.compactmods.compacttunnels.common.TunnelConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;

final class AeTunnels {
  private static final ResourceLocation COMPACT_MACHINES_TAB =
      ResourceLocation.fromNamespaceAndPath(CompactMachinesModule.MOD_ID, "main");

  private static final DeferredRegister.Blocks BLOCKS =
      DeferredRegister.createBlocks(TunnelConstants.MOD_ID);
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems(TunnelConstants.MOD_ID);
  private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
      DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, TunnelConstants.MOD_ID);

  static final DeferredBlock<AeTunnelBlock> AE_TUNNEL =
      BLOCKS.register("ae_tunnel", () -> new AeTunnelBlock(TunnelBase.tunnelProperties()));

  static final DeferredItem<CapabilityTunnelItem> AE_TUNNEL_ITEM =
      ITEMS.register(
          "ae_tunnel", () -> new CapabilityTunnelItem(AE_TUNNEL.get(), new Item.Properties()));

  static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AeTunnelBlockEntity>>
      AE_TUNNEL_ENTITY =
          BLOCK_ENTITIES.register(
              "ae_tunnel",
              () ->
                  BlockEntityType.Builder.of(AeTunnelBlockEntity::new, AE_TUNNEL.get())
                      .build(null));

  private AeTunnels() {}

  static void register(IEventBus modBus) {
    BLOCKS.register(modBus);
    ITEMS.register(modBus);
    BLOCK_ENTITIES.register(modBus);
    modBus.addListener(AeCapabilityCompat::registerCapabilities);
    modBus.addListener(AeTunnels::addToCreativeTab);
    NeoForge.EVENT_BUS.addListener(AeTunnels::onServerTick);
    NeoForge.EVENT_BUS.addListener(AeDevCommand::onRegisterCommands);
    NeoForge.EVENT_BUS.addListener(AeTunnels::onServerStopping);
  }

  private static void onServerTick(ServerTickEvent.Post event) {
    AeTunnelBlockEntity.tickAll(event.getServer());
  }

  private static void onServerStopping(ServerStoppingEvent event) {
    AeTunnelBlockEntity.clearActive();
  }

  private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
    if (event.getTabKey().location().equals(COMPACT_MACHINES_TAB)) {
      event.accept(AE_TUNNEL_ITEM.get());
    }
  }

  static void registerJadeCommon(IWailaCommonRegistration registration) {
    registration.registerBlockDataProvider(
        TunnelJadePlugin.TunnelData.INSTANCE, AeTunnelBlock.class);
  }

  static void registerJadeClient(IWailaClientRegistration registration) {
    registration.registerBlockComponent(TunnelJadePlugin.TunnelLine.INSTANCE, AeTunnelBlock.class);
  }
}
