package dev.compactmods.compacttunnels.modules.compactmachines;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

final class AeTunnelPolicyTests {
  @Test
  void roomNodeIsExposedOnlyOnTheInwardFace() {
    for (Direction facing : Direction.values()) {
      final Direction inward = AeTunnelPolicy.roomExposedSide(facing);
      assertEquals(facing.getOpposite(), inward);

      for (Direction query : Direction.values()) {
        assertEquals(
            query == inward, AeTunnelPolicy.roomHostMatches(facing, query), "query " + query);
      }
    }
  }

  @Test
  void outsideNodeIsExposedOnlyOnTheClaimedSide() {
    for (Direction side : Direction.values()) {
      assertEquals(side, AeTunnelPolicy.outsideExposedSide(side));

      for (Direction query : Direction.values()) {
        assertEquals(
            query == side, AeTunnelPolicy.outsideHostMatches(side, query), "query " + query);
        assertFalse(AeTunnelPolicy.outsideHostMatches(side, null));
      }
    }

    assertFalse(AeTunnelPolicy.outsideHostMatches(null, Direction.NORTH));
  }

  @Test
  void outsideBlockIsAdjacentToMachineOnClaimedSide() {
    final BlockPos machine = new BlockPos(10, 64, -3);
    assertEquals(machine.north(), AeTunnelPolicy.outsideBlock(machine, Direction.NORTH));
    assertEquals(machine.south(), AeTunnelPolicy.outsideBlock(machine, Direction.SOUTH));
    assertEquals(machine.east(), AeTunnelPolicy.outsideBlock(machine, Direction.EAST));
    assertEquals(machine.west(), AeTunnelPolicy.outsideBlock(machine, Direction.WEST));
    assertEquals(machine.above(), AeTunnelPolicy.outsideBlock(machine, Direction.UP));
    assertEquals(machine.below(), AeTunnelPolicy.outsideBlock(machine, Direction.DOWN));
  }
}
