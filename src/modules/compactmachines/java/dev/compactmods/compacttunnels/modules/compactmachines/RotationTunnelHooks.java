package dev.compactmods.compacttunnels.modules.compactmachines;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class RotationTunnelHooks {
  private RotationTunnelHooks() {}

  @Nullable public static BlockState stateFor(Level level, BlockPos pos, BlockPos fromPos) {
    final RotationTunnelBlockEntity end =
        RotationTunnelBlockEntity.virtualEnd(level, pos, sideBetween(pos, fromPos));
    return end != null ? end.getBlockState() : null;
  }

  @Nullable public static BlockEntity blockEntityFor(Level level, BlockPos pos, BlockPos fromPos) {
    return RotationTunnelBlockEntity.virtualEnd(level, pos, sideBetween(pos, fromPos));
  }

  @Nullable private static Direction sideBetween(BlockPos pos, BlockPos fromPos) {
    final int dx = fromPos.getX() - pos.getX();
    final int dy = fromPos.getY() - pos.getY();
    final int dz = fromPos.getZ() - pos.getZ();
    if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != 1) {
      return null;
    }
    return Direction.getNearest(dx, dy, dz);
  }
}
