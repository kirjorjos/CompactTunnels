package dev.compactmods.compacttunnels.modules.compactmachines;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class TunnelClaimsTests {
  private static GlobalPos pos(int x, int y, int z) {
    return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, y, z));
  }

  @Test
  void firstFreeStartsAtTheRequestedSideAndDefaultsToNorth() {
    assertEquals(Direction.NORTH, TunnelClaims.firstFree(null, "unit-first-free"));
    assertEquals(
        Direction.WEST, TunnelClaims.firstFree(null, "unit-first-free", Direction.WEST));
  }

  @Test
  void cyclingASingleTunnelVisitsEverySideInBothDirections() {
    final String room = "unit-cycle-single";
    final GlobalPos tunnel = pos(100, 64, 100);
    TunnelClaims.claim(room, Direction.NORTH, tunnel);

    Direction current = Direction.NORTH;
    for (Direction expected :
        List.of(
            Direction.EAST,
            Direction.SOUTH,
            Direction.WEST,
            Direction.UP,
            Direction.DOWN,
            Direction.NORTH)) {
      current = TunnelClaims.cycle(null, room, tunnel, current, true);
      assertEquals(expected, current);
      assertEquals(tunnel, TunnelClaims.tunnelFor(room, current));
    }

    for (Direction expected :
        List.of(
            Direction.DOWN,
            Direction.UP,
            Direction.WEST,
            Direction.SOUTH,
            Direction.EAST,
            Direction.NORTH)) {
      current = TunnelClaims.cycle(null, room, tunnel, current, false);
      assertEquals(expected, current);
      assertEquals(tunnel, TunnelClaims.tunnelFor(room, current));
    }

    TunnelClaims.release(tunnel);
    assertNull(TunnelClaims.tunnelFor(room, Direction.NORTH));
  }

  @Test
  void claimIfFreeDoesNotTakeAnAlreadyClaimedSide() {
    final String room = "unit-claim-if-free";
    final GlobalPos first = pos(101, 64, 100);
    final GlobalPos second = pos(102, 64, 100);

    TunnelClaims.claim(room, Direction.EAST, first);
    TunnelClaims.claimIfFree(room, Direction.EAST, second);
    assertEquals(first, TunnelClaims.tunnelFor(room, Direction.EAST));

    TunnelClaims.release(first);
    TunnelClaims.release(second);
    assertNull(TunnelClaims.tunnelFor(room, Direction.EAST));
  }

  @Test
  void releasingATunnelClearsItsClaimAndOutsideBinding() {
    final String room = "unit-release-binding";
    final GlobalPos tunnel = pos(103, 64, 100);
    final GlobalPos outside = pos(104, 64, 100);

    TunnelClaims.claim(room, Direction.UP, tunnel);
    TunnelClaims.bindOutside(outside, tunnel);
    assertEquals(tunnel, TunnelClaims.tunnelFor(room, Direction.UP));
    assertEquals(tunnel, TunnelClaims.tunnelForOutside(outside));

    TunnelClaims.release(tunnel);
    assertNull(TunnelClaims.tunnelFor(room, Direction.UP));
    assertNull(TunnelClaims.tunnelForOutside(outside));
  }
}
