package dev.compactmods.compacttunnels.modules.compactmachines;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.Map;
import javax.annotation.Nullable;

public final class RotationTunnelBridge {
  private RotationTunnelBridge() {}

  public static float extraCapacity(KineticNetwork network) {
    final KineticNetwork remote = remoteNetwork(network);
    return remote == null ? 0 : baseCapacity(remote);
  }

  public static float extraStress(KineticNetwork network) {
    final KineticNetwork remote = remoteNetwork(network);
    return remote == null ? 0 : baseStress(remote);
  }

  @Nullable private static KineticNetwork remoteNetwork(KineticNetwork network) {
    for (RotationTunnelBlockEntity end : RotationTunnelBlockEntity.ACTIVE) {
      if (end.isEnd() || end.getLevel() == null || end.getLevel().isClientSide()) {
        continue;
      }
      final RotationTunnelBlockEntity partner = end.partner();
      if (partner == null) {
        continue;
      }
      final KineticNetwork inside = RotationTunnelBlockEntity.networkOf(end);
      final KineticNetwork outside = RotationTunnelBlockEntity.networkOf(partner);
      if (inside == null || outside == null) {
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

  private static float baseCapacity(KineticNetwork network) {
    float capacity = 0;
    for (Map.Entry<KineticBlockEntity, Float> entry : network.sources.entrySet()) {
      final KineticBlockEntity be = entry.getKey();
      if (be instanceof RotationTunnelBlockEntity || !valid(be)) {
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
      if (be instanceof RotationTunnelBlockEntity || !valid(be)) {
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
    return ChainTunnelHooks.loadedBlockEntity(be.getLevel(), be.getBlockPos()) == be;
  }
}
