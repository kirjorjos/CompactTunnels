package dev.compactmods.compacttunnels.modules.compactmachines;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorPackage;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorRoutingTable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class ChainTunnelBlockEntity extends ChainTunnelKineticEndpoint
    implements ClaimableTunnel, IChainConveyorEndpoint {
  private static final Map<GlobalPos, ChainTunnelStandIn> STAND_INS = new ConcurrentHashMap<>();

  @Nullable private ChainTunnelStandIn outside;
  @Nullable private CompoundTag pendingOutsideTag;
  @Nullable private GlobalPos outsidePos;

  public ChainTunnelBlockEntity(BlockPos pos, BlockState state) {
    super(CreateTunnels.CHAIN_TUNNEL_ENTITY.get(), pos, state, false);
  }

  @Override
  public Direction side() {
    return getBlockState().getValue(ChainTunnelBlock.SIDE);
  }

  @Override
  public Direction farSide() {
    return getBlockState().getValue(ChainTunnelBlock.FACING);
  }

  static void clearRegistry() {
    STAND_INS.clear();
  }

  static List<ChainTunnelStandIn> standIns() {
    return new ArrayList<>(STAND_INS.values());
  }

  @Nullable static ChainConveyorBlockEntity resolve(Level level, BlockPos pos) {
    final ChainTunnelStandIn standIn = STAND_INS.get(GlobalPos.of(level.dimension(), pos));
    if (standIn == null) {
      return null;
    }
    if (standIn.getLevel() != level || !level.isLoaded(pos)) {
      return null;
    }
    return standIn;
  }

  static void tickStandIns(MinecraftServer server) {
    for (ChainTunnelStandIn standIn : new ArrayList<>(STAND_INS.values())) {
      if (standIn.getLevel() instanceof ServerLevel machineLevel && !standIn.isRemoved()) {
        standIn.serverTick(machineLevel);
      }
    }
  }

  void ensureOutside(ServerLevel roomLevel) {
    if (outside != null && outsidePos != null) {
      final ServerLevel machineLevel = roomLevel.getServer().getLevel(outsidePos.dimension());
      if (machineLevel != null && machineLevel == outside.getLevel()) {
        if (!machineLevel.isLoaded(outsidePos.pos())
            || resolve(machineLevel, outsidePos.pos()) == outside) {
          if (machineLevel.isLoaded(outsidePos.pos())) {
            TunnelClaims.bindOutside(
                outsidePos, GlobalPos.of(roomLevel.dimension(), worldPosition));
          }
          return;
        }
      }
      cleanupOutside();
    }

    final String roomCode = RoomMachineIndex.roomCodeAt(roomLevel, worldPosition, farSide());
    if (roomCode == null) {
      return;
    }
    final GlobalPos machine = RoomMachineIndex.findMachine(roomLevel.getServer(), roomCode);
    if (machine == null) {
      return;
    }
    final ServerLevel machineLevel = roomLevel.getServer().getLevel(machine.dimension());
    if (machineLevel == null || !machineLevel.isLoaded(machine.pos())) {
      return;
    }

    final BlockPos pos = machine.pos().relative(side());
    if (!machineLevel.isLoaded(pos)) {
      return;
    }
    final GlobalPos targetPos = GlobalPos.of(machine.dimension(), pos);
    final GlobalPos ownerPos = GlobalPos.of(roomLevel.dimension(), worldPosition);
    final ChainTunnelStandIn existing = STAND_INS.get(targetPos);
    TunnelClaims.bindOutside(targetPos, ownerPos);

    if (existing != null
        && existing.getLevel() == machineLevel
        && !existing.isRemoved()
        && existing.ownedBy(ownerPos)) {
      existing.setOwner(this);
      outside = existing;
      outsidePos = targetPos;
      pendingOutsideTag = null;
      return;
    }
    if (existing != null) {
      STAND_INS.remove(targetPos, existing);
      existing.removeFromOwner();
    }

    final ChainTunnelStandIn standIn =
        new ChainTunnelStandIn(this, machineLevel, pos, machine.pos());
    standIn.setLevel(machineLevel);
    outside = standIn;
    outsidePos = targetPos;
    STAND_INS.put(outsidePos, standIn);
    if (pendingOutsideTag != null) {
      standIn.loadOutsideTag(pendingOutsideTag, roomLevel.registryAccess());
      pendingOutsideTag = null;
    }
  }

  void onSideChanged(ServerLevel roomLevel) {
    cleanupOutside();
    ensureOutside(roomLevel);
  }

  private void cleanupOutside() {
    if (outside != null) {
      if (outsidePos != null) {
        STAND_INS.remove(outsidePos, outside);
      }
      outside.removeFromOwner();
      outside = null;
    }
    outsidePos = null;
  }

  @Override
  public void tick() {
    if (level instanceof ServerLevel serverLevel) {
      ensureOutside(serverLevel);
    }
    super.tick();
    if (level instanceof ServerLevel && outside != null) {
      drainLoopingToOutside();
      bridgeRoutingTables();
      ChainTunnelKinetics.sync(this, outside);
    }
  }

  private void drainLoopingToOutside() {
    final ChainTunnelStandIn other = outside;
    if (other == null) {
      return;
    }
    final List<ChainConveyorPackage> looping = getLoopingPackages();
    if (looping.isEmpty()) {
      return;
    }
    final BlockPos connection = other.firstConnection();
    if (connection == null) {
      return;
    }
    boolean changed = false;
    for (Iterator<ChainConveyorPackage> iterator = looping.iterator(); iterator.hasNext(); ) {
      final ChainConveyorPackage box = iterator.next();
      box.chainPosition = 0;
      if (other.addTravellingPackage(box, connection)) {
        iterator.remove();
        changed = true;
      }
    }
    if (changed) {
      notifyUpdate();
    }
  }

  private void bridgeRoutingTables() {
    final ChainTunnelStandIn other = outside;
    if (other == null) {
      return;
    }

    clearInjected(routingTable, injectedFromOutside);

    final Map<String, ChainConveyorRoutingTable.RoutingTableEntry> insidePorts = new HashMap<>();
    for (ChainConveyorRoutingTable.RoutingTableEntry entry : routingTable.entriesByDistance) {
      if (!injectedFromOutside.contains(entry)) {
        insidePorts.put(entry.port(), entry);
      }
    }

    other.refreshInjectedRoutes();
    final Map<String, ChainConveyorRoutingTable.RoutingTableEntry> outsidePorts = new HashMap<>();
    for (ChainConveyorRoutingTable.RoutingTableEntry entry : other.routingTable.entriesByDistance) {
      if (!other.injectedFromInside().contains(entry)) {
        outsidePorts.put(entry.port(), entry);
      }
    }

    injectPorts(routingTable, outsidePorts, injectedFromOutside);
    other.updateInsidePorts(insidePorts);
    other.refreshInjectedRoutes();
  }

  private final Set<ChainConveyorRoutingTable.RoutingTableEntry> injectedFromOutside =
      new HashSet<>();

  private static void clearInjected(
      ChainConveyorRoutingTable table, Set<ChainConveyorRoutingTable.RoutingTableEntry> injected) {
    if (!injected.isEmpty()) {
      if (table.entriesByDistance.removeAll(injected)) {
        table.changed = true;
      }
      injected.clear();
    }
  }

  private static void injectPorts(
      ChainConveyorRoutingTable target,
      Map<String, ChainConveyorRoutingTable.RoutingTableEntry> ports,
      Set<ChainConveyorRoutingTable.RoutingTableEntry> targetInjected) {
    for (String port : ports.keySet()) {
      final ChainConveyorRoutingTable.RoutingTableEntry injected =
          new ChainConveyorRoutingTable.RoutingTableEntry(
              port,
              0,
              BlockPos.ZERO,
              new org.apache.commons.lang3.mutable.MutableInt(
                  ChainConveyorRoutingTable.PORT_ENTRY_TIMEOUT),
              true);
      target.entriesByDistance.add(0, injected);
      targetInjected.add(injected);
      target.changed = true;
    }
  }

  @Override
  protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
    super.write(tag, registries, clientPacket);
    if (!clientPacket && outside != null) {
      final CompoundTag outsideTag = new CompoundTag();
      outside.saveOutsideTag(outsideTag, registries);
      tag.put("Outside", outsideTag);
    }
  }

  @Override
  protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
    super.read(tag, registries, clientPacket);
    if (!clientPacket && tag.contains("Outside")) {
      pendingOutsideTag = tag.getCompound("Outside").copy();
    }
  }

  @Override
  public boolean addConnectionTo(BlockPos target) {
    final BlockPos localTarget = target.subtract(worldPosition);
    if (!connections.isEmpty() && !connections.contains(localTarget)) {
      return false;
    }
    return super.addConnectionTo(target);
  }

  @Override
  public boolean addLoopingPackage(ChainConveyorPackage box) {
    final ChainTunnelStandIn other = outside;
    if (other != null) {
      final BlockPos connection = other.firstConnection();
      if (connection != null) {
        box.chainPosition = 0;
        final boolean sent = other.addTravellingPackage(box, connection);
        if (sent) {
          notifyUpdate();
          return true;
        }
      }
    }
    return super.addLoopingPackage(box);
  }

  @Override
  public void destroy() {
    cleanupOutside();
    super.destroy();
  }

  @Override
  public void remove() {
    // Keep the outside stand-in alive across room chunk unload; block removal goes through
    // destroy().
    super.remove();
  }

  @Override
  public void invalidate() {
    // Keep the outside stand-in alive across room chunk unload; it is removed on
    // destroy() when the tunnel block itself goes away.
    super.invalidate();
  }

  @Nullable BlockPos firstConnection() {
    return connections.isEmpty() ? null : connections.iterator().next();
  }

  @Override
  public void notifyUpdate() {
    if (outside == null) {
      super.notifyUpdate();
    } else {
      if (level != null) {
        level.blockEntityChanged(worldPosition);
      }
      sendData();
    }
    notifyConnectedConveyors();
  }

  private void notifyConnectedConveyors() {
    if (level == null || level.isClientSide()) {
      return;
    }
    for (BlockPos connection : connections) {
      final BlockPos targetPos = worldPosition.offset(connection);
      if (ChainTunnelHooks.loadedBlockEntity(level, targetPos)
              instanceof ChainConveyorBlockEntity conveyor
          && !(conveyor instanceof ChainTunnelBlockEntity)) {
        conveyor.notifyUpdate();
      }
    }
  }

  public static final class ChainTunnelStandIn extends ChainTunnelKineticEndpoint {
    private ChainTunnelBlockEntity owner;
    private GlobalPos ownerPos;
    private final BlockPos machinePos;
    private final Set<ChainConveyorRoutingTable.RoutingTableEntry> injectedFromInside =
        new HashSet<>();
    private final Map<String, ChainConveyorRoutingTable.RoutingTableEntry> insidePortsSnapshot =
        new HashMap<>();
    private final List<ChainConveyorPackage> pendingInside = new ArrayList<>();

    ChainTunnelStandIn(
        ChainTunnelBlockEntity owner, ServerLevel level, BlockPos pos, BlockPos machinePos) {
      super(CreateTunnels.CHAIN_TUNNEL_ENTITY.get(), pos, owner.getBlockState(), true);
      this.owner = owner;
      this.ownerPos =
          owner.getLevel() == null
              ? null
              : GlobalPos.of(owner.getLevel().dimension(), owner.getBlockPos());
      this.machinePos = machinePos;
      setLevel(level);
    }

    BlockPos machinePos() {
      return machinePos;
    }

    boolean ownedBy(GlobalPos ownerPos) {
      return this.ownerPos != null && this.ownerPos.equals(ownerPos);
    }

    Set<ChainConveyorRoutingTable.RoutingTableEntry> injectedFromInside() {
      return injectedFromInside;
    }

    void updateInsidePorts(Map<String, ChainConveyorRoutingTable.RoutingTableEntry> ports) {
      insidePortsSnapshot.clear();
      insidePortsSnapshot.putAll(ports);
    }

    void refreshInjectedRoutes() {
      clearInjected(routingTable, injectedFromInside);
      injectPorts(routingTable, insidePortsSnapshot, injectedFromInside);
    }

    ChainTunnelBlockEntity owner() {
      return owner;
    }

    void setOwner(ChainTunnelBlockEntity owner) {
      this.owner = owner;
      if (owner != null && owner.getLevel() != null) {
        this.ownerPos = GlobalPos.of(owner.getLevel().dimension(), owner.getBlockPos());
      }
    }

    @Nullable BlockPos firstConnection() {
      return connections.isEmpty() ? null : connections.iterator().next();
    }

    private boolean ownerLoaded() {
      if (owner == null || owner.isRemoved()) {
        return false;
      }
      final Level ownerLevel = owner.getLevel();
      return ownerLevel != null
          && ChainTunnelHooks.loadedBlockEntity(ownerLevel, owner.getBlockPos()) == owner;
    }

    private void flushPendingInside() {
      if (pendingInside.isEmpty() || !ownerLoaded()) {
        return;
      }
      final BlockPos connection = owner.firstConnection();
      if (connection == null) {
        return;
      }
      boolean changed = false;
      for (Iterator<ChainConveyorPackage> iterator = pendingInside.iterator();
          iterator.hasNext(); ) {
        final ChainConveyorPackage box = iterator.next();
        box.chainPosition = 0;
        final boolean sent = owner.addTravellingPackage(box, connection);
        if (sent) {
          iterator.remove();
          changed = true;
        }
      }
      if (changed) {
        owner.notifyUpdate();
      }
    }

    void serverTick(ServerLevel machineLevel) {
      if (isRemoved() || !machineLevel.isLoaded(worldPosition)) {
        return;
      }
      refreshInjectedRoutes();
      flushPendingInside();
      tickAsStandIn();
      if (machineLevel.getGameTime() % 10 == 0) {
        for (Map.Entry<BlockPos, List<ChainConveyorPackage>> entry :
            getTravellingPackages().entrySet()) {
          if (!entry.getValue().isEmpty()) {
            notifyOutsidePackages(entry.getKey());
          }
        }
      }
      if (owner != null && ownerLoaded()) {
        ChainTunnelKinetics.sync(owner, this);
      }
    }

    @Override
    public boolean addTravellingPackage(ChainConveyorPackage box, BlockPos connection) {
      final boolean added = super.addTravellingPackage(box, connection);
      if (added) {
        notifyOutsidePackages(connection);
      }
      return added;
    }

    private void notifyOutsidePackages(@Nullable BlockPos connection) {
      if (connection == null || getLevel() == null || getLevel().isClientSide()) {
        return;
      }
      if (!getLevel().isLoaded(worldPosition.offset(connection))) {
        return;
      }
      final var target = getLevel().getBlockEntity(worldPosition.offset(connection));
      if (target instanceof ChainConveyorBlockEntity conveyor
          && !(target instanceof ChainTunnelBlockEntity)) {
        conveyor.notifyUpdate();
      }
    }

    void tickAsStandIn() {
      if (getLevel() == null) {
        return;
      }
      super.tick();
    }

    void saveOutsideTag(CompoundTag tag, HolderLookup.Provider registries) {
      super.write(tag, registries, false);
      if (!pendingInside.isEmpty()) {
        final ListTag list = new ListTag();
        for (ChainConveyorPackage box : pendingInside) {
          list.add(box.write(registries));
        }
        tag.put("PendingInside", list);
      }
    }

    void loadOutsideTag(CompoundTag tag, HolderLookup.Provider registries) {
      super.read(tag, registries, false);
      pendingInside.clear();
      final ListTag list = tag.getList("PendingInside", Tag.TAG_COMPOUND);
      for (int i = 0; i < list.size(); i++) {
        pendingInside.add(ChainConveyorPackage.read(list.getCompound(i), registries));
      }
    }

    void removeFromOwner() {
      if (!pendingInside.isEmpty()) {
        if (getLevel() instanceof ServerLevel serverLevel) {
          for (ChainConveyorPackage box : pendingInside) {
            if (!box.item.isEmpty()) {
              Block.popResource(serverLevel, worldPosition, box.item);
            }
          }
        }
        pendingInside.clear();
      }
      super.destroy();
      setRemoved();
      owner = null;
    }

    @Override
    public String toString() {
      return "ChainTunnelStandIn[" + worldPosition + "]";
    }

    @Override
    public boolean addConnectionTo(BlockPos target) {
      final BlockPos localTarget = target.subtract(worldPosition);
      if (!connections.isEmpty() && !connections.contains(localTarget)) {
        return false;
      }
      return super.addConnectionTo(target);
    }

    @Override
    public boolean addLoopingPackage(ChainConveyorPackage box) {
      if (ownerLoaded()) {
        final BlockPos connection = owner.firstConnection();
        if (connection != null) {
          box.chainPosition = 0;
          if (owner.addTravellingPackage(box, connection)) {
            return true;
          }
        }
      }
      pendingInside.add(box);
      return true;
    }

    @Override
    public void notifyUpdate() {
      // The stand-in is never registered in the level; its state is saved with the tunnel.
    }

    @Override
    public void sendData() {
      // The stand-in is never registered in the level; there is no client counterpart.
    }

    @Override
    public void destroy() {
      super.destroy();
    }

    @Override
    public void remove() {
      super.remove();
    }
  }
}
