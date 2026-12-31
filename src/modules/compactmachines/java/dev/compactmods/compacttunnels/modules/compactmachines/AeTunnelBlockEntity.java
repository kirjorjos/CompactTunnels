package dev.compactmods.compacttunnels.modules.compactmachines;

import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.IManagedGridNode;
import appeng.api.util.AECableType;
import appeng.api.util.AEColor;
import dev.compactmods.machines.api.room.RoomInstance;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class AeTunnelBlockEntity extends BlockEntity
    implements ClaimableTunnel, IInWorldGridNodeHost {
  private static final String ROOM_NODE_TAG = "room_node";
  private static final String OUTSIDE_NODE_TAG = "outside_node";

  private static final Set<AeTunnelBlockEntity> ACTIVE =
      Collections.newSetFromMap(new ConcurrentHashMap<>());

  private static final IGridNodeListener<AeTunnelBlockEntity> NODE_LISTENER =
      new IGridNodeListener<>() {
        @Override
        public void onSaveChanges(AeTunnelBlockEntity owner, IGridNode node) {
          owner.setChanged();
        }

        @Override
        public void onInWorldConnectionChanged(AeTunnelBlockEntity owner, IGridNode node) {
          owner.setChanged();
          if (owner.level != null) {
            owner.level.invalidateCapabilities(owner.worldPosition);
          }
        }
      };

  private final Direction fixedFacing;
  private Direction knownSide;

  @Nullable private IManagedGridNode roomNode;
  @Nullable private IManagedGridNode outsideNode;
  @Nullable private CompoundTag pendingRoomNode;
  @Nullable private CompoundTag pendingOutsideNode;
  @Nullable private IGridConnection bridgeConnection;
  @Nullable private GlobalPos outsideMachine;
  @Nullable private Direction outsideSide;
  @Nullable private String roomCode;
  private boolean roomCreateAttempted;
  private boolean initScheduled;

  public AeTunnelBlockEntity(BlockPos pos, BlockState state) {
    super(AeTunnels.AE_TUNNEL_ENTITY.get(), pos, state);
    this.fixedFacing = state.getValue(TunnelBase.FACING);
    this.knownSide = state.getValue(TunnelBase.SIDE);
  }

  @Override
  public Direction farSide() {
    final BlockState state = getBlockState();
    if (state.hasProperty(TunnelBase.FACING)) {
      return state.getValue(TunnelBase.FACING);
    }
    return fixedFacing;
  }

  @Override
  public Direction side() {
    final BlockState state = getBlockState();
    if (state.hasProperty(TunnelBase.SIDE)) {
      return state.getValue(TunnelBase.SIDE);
    }
    return knownSide;
  }

  private Direction inward() {
    return AeTunnelPolicy.roomExposedSide(farSide());
  }

  private IManagedGridNode createRoomNode() {
    return configureNode(ROOM_NODE_TAG)
        .setExposedOnSides(Set.of(AeTunnelPolicy.roomExposedSide(farSide())));
  }

  private IManagedGridNode createOutsideNode() {
    return configureNode(OUTSIDE_NODE_TAG)
        .setExposedOnSides(Set.of(AeTunnelPolicy.outsideExposedSide(side())));
  }

  private IManagedGridNode configureNode(String tagName) {
    return GridHelper.createManagedNode(this, NODE_LISTENER)
        .setTagName(tagName)
        .setInWorldNode(true)
        .setFlags(GridFlags.DENSE_CAPACITY)
        .setIdlePowerUsage(0.0)
        .setGridColor(AEColor.TRANSPARENT);
  }

  private void ensureRoomNodeObject() {
    if (roomNode != null) {
      return;
    }

    roomNode = createRoomNode();
    if (pendingRoomNode != null) {
      roomNode.loadFromNBT(pendingRoomNode);
      pendingRoomNode = null;
    }
  }

  private void ensureOutsideNodeObject() {
    if (outsideNode != null) {
      return;
    }

    outsideNode = createOutsideNode();
    outsideSide = side();
    if (pendingOutsideNode != null) {
      outsideNode.loadFromNBT(pendingOutsideNode);
      pendingOutsideNode = null;
    }
  }

  @Override
  protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
    super.loadAdditional(tag, registries);
    ensureRoomNodeObject();
    roomNode.loadFromNBT(tag);
    ensureOutsideNodeObject();
    outsideNode.loadFromNBT(tag);
  }

  @Override
  protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
    super.saveAdditional(tag, registries);

    if (roomNode != null) {
      roomNode.saveToNBT(tag);
    } else {
      copyPending(tag, pendingRoomNode, ROOM_NODE_TAG);
    }

    if (outsideNode != null) {
      outsideNode.saveToNBT(tag);
    } else {
      copyPending(tag, pendingOutsideNode, OUTSIDE_NODE_TAG);
    }
  }

  @Override
  public void onLoad() {
    super.onLoad();
    if (level instanceof ServerLevel) {
      ACTIVE.add(this);
    }
  }

  @Override
  public void clearRemoved() {
    super.clearRemoved();
    if (level instanceof ServerLevel) {
      ACTIVE.add(this);
      ensureRoomNodeObject();
      roomCreateAttempted = false;
      if (!initScheduled) {
        initScheduled = true;
        GridHelper.onFirstTick(this, AeTunnelBlockEntity::onFirstTick);
      }
    }
  }

  private void onFirstTick() {
    if (level instanceof ServerLevel serverLevel && !isRemoved()) {
      tickBridge(serverLevel);
    }
  }

  @Override
  public void setRemoved() {
    ACTIVE.remove(this);
    destroyBridge(true);
    initScheduled = false;
    super.setRemoved();
  }

  @Override
  public void onChunkUnloaded() {
    ACTIVE.remove(this);
    destroyBridge(true);
    initScheduled = false;
    super.onChunkUnloaded();
  }

  static void tickAll(MinecraftServer server) {
    for (AeTunnelBlockEntity tunnel : List.copyOf(ACTIVE)) {
      if (tunnel.isRemoved()) {
        ACTIVE.remove(tunnel);
        continue;
      }
      if (tunnel.level instanceof ServerLevel serverLevel
          && serverLevel.getServer() == server) {
        tunnel.tickBridge(serverLevel);
      }
    }
  }

  static void clearActive() {
    ACTIVE.clear();
  }

  private void tickBridge(ServerLevel roomLevel) {
    if (isRemoved()) {
      return;
    }

    ensureRoomNodeObject();
    ensureRoomNode(roomLevel);
    if (roomNode == null || !roomNode.isReady()) {
      return;
    }

    final String code = roomCode(roomLevel);
    if (code == null) {
      destroyOutside();
      return;
    }

    final GlobalPos machine = RoomMachineIndex.findMachine(roomLevel.getServer(), code);
    if (machine == null || !RoomMachineIndex.boundTo(roomLevel.getServer(), machine, code)) {
      destroyOutside();
      return;
    }

    final ServerLevel machineLevel = roomLevel.getServer().getLevel(machine.dimension());
    if (machineLevel == null || !isBlockEntitiesTicking(machineLevel, machine.pos())) {
      destroyOutside();
      return;
    }

    final Direction side = side();
    if (outsideNode != null
        && outsideNode.isReady()
        && (outsideMachine == null
            || !outsideMachine.equals(machine)
            || outsideSide != side)) {
      destroyOutside();
    }

    if (outsideNode == null) {
      outsideNode = createOutsideNode();
      outsideSide = side;
      if (pendingOutsideNode != null) {
        outsideNode.loadFromNBT(pendingOutsideNode);
        pendingOutsideNode = null;
      }
    }

    boolean changed = false;
    if (!outsideNode.isReady()) {
      if (outsideSide != side) {
        outsideNode.setExposedOnSides(Set.of(AeTunnelPolicy.outsideExposedSide(side)));
        outsideSide = side;
      }
      outsideMachine = machine;
      outsideNode.create(machineLevel, machine.pos());
      changed = true;
      invalidateBoth(roomLevel, machine);
    }

    if (outsideNode.isReady() && bridgeConnection == null) {
      final IGridNode room = roomNode.getNode();
      final IGridNode outside = outsideNode.getNode();
      if (room != null && outside != null) {
        bridgeConnection = GridHelper.createConnection(room, outside);
        changed = true;
        invalidateBoth(roomLevel, machine);
      }
    }

    final GlobalPos tunnelPos = GlobalPos.of(roomLevel.dimension(), worldPosition);
    TunnelClaims.claimIfFree(code, side, tunnelPos);
    TunnelClaims.bindOutside(
        GlobalPos.of(machine.dimension(), AeTunnelPolicy.outsideBlock(machine.pos(), side)),
        tunnelPos);

    if (changed) {
      setChanged();
    }
  }

  private void ensureRoomNode(ServerLevel roomLevel) {
    if (roomNode == null || roomCreateAttempted || roomNode.isReady()) {
      return;
    }
    if (!isBlockEntitiesTicking(roomLevel, worldPosition)) {
      return;
    }

    roomCreateAttempted = true;
    roomNode.create(roomLevel, worldPosition);
  }

  private static boolean isBlockEntitiesTicking(ServerLevel level, BlockPos pos) {
    return level.getChunkSource().isPositionTicking(ChunkPos.asLong(pos));
  }

  @Nullable private String roomCode(ServerLevel roomLevel) {
    if (roomCode != null) {
      return roomCode;
    }

    final RoomInstance room = RoomMachineIndex.roomAt(roomLevel, worldPosition);
    if (room == null || !RoomMachineIndex.onWall(room, worldPosition, farSide())) {
      return null;
    }

    roomCode = room.code();
    return roomCode;
  }

  private void destroyBridge(boolean preserve) {
    destroyConnection();
    if (outsideNode != null) {
      if (preserve) {
        final CompoundTag saved = saveNodeTag(outsideNode, OUTSIDE_NODE_TAG);
        if (saved != null) {
          pendingOutsideNode = saved;
        }
      }
      outsideNode.destroy();
      outsideNode = null;
    }
    if (roomNode != null) {
      if (preserve) {
        final CompoundTag saved = saveNodeTag(roomNode, ROOM_NODE_TAG);
        if (saved != null) {
          pendingRoomNode = saved;
        }
      }
      roomNode.destroy();
      roomNode = null;
    }
    outsideMachine = null;
    outsideSide = null;
    if (!preserve) {
      pendingOutsideNode = null;
      pendingRoomNode = null;
    }
  }

  private void destroyOutside() {
    destroyConnection();
    if (outsideNode != null) {
      final CompoundTag saved = saveNodeTag(outsideNode, OUTSIDE_NODE_TAG);
      if (saved != null) {
        pendingOutsideNode = saved;
      }
      outsideNode.destroy();
      outsideNode = null;
    }

    final GlobalPos oldMachine = outsideMachine;
    outsideMachine = null;
    outsideSide = null;

    if (level instanceof ServerLevel serverLevel) {
      TunnelBase.invalidate(serverLevel, worldPosition);
      TunnelBase.invalidateMachine(serverLevel, oldMachine);
      setChanged();
    }
  }

  private void destroyConnection() {
    if (bridgeConnection == null) {
      return;
    }

    bridgeConnection.destroy();
    bridgeConnection = null;
    setChanged();
  }

  @Nullable private static CompoundTag saveNodeTag(IManagedGridNode node, String tagName) {
    final CompoundTag container = new CompoundTag();
    node.saveToNBT(container);
    return container.contains(tagName) ? container : null;
  }

  private static void copyPending(
      CompoundTag target, @Nullable CompoundTag pending, String tagName) {
    if (pending != null && pending.contains(tagName)) {
      target.put(tagName, pending.getCompound(tagName).copy());
    }
  }

  private void invalidateBoth(ServerLevel roomLevel, GlobalPos machine) {
    TunnelBase.invalidate(roomLevel, worldPosition);
    TunnelBase.invalidateMachine(roomLevel, machine);
  }

  void shutdown() {
    ACTIVE.remove(this);
    destroyBridge(false);
    roomCode = null;
    initScheduled = false;
  }

  void onSideChanged(ServerLevel roomLevel, BlockState newState) {
    knownSide = TunnelBase.side(newState);
    destroyOutside();
    TunnelBase.invalidate(roomLevel, worldPosition);
  }

  boolean matchesOutside(ServerLevel machineLevel, BlockPos machinePos, Direction dir) {
    if (outsideNode == null
        || !outsideNode.isReady()
        || outsideMachine == null
        || outsideSide != dir
        || side() != dir) {
      return false;
    }

    return outsideMachine.equals(GlobalPos.of(machineLevel.dimension(), machinePos));
  }

  @Nullable IGridNode outsideNode(Direction dir) {
    if (outsideNode == null || !outsideNode.isReady()) {
      return null;
    }
    if (dir == null || outsideSide != dir) {
      return null;
    }
    return outsideNode.getNode();
  }

  @Nullable
  @Override
  public IGridNode getGridNode(Direction dir) {
    if (!AeTunnelPolicy.roomHostMatches(farSide(), dir)) {
      return null;
    }
    if (roomNode == null || !roomNode.isReady()) {
      return null;
    }
    return roomNode.getNode();
  }

  @Override
  public AECableType getCableConnectionType(Direction dir) {
    return AeTunnelPolicy.roomHostMatches(farSide(), dir)
        ? AECableType.DENSE_SMART
        : AECableType.NONE;
  }
}
