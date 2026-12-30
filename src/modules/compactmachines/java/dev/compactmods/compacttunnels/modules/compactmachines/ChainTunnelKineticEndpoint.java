package dev.compactmods.compacttunnels.modules.compactmachines;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

abstract class ChainTunnelKineticEndpoint extends ChainConveyorBlockEntity
    implements IChainConveyorEndpoint {
  private static final AtomicLong VIRTUAL_NETWORK_IDS = new AtomicLong(2_000_000_000_000L);

  private final long slaveNetworkId;
  private boolean slave;
  private float generatedSpeed;

  ChainTunnelKineticEndpoint(
      BlockEntityType<?> type, BlockPos pos, BlockState state, boolean virtual) {
    super(type, pos, state);
    this.slaveNetworkId = virtual ? VIRTUAL_NETWORK_IDS.incrementAndGet() : pos.asLong();
  }

  @Override
  public float getGeneratedSpeed() {
    return slave ? generatedSpeed : 0f;
  }

  boolean isTunnelSlave() {
    return slave;
  }

  void setTunnelSlaveSpeed(float speed) {
    if (slave
        && generatedSpeed == speed
        && speed != 0f
        && getTheoreticalSpeed() == speed
        && hasNetwork()) {
      return;
    }
    final float previous = generatedSpeed;
    if (!slave) {
      source = null;
    }
    generatedSpeed = speed;
    slave = speed != 0f;
    updateTunnelGeneratedRotation(previous);
  }

  void clearTunnelSlave() {
    if (!slave && generatedSpeed == 0f) {
      return;
    }
    final float previous = generatedSpeed;
    generatedSpeed = 0f;
    slave = false;
    updateTunnelGeneratedRotation(previous);
  }

  private void updateTunnelGeneratedRotation(float previous) {
    if (level == null || level.isClientSide) {
      return;
    }
    final float speed = generatedSpeed;
    if (previous != speed || getTheoreticalSpeed() != speed || !hasNetwork()) {
      applyNewSpeed(previous, speed);
    }
    if (hasNetwork() && speed != 0f) {
      final KineticNetwork net = getOrCreateNetwork();
      if (net != null) {
        net.updateStressFor(this, calculateStressApplied());
        net.updateStress();
        net.updateCapacity();
      }
    }
    onSpeedChanged(previous);
    sendData();
  }

  private void applyNewSpeed(float previous, float speed) {
    if (speed == 0f) {
      dropSourceEntry();
      if (hasSource()) {
        return;
      }
      detachKinetics();
      setSpeed(0f);
      setNetwork(null);
      return;
    }

    if (previous == 0f) {
      setSpeed(speed);
      setNetwork(slaveNetworkId);
      attachKinetics();
      return;
    }

    if (hasSource()) {
      if (Math.abs(previous) >= Math.abs(speed)) {
        if (Math.signum(previous) != Math.signum(speed)) {
          level.destroyBlock(worldPosition, true);
        }
        return;
      }
      detachKinetics();
      setSpeed(speed);
      source = null;
      setNetwork(slaveNetworkId);
      attachKinetics();
      return;
    }

    detachKinetics();
    setSpeed(speed);
    attachKinetics();
  }

  private void dropSourceEntry() {
    if (!hasNetwork()) {
      return;
    }
    final KineticNetwork net = getOrCreateNetwork();
    if (net != null && net.sources.remove(this) != null) {
      net.updateCapacity();
    }
  }
}
