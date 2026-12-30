package dev.compactmods.compacttunnels.modules.compactmachines;

import dev.compactmods.compacttunnels.common.TunnelConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

final class CreateTunnels {
  private static final ResourceLocation COMPACT_MACHINES_TAB =
      ResourceLocation.fromNamespaceAndPath(CompactMachinesModule.MOD_ID, "main");

  private static final DeferredRegister.Blocks BLOCKS =
      DeferredRegister.createBlocks(TunnelConstants.MOD_ID);
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems(TunnelConstants.MOD_ID);
  private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
      DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, TunnelConstants.MOD_ID);

  static final DeferredBlock<ChainTunnelBlock> CHAIN_TUNNEL =
      BLOCKS.register(
          "chain_tunnel", () -> new ChainTunnelBlock(TunnelBase.tunnelProperties()));

  static final DeferredItem<ChainTunnelItem> CHAIN_TUNNEL_ITEM =
      ITEMS.register(
          "chain_tunnel", () -> new ChainTunnelItem(CHAIN_TUNNEL.get(), new Item.Properties()));

  static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChainTunnelBlockEntity>>
      CHAIN_TUNNEL_ENTITY =
          BLOCK_ENTITIES.register(
              "chain_tunnel",
              () ->
                  BlockEntityType.Builder.of(ChainTunnelBlockEntity::new, CHAIN_TUNNEL.get())
                      .build(null));

  static final DeferredBlock<RotationTunnelBlock> ROTATION_TUNNEL =
      BLOCKS.register(
          "rotation_tunnel", () -> new RotationTunnelBlock(TunnelBase.tunnelProperties()));

  static final DeferredItem<RotationTunnelItem> ROTATION_TUNNEL_ITEM =
      ITEMS.register(
          "rotation_tunnel",
          () -> new RotationTunnelItem(ROTATION_TUNNEL.get(), new Item.Properties()));

  static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RotationTunnelBlockEntity>>
      ROTATION_TUNNEL_ENTITY =
          BLOCK_ENTITIES.register(
              "rotation_tunnel",
              () ->
                  BlockEntityType.Builder.of(RotationTunnelBlockEntity::new, ROTATION_TUNNEL.get())
                      .build(null));

  private CreateTunnels() {}

  static void register(IEventBus modBus) {
    BLOCKS.register(modBus);
    ITEMS.register(modBus);
    BLOCK_ENTITIES.register(modBus);
    modBus.addListener(CreateTunnels::addToCreativeTab);
    NeoForge.EVENT_BUS.addListener(CreateTunnels::onServerStopping);
    NeoForge.EVENT_BUS.addListener(CreateTunnels::onRightClick);
    NeoForge.EVENT_BUS.addListener(CreateTunnels::onServerTick);
  }

  private static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
    if (!event.getLevel().isClientSide()) {
      ChainTunnelConnectionHandler.handleClick(event);
    }
  }

  private static void onServerStopping(ServerStoppingEvent event) {
    ChainTunnelBlockEntity.clearRegistry();
    RotationTunnelBlockEntity.clearRegistry();
  }

  private static void onServerTick(ServerTickEvent.Post event) {
    ChainTunnelBlockEntity.tickStandIns(event.getServer());
  }

  private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
    if (event.getTabKey().location().equals(COMPACT_MACHINES_TAB)) {
      event.accept(CHAIN_TUNNEL_ITEM.get());
      event.accept(ROTATION_TUNNEL_ITEM.get());
    }
  }
}
