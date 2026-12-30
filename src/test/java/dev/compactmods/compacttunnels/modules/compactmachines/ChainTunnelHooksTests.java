package dev.compactmods.compacttunnels.modules.compactmachines;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorPackage;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ChainTunnelHooksTests {
  @Test
  void anchorsSitAnEighthBehindTheFaceTowardTheConnection() {
    final BlockPos pos = new BlockPos(0, 64, 0);

    assertVec(new Vec3(0.5, 64.5, 0.125), ChainTunnelHooks.anchorBehindFace(pos, Direction.NORTH));
    assertVec(new Vec3(0.5, 64.5, 0.875), ChainTunnelHooks.anchorBehindFace(pos, Direction.SOUTH));
    assertVec(new Vec3(0.875, 64.5, 0.5), ChainTunnelHooks.anchorBehindFace(pos, Direction.EAST));
    assertVec(new Vec3(0.125, 64.5, 0.5), ChainTunnelHooks.anchorBehindFace(pos, Direction.WEST));
  }

  @Test
  void facesPointAlongTheDominantHorizontalAxis() {
    final BlockPos pos = new BlockPos(0, 64, 0);

    assertEquals(Direction.NORTH, ChainTunnelHooks.faceToward(pos, new BlockPos(0, 64, -6)));
    assertEquals(Direction.SOUTH, ChainTunnelHooks.faceToward(pos, new BlockPos(0, 64, 6)));
    assertEquals(Direction.EAST, ChainTunnelHooks.faceToward(pos, new BlockPos(3, 64, -1)));
    assertEquals(Direction.WEST, ChainTunnelHooks.faceToward(pos, new BlockPos(-4, 64, 1)));
  }

  @Test
  void secondStrandRimFollowsTheStatsTangentRatherThanAStaleReversedFlag() {
    final float direction = 180f;

    assertEquals(
        215f, ChainTunnelHooks.rimAngleFromTangent(direction, direction - 35f), 0.001f);
    assertEquals(
        145f, ChainTunnelHooks.rimAngleFromTangent(direction, direction + 35f), 0.001f);
    assertEquals(215f, ChainTunnelHooks.fallbackRimAngle(direction, false), 0.001f);
    assertEquals(145f, ChainTunnelHooks.fallbackRimAngle(direction, true), 0.001f);
  }

  @Test
  void incomingMirrorKeyDoesNotCollideWithRealConnectionKeys() {
    final BlockPos connection = new BlockPos(0, 2, 3);
    final BlockPos key = ChainTunnelHooks.incomingKey(connection);

    assertEquals(connection.getX(), key.getX());
    assertEquals(connection.getZ(), key.getZ());
    assertEquals(connection.getY() + 1_000_000, key.getY());
  }

  @Test
  void incomingMirrorDedupFindsPackagesAlreadyOnTheConveyor() {
    final ChainConveyorPackage looping =
        new ChainConveyorPackage(0f, new ItemStack(Items.STONE), 7);
    final ChainConveyorPackage travelling =
        new ChainConveyorPackage(0f, new ItemStack(Items.STONE), 9);
    final Map<BlockPos, List<ChainConveyorPackage>> travellingMap =
        Map.of(BlockPos.ZERO, List.of(travelling));

    assertTrue(ChainTunnelHooks.hasPackageWithNetId(List.of(looping), Map.of(), 7));
    assertTrue(
        ChainTunnelHooks.hasPackageWithNetId(List.of(looping), travellingMap, 9));
    assertFalse(
        ChainTunnelHooks.hasPackageWithNetId(List.of(looping), travellingMap, 11));
  }

  private static void assertVec(Vec3 expected, Vec3 actual) {
    assertEquals(expected.x, actual.x, 1e-9);
    assertEquals(expected.y, actual.y, 1e-9);
    assertEquals(expected.z, actual.z, 1e-9);
  }
}
