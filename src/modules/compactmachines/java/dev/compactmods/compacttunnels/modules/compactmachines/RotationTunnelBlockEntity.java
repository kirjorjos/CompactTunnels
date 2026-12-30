package dev.compactmods.compacttunnels.modules.compactmachines;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.gearbox.GearboxBlockEntity;
import dev.compactmods.machines.machine.block.BoundCompactMachineBlockEntity;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class RotationTunnelBlockEntity extends GearboxBlockEntity
    implements ClaimableTunnel, IKineticBlockEntity {
  static final Set<RotationTunnelBlockEntity> ACTIVE =
      Collections.newSetFromMap(new ConcurrentHashMap<>());

  private static final Map<EndKey, RotationTunnelBlockEntity> VIRTUAL_ENDS =
      new ConcurrentHashMap<>();
  private static final AtomicLong VIRTUAL_NETWORK_IDS = new AtomicLong(1_000_000_000_000L);

  private record EndKey(GlobalPos machine, Direction side) {}

  @Nullable private GlobalPos owner;
  @Nullable private GlobalPos endPos;
  @Nullable private Direction endSide;
  @Nullable private Direction sourceFacingOverride;
  private float generatedSpeed;
  private boolean slave;

  public RotationTunnelBlockEntity(BlockPos pos, BlockState state) {
    super(CreateTunnels.ROTATION_TUNNEL_ENTITY.get(), pos, state);
  }

  static void clearRegistry() {
    VIRTUAL_ENDS.clear();
    ACTIVE.clear();
  }

  @Nullable public static RotationTunnelBlockEntity virtualEnd(
      Level level, BlockPos pos, @Nullable Direction side) {
    if (level == null || side == null || level.isClientSide() || !level.isLoaded(pos)) {
      return null;
    }
    final EndKey key = new EndKey(GlobalPos.of(level.dimension(), pos), side);
    final RotationTunnelBlockEntity end = VIRTUAL_ENDS.get(key);
    if (end == null) {
      return null;
    }
    if (end.level != level || end.isRemoved()) {
      VIRTUAL_ENDS.remove(key, end);
      return null;
    }
    if (!(level.getBlockEntity(pos) instanceof BoundCompactMachineBlockEntity)) {
      return null;
    }
    return end;
  }

  @Override
  public Direction side() {
    return getBlockState().getValue(RotationTunnelBlock.SIDE);
  }

  @Override
  public Direction farSide() {
    return getBlockState().getValue(RotationTunnelBlock.FACING);
  }

  boolean isEnd() {
    return getBlockState().getValue(RotationTunnelBlock.END);
  }

  @Nullable GlobalPos owner() {
    return owner;
  }

  @Nullable RotationTunnelBlockEntity virtualPartner() {
    if (!(level instanceof ServerLevel serverLevel) || endPos == null) {
      return null;
    }
    final ServerLevel machineLevel = serverLevel.getServer().getLevel(endPos.dimension());
    if (machineLevel == null) {
      return null;
    }
    return virtualEnd(machineLevel, endPos.pos(), endSide != null ? endSide : side());
  }

  Direction localRegionDir() {
    if (isEnd()) {
      return side();
    }
    return farSide().getOpposite();
  }

  @Override
  public void onLoad() {
    super.onLoad();
    ACTIVE.add(this);
  }

  @Override
  public void initialize() {
    if (isEnd()) {
      return;
    }
    super.initialize();
  }

  @Override
  public void invalidate() {
    ACTIVE.remove(this);
    super.invalidate();
  }

  @Override
  public void remove() {
    ACTIVE.remove(this);
    if (isEnd()) {
      return;
    }
    super.remove();
  }

  @Override
  public void destroy() {
    ACTIVE.remove(this);
    if (isEnd()) {
      return;
    }
    super.destroy();
  }

  @Override
  public void setNetwork(@Nullable Long networkIn) {
    if (!isEnd()) {
      super.setNetwork(networkIn);
      return;
    }
    if (Objects.equals(network, networkIn)) {
      return;
    }
    this.network = networkIn;
  }

  @Override
  protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
    super.write(tag, registries, clientPacket);
    if (owner != null) {
      tag.put("Owner", NbtUtils.writeBlockPos(owner.pos()));
      tag.putString("OwnerDim", owner.dimension().location().toString());
    }
    if (endPos != null) {
      tag.put("EndPos", NbtUtils.writeBlockPos(endPos.pos()));
      tag.putString("EndDim", endPos.dimension().location().toString());
    }
  }

  @Override
  protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
    super.read(tag, registries, clientPacket);
    if (tag.contains("OwnerDim")) {
      final var dim = net.minecraft.resources.ResourceLocation.tryParse(tag.getString("OwnerDim"));
      if (dim != null && tag.contains("Owner")) {
        owner =
            GlobalPos.of(
                net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DIMENSION, dim),
                NbtUtils.readBlockPos(tag, "Owner").orElse(BlockPos.ZERO));
      }
    }
    if (tag.contains("EndDim")) {
      final var dim = net.minecraft.resources.ResourceLocation.tryParse(tag.getString("EndDim"));
      if (dim != null && tag.contains("EndPos")) {
        endPos =
            GlobalPos.of(
                net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DIMENSION, dim),
                NbtUtils.readBlockPos(tag, "EndPos").orElse(BlockPos.ZERO));
      }
    }
  }

  void ensureEnd(ServerLevel roomLevel) {
    if (isEnd() || !(level instanceof ServerLevel)) {
      return;
    }
    final String roomCode = RoomMachineIndex.roomCodeAt(roomLevel, worldPosition, farSide());
    if (roomCode == null) {
      return;
    }
    final GlobalPos machine = RoomMachineIndex.findMachine(roomLevel.getServer(), roomCode);
    if (machine == null) {
      removeEnd();
      return;
    }
    final ServerLevel machineLevel = roomLevel.getServer().getLevel(machine.dimension());
    if (machineLevel == null || !machineLevel.isLoaded(machine.pos())) {
      return;
    }

    final Direction side = side();
    if (endPos != null && (!endPos.equals(machine) || (endSide != null && endSide != side))) {
      final Direction oldSide = endSide != null ? endSide : side;
      final RotationTunnelBlockEntity old = VIRTUAL_ENDS.remove(new EndKey(endPos, oldSide));
      if (old != null) {
        old.destroyVirtual();
      }
      endPos = null;
      endSide = null;
    }

    final EndKey key = new EndKey(machine, side);
    final GlobalPos ownerPos = GlobalPos.of(roomLevel.dimension(), worldPosition);
    final RotationTunnelBlockEntity existing = VIRTUAL_ENDS.get(key);
    if (existing != null) {
      if (existing.level == machineLevel && !existing.isRemoved()) {
        existing.owner = ownerPos;
        endPos = machine;
        endSide = side;
        if (!ACTIVE.contains(existing)) {
          ACTIVE.add(existing);
        }
        return;
      }
      VIRTUAL_ENDS.remove(key, existing);
      existing.destroyVirtual();
    }

    final BlockPos pos = machine.pos();
    final BlockState state =
        CreateTunnels.ROTATION_TUNNEL
            .get()
            .defaultBlockState()
            .setValue(RotationTunnelBlock.END, true)
            .setValue(RotationTunnelBlock.FACING, side)
            .setValue(RotationTunnelBlock.SIDE, side);
    final RotationTunnelBlockEntity end = new RotationTunnelBlockEntity(pos, state);
    end.setLevel(machineLevel);
    end.owner = ownerPos;
    endPos = machine;
    endSide = side;
    VIRTUAL_ENDS.put(key, end);
    ACTIVE.add(end);
    end.attachKinetics();
  }

  void onSideChanged(ServerLevel roomLevel) {
    if (!isEnd()) {
      ensureEnd(roomLevel);
    }
  }

  void removeEnd() {
    if (isEnd()) {
      return;
    }
    final GlobalPos target = endPos;
    final Direction targetSide = endSide != null ? endSide : side();
    endPos = null;
    endSide = null;
    if (target == null || !(level instanceof ServerLevel)) {
      return;
    }
    final RotationTunnelBlockEntity end = VIRTUAL_ENDS.remove(new EndKey(target, targetSide));
    if (end != null) {
      end.destroyVirtual();
    }
  }

  private void destroyVirtual() {
    ACTIVE.remove(this);
    if (level instanceof ServerLevel serverLevel && !serverLevel.isClientSide()) {
      if (hasNetwork()) {
        final KineticNetwork net = getOrCreateNetwork();
        if (net != null) {
          net.sources.remove(this);
          net.members.remove(this);
        }
      }
      detachKinetics();
    }
    super.setRemoved();
  }

  @Nullable
  RotationTunnelBlockEntity partner() {
    if (!(level instanceof ServerLevel serverLevel)) {
      return null;
    }
    if (isEnd()) {
      if (owner == null) {
        return null;
      }
      final ServerLevel ownerLevel = serverLevel.getServer().getLevel(owner.dimension());
      if (ownerLevel == null || !ownerLevel.isLoaded(owner.pos())) {
        return null;
      }
      return ownerLevel.getBlockEntity(owner.pos()) instanceof RotationTunnelBlockEntity tunnel
              && !tunnel.isEnd()
          ? tunnel
          : null;
    }
    return virtualPartner();
  }

  private boolean hasExternalSource() {
    if (!hasNetwork()) {
      return false;
    }
    final KineticNetwork net = getOrCreateNetwork();
    if (net == null) {
      return false;
    }
    for (KineticBlockEntity source : net.sources.keySet()) {
      if (source instanceof RotationTunnelBlockEntity || source == this) {
        continue;
      }
      if (source.getGeneratedSpeed() != 0) {
        return true;
      }
    }
    return false;
  }

  Direction activeSourceFacing() {
    if (hasSource() && source != null) {
      return super.getSourceFacing();
    }
    if (level != null) {
      for (Direction dir : Direction.values()) {
        final BlockEntity be = level.getBlockEntity(worldPosition.relative(dir));
        if (be instanceof IKineticBlockEntity) {
          return dir;
        }
      }
    }
    return localRegionDir();
  }

  @Override
  public Direction getSourceFacing() {
    if (source != null) {
      return super.getSourceFacing();
    }
    if (sourceFacingOverride != null) {
      return sourceFacingOverride;
    }
    return localRegionDir();
  }

  @Override
  public float getGeneratedSpeed() {
    return slave ? generatedSpeed : 0;
  }

  @Override
  public void tick() {
    if (level instanceof ServerLevel serverLevel) {
      ACTIVE.add(this);
      if (!isEnd()) {
        ensureEnd(serverLevel);
      }
    }
    super.tick();
    if (!(level instanceof ServerLevel serverLevel)) {
      return;
    }

    syncAcrossWall();

    if (!isEnd()) {
      final RotationTunnelBlockEntity other = partner();
      if (other != null && !other.isRemoved()) {
        other.tick();
      }
    }

    if (serverLevel.getGameTime() % 5 == 0) {
      updateNetworks();
    }
  }

  private void syncAcrossWall() {
    final RotationTunnelBlockEntity other = partner();
    final boolean localSource = hasExternalSource();
    final boolean remoteSource = other != null && other.hasExternalSource();
    final boolean shouldSlave = other != null && remoteSource && !localSource;

    if (shouldSlave) {
      final float desired = other.getSpeed();
      final Direction facing = other.activeSourceFacing();
      if (!slave || desired != generatedSpeed || facing != sourceFacingOverride) {
        final float previous = generatedSpeed;
        generatedSpeed = desired;
        sourceFacingOverride = facing;
        slave = true;
        updateGeneratedRotation(previous);
      }
    } else if (slave || generatedSpeed != 0) {
      final float previous = generatedSpeed;
      generatedSpeed = 0;
      sourceFacingOverride = null;
      slave = false;
      updateGeneratedRotation(previous);
    }
  }

  private void updateNetworks() {
    if (hasNetwork()) {
      final KineticNetwork net = getOrCreateNetwork();
      if (net != null) {
        net.updateNetwork();
      }
    }
    final RotationTunnelBlockEntity other = partner();
    if (other != null && other.hasNetwork()) {
      final KineticNetwork net = other.getOrCreateNetwork();
      if (net != null) {
        net.updateNetwork();
      }
    }
  }

  private void updateGeneratedRotation(float previous) {
    if (level == null || level.isClientSide) {
      return;
    }
    final float speed = generatedSpeed;
    if (previous != speed) {
      applyNewSpeed(previous, speed);
    }
    if (hasNetwork() && speed != 0) {
      final KineticNetwork net = getOrCreateNetwork();
      if (net != null) {
        if (!isEnd()) {
          net.updateStressFor(this, calculateStressApplied());
        }
        net.updateStress();
      }
    }
    onSpeedChanged(previous);
    sendData();
  }

  private long networkIdForSpeed() {
    return isEnd() ? VIRTUAL_NETWORK_IDS.incrementAndGet() : worldPosition.asLong();
  }

  private void applyNewSpeed(float previous, float speed) {
    if (speed == 0) {
      dropSourceEntry();
      if (hasSource()) {
        return;
      }
      detachKinetics();
      setSpeed(0);
      setNetwork(null);
      return;
    }

    if (previous == 0) {
      setSpeed(speed);
      setNetwork(networkIdForSpeed());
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
      setNetwork(networkIdForSpeed());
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

  static @Nullable KineticNetwork networkOf(KineticBlockEntity be) {
    if (be == null || !be.hasNetwork() || be.getLevel() == null) {
      return null;
    }
    return be.getOrCreateNetwork();
  }
}
