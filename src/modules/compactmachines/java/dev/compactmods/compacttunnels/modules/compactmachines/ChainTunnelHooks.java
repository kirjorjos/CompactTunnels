package dev.compactmods.compacttunnels.modules.compactmachines;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorPackage;
import com.simibubi.create.infrastructure.config.AllConfigs;
import dev.compactmods.machines.machine.block.BoundCompactMachineBlockEntity;
import javax.annotation.Nullable;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class ChainTunnelHooks {
  private ChainTunnelHooks() {}

  @Nullable public static BlockEntity resolve(Level level, BlockPos pos) {
    return ChainTunnelBlockEntity.resolve(level, pos);
  }

  @Nullable public static BlockEntity loadedBlockEntity(Level level, BlockPos pos) {
    final LevelChunk chunk =
        level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
    return chunk == null ? null : chunk.getBlockEntity(pos);
  }

  @Nullable public static net.minecraft.world.level.block.state.BlockState loadedBlockState(
      Level level, BlockPos pos) {
    final LevelChunk chunk =
        level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
    return chunk == null ? null : chunk.getBlockState(pos);
  }

  public static boolean handleClick(PlayerInteractEvent.RightClickBlock event) {
    return ChainTunnelConnectionHandler.handleClick(event, null);
  }

  public static boolean handleClick(
      PlayerInteractEvent.RightClickBlock event, SelectionState selection) {
    return ChainTunnelConnectionHandler.handleClick(event, selection);
  }

  public static final class SelectionState {
    @Nullable public BlockPos firstPos;
    @Nullable public ResourceKey<Level> firstDim;
    @Nullable public BlockPos specialPos;
    @Nullable public ResourceKey<Level> specialDim;
    public boolean changed;

    public void setReal(BlockPos pos, ResourceKey<Level> dim) {
      firstPos = pos;
      firstDim = dim;
      specialPos = null;
      specialDim = null;
      changed = true;
    }

    public void setSpecial(BlockPos pos, ResourceKey<Level> dim) {
      firstPos = null;
      firstDim = null;
      specialPos = pos;
      specialDim = dim;
      changed = true;
    }

    public void clear() {
      firstPos = null;
      firstDim = null;
      specialPos = null;
      specialDim = null;
      changed = true;
    }
  }

  private static final double FACE_INSET = 1.0 / 8.0;

  static Vec3 anchorBehindFace(BlockPos pos, Direction face) {
    final double depth = 0.5 - FACE_INSET;
    return Vec3.atCenterOf(pos)
        .add(face.getStepX() * depth, face.getStepY() * depth, face.getStepZ() * depth);
  }

  static Direction faceToward(BlockPos from, BlockPos toward) {
    final int dx = toward.getX() - from.getX();
    final int dz = toward.getZ() - from.getZ();
    if (dx == 0 && dz == 0) {
      return Direction.NORTH;
    }
    if (Math.abs(dx) >= Math.abs(dz)) {
      return dx > 0 ? Direction.EAST : Direction.WEST;
    }
    return dz > 0 ? Direction.SOUTH : Direction.NORTH;
  }

  @Nullable static Vec3 tunnelAnchor(Level level, BlockPos pos, @Nullable BlockPos from) {
    final net.minecraft.world.level.block.state.BlockState state = loadedBlockState(level, pos);
    if (state == null) {
      return null;
    }
    if (state.getBlock() instanceof ChainTunnelBlock) {
      return from == null ? Vec3.atCenterOf(pos) : anchorBehindFace(pos, faceToward(pos, from));
    }
    if (loadedBlockEntity(level, pos) instanceof BoundCompactMachineBlockEntity) {
      return from == null ? Vec3.atCenterOf(pos) : anchorBehindFace(pos, faceToward(pos, from));
    }
    if (loadedBlockEntity(level, pos) instanceof ChainConveyorBlockEntity) {
      return null;
    }
    for (Direction direction : Direction.values()) {
      final BlockPos neighbour = pos.relative(direction);
      if (loadedBlockEntity(level, neighbour) instanceof BoundCompactMachineBlockEntity) {
        return anchorBehindFace(neighbour, faceToward(neighbour, pos));
      }
    }
    return null;
  }

  @Nullable private static Vec3 ownTunnelAnchor(ChainConveyorBlockEntity be, BlockPos connection) {
    if (be instanceof ChainTunnelBlockEntity) {
      final BlockPos pos = be.getBlockPos();
      return anchorBehindFace(pos, faceToward(pos, pos.offset(connection)));
    }
    if (be instanceof ChainTunnelBlockEntity.ChainTunnelStandIn standIn) {
      final BlockPos machine = standIn.machinePos();
      return anchorBehindFace(machine, faceToward(machine, standIn.getBlockPos()));
    }
    return null;
  }

  public static void adjustConnectionStats(ChainConveyorBlockEntity be) {
    if (be.connectionStats == null || be.connections.isEmpty() || be.getLevel() == null) {
      return;
    }
    for (BlockPos connection : new java.util.ArrayList<>(be.connections)) {
      adjustConnectionStats(be, connection);
    }
  }

  public static void adjustConnectionStats(ChainConveyorBlockEntity be, BlockPos connection) {
    if (be.connectionStats == null || be.getLevel() == null) {
      return;
    }
    final ChainConveyorBlockEntity.ConnectionStats stats = be.connectionStats.get(connection);
    if (stats == null) {
      return;
    }

    final Vec3 ownAnchor = ownTunnelAnchor(be, connection);
    final BlockPos targetPos = be.getBlockPos().offset(connection);
    final Vec3 targetAnchor = tunnelAnchor(be.getLevel(), targetPos, be.getBlockPos());
    if (ownAnchor == null && targetAnchor == null) {
      return;
    }

    final Vec3 start = ownAnchor != null ? ownAnchor : stats.start();
    final Vec3 end = targetAnchor != null ? targetAnchor : stats.end();
    final float length = (float) start.distanceTo(end);
    be.connectionStats.put(
        connection,
        new ChainConveyorBlockEntity.ConnectionStats(
            stats.tangentAngle(), length, start, end));
  }

  @Nullable public static Vec3[] secondStrand(ChainConveyorBlockEntity be, BlockPos connection) {
    if (be instanceof ChainTunnelBlockEntity
        || be instanceof ChainTunnelBlockEntity.ChainTunnelStandIn
        || be.getLevel() == null) {
      return null;
    }
    final Vec3 special =
        tunnelAnchor(be.getLevel(), be.getBlockPos().offset(connection), be.getBlockPos());
    if (special == null) {
      return null;
    }

    final ChainConveyorBlockEntity.ConnectionStats stats =
        be.connectionStats == null ? null : be.connectionStats.get(connection);
    final float direction =
        Mth.RAD_TO_DEG * (float) Mth.atan2(connection.getX(), connection.getZ());
    final float otherAngle =
        stats != null
            ? rimAngleFromTangent(direction, stats.tangentAngle())
            : fallbackRimAngle(direction, be.getSpeed() < 0);
    final Vec3 rim =
        Vec3.atBottomCenterOf(be.getBlockPos())
            .add(VecHelper.rotate(new Vec3(0, 0, 1.25), otherAngle, Axis.Y))
            .add(0, 6 / 16f, 0);
    return new Vec3[] {special, rim};
  }

  static float rimAngleFromTangent(float direction, float tangentAngle) {
    final float offset = Mth.wrapDegrees(tangentAngle - direction);
    return tangentAngle + (offset >= 0f ? -70f : 70f);
  }

  static float fallbackRimAngle(float direction, boolean reversed) {
    return direction + 35f * (reversed ? -1f : 1f);
  }

  public static BlockPos incomingKey(BlockPos connection) {
    return connection.offset(0, 1_000_000, 0);
  }

  public static boolean hasPackageWithNetId(
      Iterable<ChainConveyorPackage> loopingPackages,
      Map<BlockPos, List<ChainConveyorPackage>> travellingPackages,
      int netId) {
    for (ChainConveyorPackage box : loopingPackages) {
      if (box.netId == netId) {
        return true;
      }
    }
    for (List<ChainConveyorPackage> list : travellingPackages.values()) {
      for (ChainConveyorPackage box : list) {
        if (box.netId == netId) {
          return true;
        }
      }
    }
    return false;
  }

  @Nullable
  public static ChainConveyorBlockEntity.ConnectionStats incomingStats(
      ChainConveyorBlockEntity be,
      BlockPos connection,
      @Nullable ChainConveyorBlockEntity.ConnectionStats base) {
    final Vec3[] strand = secondStrand(be, connection);
    if (strand == null) {
      return null;
    }
    final Vec3 start = strand[0];
    final Vec3 end = strand[1];
    final float length = (float) start.distanceTo(end);
    final float direction =
        Mth.RAD_TO_DEG * (float) Mth.atan2(connection.getX(), connection.getZ());
    final float tangentAngle =
        base != null
            ? base.tangentAngle()
            : direction + (be.getSpeed() < 0 ? 35f : -35f);
    return new ChainConveyorBlockEntity.ConnectionStats(tangentAngle, length, start, end);
  }

  public static float guardYaw(
      @Nullable ChainConveyorBlockEntity be, @Nullable BlockPos connection, float fallback) {
    if (be == null || connection == null || be.getLevel() == null) {
      return fallback;
    }
    if (tunnelAnchor(
            be.getLevel(), be.getBlockPos().offset(connection), be.getBlockPos())
        == null) {
      return fallback;
    }
    return Mth.RAD_TO_DEG * (float) Mth.atan2(connection.getX(), connection.getZ());
  }

  public static boolean validateServerPacket(
      ServerPlayer player,
      ChainConveyorBlockEntity source,
      BlockPos targetPos,
      ItemStack chain,
      boolean connect) {
    if (!connect) {
      return true;
    }
    final Level level = source.getLevel();
    if (level == null) {
      return false;
    }
    final BlockPos sourcePos = source.getBlockPos();
    if (sourcePos.equals(targetPos)) {
      return false;
    }

    final boolean involvesTunnel = hasTunnelConnectionEnd(level, sourcePos, targetPos, source);
    if (!involvesTunnel) {
      return true;
    }

    if (!targetPos.closerThan(sourcePos, AllConfigs.server().kinetics.maxChainConveyorLength.get())) {
      return false;
    }
    if (targetPos.closerThan(sourcePos, 2.5)) {
      return false;
    }
    final Vec3 diff = Vec3.atLowerCornerOf(targetPos.subtract(sourcePos));
    final double horizontalDistance = diff.multiply(1, 0, 1).length() - 1.5;
    if (horizontalDistance <= 0) {
      return false;
    }
    if (Math.abs(diff.y) / horizontalDistance > 1) {
      return false;
    }

    final ChainConveyorBlockEntity target = resolveEndpoint(level, targetPos);
    final int maxConnections = AllConfigs.server().kinetics.maxChainConveyorConnections.get();
    if (target != null) {
      if (isTunnelEndpoint(target)) {
        if (!target.connections.isEmpty()) {
          return false;
        }
      } else if (target.connections.size() >= maxConnections) {
        return false;
      }
      if (target.connections.contains(sourcePos.subtract(targetPos))) {
        return false;
      }
    }
    if (isTunnelEndpoint(source)) {
      if (!source.connections.isEmpty()) {
        return false;
      }
    } else if (source.connections.size() >= maxConnections) {
      return false;
    }

    if (!player.isCreative()) {
      final int chainCost = ChainConveyorBlockEntity.getChainCost(targetPos.subtract(sourcePos));
      if (!ChainConveyorBlockEntity.getChainsFromInventory(player, chain, chainCost, true)) {
        return false;
      }
    }
    return true;
  }

  private static boolean hasTunnelConnectionEnd(
      Level level,
      BlockPos sourcePos,
      BlockPos targetPos,
      ChainConveyorBlockEntity source) {
    if (isTunnelEndpoint(source)) {
      return true;
    }
    if (level.getBlockState(sourcePos).getBlock() instanceof ChainTunnelBlock) {
      return true;
    }
    if (level.getBlockState(targetPos).getBlock() instanceof ChainTunnelBlock) {
      return true;
    }
    return TunnelClaims.tunnelForOutside(GlobalPos.of(level.dimension(), targetPos)) != null;
  }

  private static boolean isTunnelEndpoint(ChainConveyorBlockEntity be) {
    return be instanceof ChainTunnelBlockEntity
        || be instanceof ChainTunnelBlockEntity.ChainTunnelStandIn;
  }

  @Nullable private static ChainConveyorBlockEntity resolveEndpoint(Level level, BlockPos pos) {
    final ChainConveyorBlockEntity resolved = ChainTunnelBlockEntity.resolve(level, pos);
    if (resolved != null) {
      return resolved;
    }
    return level.getBlockEntity(pos) instanceof ChainConveyorBlockEntity be ? be : null;
  }
}
