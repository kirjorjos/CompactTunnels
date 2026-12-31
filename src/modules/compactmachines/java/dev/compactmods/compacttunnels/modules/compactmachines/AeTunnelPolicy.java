package dev.compactmods.compacttunnels.modules.compactmachines;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class AeTunnelPolicy {
  private AeTunnelPolicy() {}

  static Direction roomExposedSide(Direction farSide) {
    return farSide.getOpposite();
  }

  static Direction outsideExposedSide(Direction side) {
    return side;
  }

  static boolean roomHostMatches(Direction farSide, Direction queriedDirection) {
    return farSide != null && queriedDirection == roomExposedSide(farSide);
  }

  static boolean outsideHostMatches(Direction side, Direction queriedDirection) {
    return side != null && queriedDirection == outsideExposedSide(side);
  }

  static BlockPos outsideBlock(BlockPos machinePos, Direction side) {
    return machinePos.relative(side);
  }
}
