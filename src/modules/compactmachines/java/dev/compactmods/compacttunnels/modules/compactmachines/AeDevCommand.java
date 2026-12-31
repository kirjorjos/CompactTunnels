package dev.compactmods.compacttunnels.modules.compactmachines;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.compactmods.compacttunnels.common.TunnelConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

final class AeDevCommand {
  private static final String DEV_WORLD_PREFIX = "dev";

  private AeDevCommand() {}

  @SubscribeEvent
  public static void onRegisterCommands(RegisterCommandsEvent event) {
    if (FMLEnvironment.production) {
      return;
    }

    final RequiredArgumentBuilder<CommandSourceStack, Integer> zArg =
        Commands.argument("z", IntegerArgumentType.integer())
            .then(
                Commands.literal("used")
                    .executes(ctx -> report(ctx.getSource(), ctx, Stat.USED)))
            .then(
                Commands.literal("max")
                    .executes(ctx -> report(ctx.getSource(), ctx, Stat.MAX)))
            .then(
                Commands.literal("powered")
                    .executes(ctx -> report(ctx.getSource(), ctx, Stat.POWERED)));
    final var yArg = Commands.argument("y", IntegerArgumentType.integer()).then(zArg);
    final var xArg = Commands.argument("x", IntegerArgumentType.integer()).then(yArg);
    final var dimArg =
        Commands.argument("dimension", ResourceLocationArgument.id()).then(xArg);
    final LiteralArgumentBuilder<CommandSourceStack> stats =
        Commands.literal("aestats").then(dimArg);

    event
        .getDispatcher()
        .register(
            Commands.literal(TunnelConstants.MOD_ID)
                .then(
                    Commands.literal("dev")
                        .requires(
                            source ->
                                source.hasPermission(Commands.LEVEL_GAMEMASTERS)
                                    && isDevWorld(source))
                        .then(stats)));
  }

  private static int report(
      CommandSourceStack source, CommandContext<CommandSourceStack> ctx, Stat stat) {
    final ResourceLocation dimensionId = ResourceLocationArgument.getId(ctx, "dimension");
    final ServerLevel level =
        source.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimensionId));
    if (level == null) {
      source.sendFailure(Component.literal("Unknown dimension: " + dimensionId));
      return -1;
    }

    final BlockPos pos =
        new BlockPos(
            IntegerArgumentType.getInteger(ctx, "x"),
            IntegerArgumentType.getInteger(ctx, "y"),
            IntegerArgumentType.getInteger(ctx, "z"));
    final IGridNode node = nodeAt(level, pos);
    if (node == null) {
      return -2;
    }

    final IGrid grid = node.getGrid();
    if (grid == null) {
      return -3;
    }
    return switch (stat) {
      case USED -> node.getUsedChannels();
      case MAX -> node.getMaxChannels();
      case POWERED -> grid.getEnergyService().isNetworkPowered() ? 1 : 0;
    };
  }

  private static IGridNode nodeAt(ServerLevel level, BlockPos pos) {
    final BlockEntity blockEntity = level.getBlockEntity(pos);
    if (blockEntity instanceof AeTunnelBlockEntity tunnel) {
      final Direction roomSide = AeTunnelPolicy.roomExposedSide(tunnel.farSide());
      final IGridNode roomNode = tunnel.getGridNode(roomSide);
      return roomNode != null ? roomNode : tunnel.outsideNode(tunnel.side());
    }

    IInWorldGridNodeHost host =
        blockEntity instanceof IInWorldGridNodeHost direct
            ? direct
            : GridHelper.getNodeHost(level, pos);
    if (host == null) {
      return null;
    }
    IGridNode node = host.getGridNode(null);
    if (node != null) {
      return node;
    }
    for (Direction dir : Direction.values()) {
      node = host.getGridNode(dir);
      if (node != null) {
        return node;
      }
    }
    return null;
  }

  private enum Stat {
    USED,
    MAX,
    POWERED
  }

  private static boolean isDevWorld(CommandSourceStack source) {
    return source.getServer().getWorldData().getLevelName().startsWith(DEV_WORLD_PREFIX);
  }
}
