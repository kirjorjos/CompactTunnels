package dev.compactmods.compacttunnels.modules.compactmachines;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class ResolutionGuardTests {
  private static final GlobalPos HERE = GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO);
  private static final GlobalPos ELSEWHERE = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, 1));

  @Test
  void reentrantResolutionOfTheSamePositionIsRefused() {
    assertEquals(
        "outer",
        ResolutionGuard.resolve(
            HERE,
            () -> {
              assertNull(ResolutionGuard.resolve(HERE, () -> "inner"));
              return "outer";
            }));

    assertEquals("again", ResolutionGuard.resolve(HERE, () -> "again"));
  }

  @Test
  void nestedResolutionOfAnotherPositionIsAllowed() {
    assertEquals(
        "inner",
        ResolutionGuard.resolve(HERE, () -> ResolutionGuard.resolve(ELSEWHERE, () -> "inner")));
  }
}
