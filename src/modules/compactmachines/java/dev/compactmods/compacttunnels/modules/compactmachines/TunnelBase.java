package dev.compactmods.compacttunnels.modules.compactmachines;

import dev.compactmods.machines.api.room.RoomInstance;
import dev.compactmods.machines.room.Rooms;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;

public interface TunnelBase {
  DirectionProperty FACING = BlockStateProperties.FACING;
  DirectionProperty SIDE = DirectionProperty.create("side");
  DirectionProperty HORIZONTAL_SIDE =
      DirectionProperty.create(
          "side",
          Direction.NORTH,
          Direction.EAST,
          Direction.SOUTH,
          Direction.WEST);

  default DirectionProperty sideProperty() {
    return SIDE;
  }

  static DirectionProperty sideProperty(BlockState state) {
    return state.getBlock() instanceof TunnelBase tunnel ? tunnel.sideProperty() : SIDE;
  }

  static Direction side(BlockState state) {
    return state.getValue(sideProperty(state));
  }

  static Properties tunnelProperties() {
    return Properties.of()
        .mapColor(MapColor.STONE)
        .sound(SoundType.METAL)
        .strength(2.0F)
        .lightLevel(state -> 15);
  }

  static BlockState defaultTunnelState(Block block) {
    final DirectionProperty side = block instanceof TunnelBase tunnel ? tunnel.sideProperty() : SIDE;
    return block.defaultBlockState().setValue(FACING, Direction.NORTH).setValue(side, Direction.NORTH);
  }

  static BlockState stateForPlacement(Block block, BlockPlaceContext context) {
    final Direction clicked = context.getClickedFace().getOpposite();
    final BlockState fallback = defaultTunnelState(block).setValue(FACING, clicked);

    if (!(context.getLevel() instanceof ServerLevel level)) {
      return fallback;
    }

    final BlockPos pos = context.getClickedPos();
    final Direction facing = RoomMachineIndex.wallFacing(level, pos, clicked);
    if (facing == null) {
      return fallback;
    }

    final BlockState state = wallState(block, level, pos, facing, context.getItemInHand());
    if (state == null) {
      if (context.getPlayer() instanceof ServerPlayer player) {
        refuse(player, level, pos);
      }
      return null;
    }

    return state;
  }

  @Nullable
  static BlockState wallState(
      Block block, ServerLevel level, BlockPos pos, Direction facing, ItemStack stack) {
    final BlockState state = block.defaultBlockState().setValue(FACING, facing);

    final String roomCode = RoomMachineIndex.roomCodeAt(level, pos, facing);
    if (roomCode == null) {
      return state;
    }

    final Direction carried = stack.get(CompactMachinesTunnels.TUNNEL_SIDE.get());
    final Direction side = TunnelClaims.firstFree(level.getServer(), roomCode, carried, block);
    if (side == null) {
      return null;
    }

    final DirectionProperty sideProperty =
        block instanceof TunnelBase tunnel ? tunnel.sideProperty() : SIDE;
    return state.setValue(sideProperty, side);
  }

  @Nullable
  default BlockState wallState(
      ServerLevel level, BlockPos pos, Direction facing, ItemStack stack) {
    return TunnelBase.wallState((Block) this, level, pos, facing, stack);
  }

  static void copySide(ItemStack picked, BlockState state, LevelReader level) {
    if (level.isClientSide() && TunnelSideCopy.held()) {
      picked.set(CompactMachinesTunnels.TUNNEL_SIDE.get(), side(state));
    }
  }

  static void refuse(ServerPlayer player, ServerLevel level, BlockPos pos) {
    player.displayClientMessage(
        Component.translatableWithFallback(
            "compacttunnels.tunnel.no_free_sides",
            "All six sides of this machine already have a tunnel"),
        true);

    player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
  }

  static void restoreShellWall(ServerLevel level, BlockPos pos, Direction facing) {
    if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir()) {
      return;
    }

    final RoomInstance room = RoomMachineIndex.roomAt(level, pos);
    if (room == null
        || !RoomMachineIndex.onWall(room, pos, facing)
        || !RoomMachineIndex.inShell(room, pos)) {
      return;
    }

    level.setBlock(pos, Rooms.Blocks.SOLID_WALL.get().defaultBlockState(), Block.UPDATE_ALL);
  }

  static void scheduleWallRestore(ServerLevel level, BlockPos pos, Direction facing) {
    level
        .getServer()
        .tell(
            new TickTask(
                level.getServer().getTickCount() + 1,
                () -> restoreShellWall(level, pos, facing)));
  }

  static void invalidate(Level level, BlockPos pos) {
    if (level instanceof ServerLevel serverLevel) {
      serverLevel.invalidateCapabilities(pos);
    }
  }

  static void invalidateMachine(ServerLevel level, @Nullable GlobalPos machine) {
    if (machine == null) {
      return;
    }

    final ServerLevel machineLevel = level.getServer().getLevel(machine.dimension());
    if (machineLevel != null && machineLevel.isLoaded(machine.pos())) {
      machineLevel.invalidateCapabilities(machine.pos());
      machineLevel.updateNeighborsAt(
          machine.pos(), machineLevel.getBlockState(machine.pos()).getBlock());
    }
  }

  default boolean isTunnelVirtual(BlockState state) {
    return false;
  }

  default void onTunnelPlaced(
      ServerLevel level, BlockPos pos, BlockState state, @Nullable LivingEntity placer) {
    if (isTunnelVirtual(state)) {
      return;
    }

    final String roomCode = RoomMachineIndex.roomCodeAt(level, pos, state.getValue(FACING));
    if (roomCode == null) {
      return;
    }

    final Direction side = side(state);
    TunnelClaims.claim(roomCode, side, GlobalPos.of(level.dimension(), pos));
    invalidateMachine(level, RoomMachineIndex.findMachine(level.getServer(), roomCode));
    afterTunnelPlaced(level, pos, state);

    if (placer instanceof ServerPlayer player) {
      Tell.placed(level, player, side, roomCode, state.getBlock());
    }
  }

  default void afterTunnelPlaced(ServerLevel level, BlockPos pos, BlockState state) {}

  default void onTunnelRemoved(ServerLevel level, BlockPos pos, BlockState state) {
    final Direction facing = state.getValue(FACING);

    invalidate(level, pos);
    TunnelClaims.release(GlobalPos.of(level.dimension(), pos));
    invalidateMachine(level, RoomMachineIndex.machineAt(level, pos, facing));
    beforeTunnelRemoved(level, pos, state);
    scheduleWallRestore(level, pos, facing);
  }

  default void beforeTunnelRemoved(ServerLevel level, BlockPos pos, BlockState state) {}

  default void onTunnelNeighborChanged(BlockState state, Level level, BlockPos pos) {
    invalidate(level, pos);

    if (level instanceof ServerLevel serverLevel) {
      invalidateMachine(
          serverLevel, RoomMachineIndex.machineAt(serverLevel, pos, state.getValue(FACING)));
    }
  }

  default void onTunnelSideChanged(
      ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState) {}
}
