package dev.compactmods.compacttunnels.modules.compactmachines;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class ChainTunnelKinetics {
  private ChainTunnelKinetics() {}

  public static void sync(
      ChainTunnelBlockEntity tunnel, ChainTunnelBlockEntity.ChainTunnelStandIn standIn) {
    if (tunnel == null || standIn == null || tunnel.isRemoved() || standIn.isRemoved()) {
      return;
    }
    final Level tunnelLevel = tunnel.getLevel();
    final Level machineLevel = standIn.getLevel();
    if (!(tunnelLevel instanceof ServerLevel) || !(machineLevel instanceof ServerLevel)) {
      return;
    }
    if (!tunnelLevel.isLoaded(tunnel.getBlockPos())
        || !machineLevel.isLoaded(standIn.getBlockPos())) {
      return;
    }

    final boolean localExternal = hasExternalSource(tunnel);
    final boolean remoteExternal = hasExternalSource(standIn);
    final float insideSpeed = tunnel.getTheoreticalSpeed();
    final float outsideSpeed = standIn.getTheoreticalSpeed();
    if (remoteExternal && !localExternal) {
      standIn.clearTunnelSlave();
      tunnel.setTunnelSlaveSpeed(outsideSpeed);
    } else if (localExternal && !remoteExternal) {
      tunnel.clearTunnelSlave();
      standIn.setTunnelSlaveSpeed(insideSpeed);
    } else {
      tunnel.clearTunnelSlave();
      standIn.clearTunnelSlave();
    }

    if (((ServerLevel) tunnelLevel).getGameTime() % 5 == 0) {
      final KineticNetwork inside = networkOf(tunnel);
      if (inside != null) {
        inside.updateNetwork();
      }
      final KineticNetwork outside = networkOf(standIn);
      if (outside != null) {
        outside.updateNetwork();
      }
    }
  }

  private static boolean hasExternalSource(ChainTunnelKineticEndpoint be) {
    if (!be.hasNetwork()) {
      return false;
    }
    final KineticNetwork net = be.getOrCreateNetwork();
    if (net == null) {
      return false;
    }
    for (KineticBlockEntity source : net.sources.keySet()) {
      if (source instanceof ChainTunnelKineticEndpoint
          || source instanceof RotationTunnelBlockEntity) {
        continue;
      }
      if (!valid(source)) {
        continue;
      }
      if (source.getGeneratedSpeed() != 0f) {
        return true;
      }
    }
    return false;
  }

  public static float extraCapacity(KineticNetwork network) {
    final KineticNetwork remote = remoteNetwork(network);
    return remote == null ? 0f : baseCapacity(remote);
  }

  public static float extraStress(KineticNetwork network) {
    final KineticNetwork remote = remoteNetwork(network);
    return remote == null ? 0f : baseStress(remote);
  }

  @Nullable private static KineticNetwork remoteNetwork(KineticNetwork network) {
    for (ChainTunnelBlockEntity.ChainTunnelStandIn standIn :
        ChainTunnelBlockEntity.standIns()) {
      if (standIn.isRemoved()) {
        continue;
      }
      final ChainTunnelBlockEntity owner = standIn.owner();
      if (owner == null || owner.isRemoved()) {
        continue;
      }
      if (!(owner.getLevel() instanceof ServerLevel)
          || !(standIn.getLevel() instanceof ServerLevel)) {
        continue;
      }
      final KineticNetwork inside = networkOf(owner);
      final KineticNetwork outside = networkOf(standIn);
      if (inside == null || outside == null || inside == outside) {
        continue;
      }
      if (inside == network) {
        return outside;
      }
      if (outside == network) {
        return inside;
      }
    }
    return null;
  }

  @Nullable private static KineticNetwork networkOf(ChainTunnelKineticEndpoint be) {
    if (be == null || !be.hasNetwork() || be.getLevel() == null) {
      return null;
    }
    return be.getOrCreateNetwork();
  }

  private static float baseCapacity(KineticNetwork network) {
    float capacity = 0;
    for (Map.Entry<KineticBlockEntity, Float> entry : network.sources.entrySet()) {
      final KineticBlockEntity be = entry.getKey();
      if (be instanceof ChainTunnelKineticEndpoint || !valid(be)) {
        continue;
      }
      capacity += entry.getValue() * Math.abs(be.getGeneratedSpeed());
    }
    return capacity;
  }

  private static float baseStress(KineticNetwork network) {
    float stress = 0;
    for (Map.Entry<KineticBlockEntity, Float> entry : network.members.entrySet()) {
      final KineticBlockEntity be = entry.getKey();
      if (be instanceof ChainTunnelKineticEndpoint || !valid(be)) {
        continue;
      }
      stress += entry.getValue() * Math.abs(be.getTheoreticalSpeed());
    }
    return stress;
  }

  private static boolean valid(KineticBlockEntity be) {
    if (be == null || be.getLevel() == null) {
      return false;
    }
    if (be instanceof ChainTunnelKineticEndpoint) {
      return !be.isRemoved();
    }
    final BlockEntity current =
        ChainTunnelHooks.loadedBlockEntity(be.getLevel(), be.getBlockPos());
    return current == be;
  }
}
