package dev.compactmods.compacttunnels.modules.compactmachines;

import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.util.AECableType;
import dev.compactmods.machines.machine.block.BoundCompactMachineBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

final class AeMachineNodeHost implements IInWorldGridNodeHost {
  private final BoundCompactMachineBlockEntity machine;

  AeMachineNodeHost(BoundCompactMachineBlockEntity machine) {
    this.machine = machine;
  }

  @Nullable private AeTunnelBlockEntity tunnel(Direction dir) {
    if (dir == null || !(machine.getLevel() instanceof ServerLevel machineLevel)) {
      return null;
    }

    final String roomCode = machine.connectedRoom();
    if (roomCode == null) {
      return null;
    }

    final GlobalPos tunnelPos = TunnelClaims.tunnelFor(roomCode, dir);
    if (tunnelPos == null) {
      return null;
    }

    final ServerLevel tunnelLevel = machineLevel.getServer().getLevel(tunnelPos.dimension());
    if (tunnelLevel == null || !tunnelLevel.isLoaded(tunnelPos.pos())) {
      return null;
    }

    final BlockState tunnelState = tunnelLevel.getBlockState(tunnelPos.pos());
    if (!(tunnelState.getBlock() instanceof AeTunnelBlock)) {
      return null;
    }

    if (!(tunnelLevel.getBlockEntity(tunnelPos.pos()) instanceof AeTunnelBlockEntity tunnel)) {
      return null;
    }

    final BlockPos machinePos = machine.getBlockPos();
    return tunnel.matchesOutside(machineLevel, machinePos, dir) ? tunnel : null;
  }

  @Nullable
  @Override
  public IGridNode getGridNode(Direction dir) {
    final AeTunnelBlockEntity tunnel = tunnel(dir);
    return tunnel == null ? null : tunnel.outsideNode(dir);
  }

  @Override
  public AECableType getCableConnectionType(Direction dir) {
    return tunnel(dir) == null ? AECableType.NONE : AECableType.DENSE_SMART;
  }
}
