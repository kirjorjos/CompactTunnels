package dev.compactmods.compacttunnels.mixin;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorPackage;
import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelBlockEntity;
import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelHooks;
import dev.compactmods.compacttunnels.modules.compactmachines.IChainConveyorEndpoint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChainConveyorBlockEntity.class)
public abstract class ChainConveyorBlockEntityMixin implements IChainConveyorEndpoint {
  @Unique
  private final Map<BlockPos, BlockPos> compacttunnels$incomingTargets = new HashMap<>();


  @Inject(method = "prepareStats", at = @At("TAIL"), remap = false)
  private void compacttunnels$restoreIncomingStats(CallbackInfo ci) {
    if (compacttunnels$incomingTargets.isEmpty()) {
      return;
    }
    final ChainConveyorBlockEntity self = (ChainConveyorBlockEntity) (Object) this;
    if (self.connectionStats == null) {
      self.connectionStats = new HashMap<>();
    }
    for (Map.Entry<BlockPos, BlockPos> entry : compacttunnels$incomingTargets.entrySet()) {
      final BlockPos fakeKey = entry.getKey();
      final BlockPos target = entry.getValue();
      if (!self.getTravellingPackages().containsKey(fakeKey)) {
        continue;
      }
      final ChainConveyorBlockEntity.ConnectionStats incoming =
          ChainTunnelHooks.incomingStats(self, target, self.connectionStats.get(target));
      if (incoming != null) {
        self.connectionStats.put(fakeKey, incoming);
      }
    }
  }

  @Inject(method = "write", at = @At("TAIL"), remap = false)
  private void compacttunnels$writeIncoming(
      CompoundTag compound,
      HolderLookup.Provider registries,
      boolean clientPacket,
      CallbackInfo ci) {
    if (!clientPacket) {
      return;
    }
    final ChainConveyorBlockEntity self = (ChainConveyorBlockEntity) (Object) this;
    if (self.getLevel() == null || self.getLevel().isClientSide()) {
      return;
    }
    final ListTag incomingList = new ListTag();
    for (BlockPos connection : self.connections) {
      final BlockPos targetPos = self.getBlockPos().offset(connection);
      final ChainConveyorBlockEntity carrier;
      final BlockEntity resolved = ChainTunnelHooks.resolve(self.getLevel(), targetPos);
      if (resolved instanceof ChainTunnelBlockEntity.ChainTunnelStandIn standIn) {
        carrier = standIn;
      } else if (ChainTunnelHooks.loadedBlockEntity(self.getLevel(), targetPos)
          instanceof ChainTunnelBlockEntity tunnel) {
        carrier = tunnel;
      } else {
        continue;
      }
      final List<ChainConveyorPackage> packages =
          carrier.getTravellingPackages().get(connection.multiply(-1));
      if (packages == null || packages.isEmpty()) {
        continue;
      }
      final ListTag packageList = new ListTag();
      for (ChainConveyorPackage box : packages) {
        if (box.item == null || box.item.isEmpty()) {
          continue;
        }
        if (ChainTunnelHooks.hasPackageWithNetId(
            self.getLoopingPackages(), self.getTravellingPackages(), box.netId)) {
          continue;
        }
        packageList.add(box.writeToClient(registries));
      }
      if (packageList.isEmpty()) {
        continue;
      }
      final CompoundTag entry = new CompoundTag();
      entry.put("Target", NbtUtils.writeBlockPos(connection));
      entry.put("Packages", packageList);
      incomingList.add(entry);
    }
    if (!incomingList.isEmpty()) {
      compound.put("CompactTunnelsIncoming", incomingList);
    }
  }

  @Inject(method = "read", at = @At("TAIL"), remap = false)
  private void compacttunnels$readIncoming(
      CompoundTag compound,
      HolderLookup.Provider registries,
      boolean clientPacket,
      CallbackInfo ci) {
    if (!clientPacket) {
      return;
    }
    final ChainConveyorBlockEntity self = (ChainConveyorBlockEntity) (Object) this;
    compacttunnels$incomingTargets.clear();
    final ListTag incomingList =
        compound.getList("CompactTunnelsIncoming", Tag.TAG_COMPOUND);
    if (incomingList.isEmpty()) {
      return;
    }
    if (self.connectionStats == null) {
      self.connectionStats = new HashMap<>();
    }
    boolean added = false;
    for (int i = 0; i < incomingList.size(); i++) {
      final CompoundTag entry = incomingList.getCompound(i);
      final BlockPos target = NbtUtils.readBlockPos(entry, "Target").orElse(null);
      if (target == null) {
        continue;
      }
      final ListTag packageList = entry.getList("Packages", Tag.TAG_COMPOUND);
      if (packageList.isEmpty()) {
        continue;
      }
      final ChainConveyorBlockEntity.ConnectionStats incoming =
          ChainTunnelHooks.incomingStats(
              self, target, self.connectionStats.get(target));
      if (incoming == null) {
        continue;
      }
      final BlockPos fakeKey = ChainTunnelHooks.incomingKey(target);
      compacttunnels$incomingTargets.put(fakeKey, target);
      self.connectionStats.put(fakeKey, incoming);
      final List<ChainConveyorPackage> boxes =
          self.getTravellingPackages().computeIfAbsent(fakeKey, key -> new ArrayList<>());
      for (int j = 0; j < packageList.size(); j++) {
        boxes.add(ChainConveyorPackage.read(packageList.getCompound(j), registries));
      }
      added = true;
    }
    if (added) {
      self.updateBoxWorldPositions();
    }
  }

  @Inject(method = "calculateConnectionStats", at = @At("TAIL"), remap = false)
  private void compacttunnels$adjustStats(BlockPos connection, CallbackInfo ci) {
    ChainTunnelHooks.adjustConnectionStats((ChainConveyorBlockEntity) (Object) this, connection);
  }

  @Inject(method = "prepareStats", at = @At("TAIL"), remap = false)
  private void compacttunnels$adjustAllStats(CallbackInfo ci) {
    ChainTunnelHooks.adjustConnectionStats((ChainConveyorBlockEntity) (Object) this);
  }

  @Inject(method = "read", at = @At("TAIL"), remap = false)
  private void compacttunnels$reattachAfterRead(CallbackInfo ci) {
    ((ChainConveyorBlockEntity) (Object) this).updateSpeed = true;
  }

  @Inject(method = "clearContent", at = @At("HEAD"), remap = false)
  private void compacttunnels$detachPeersOnClear(CallbackInfo ci) {
    final ChainConveyorBlockEntity self = (ChainConveyorBlockEntity) (Object) this;
    final Level level = self.getLevel();
    if (level == null || level.isClientSide()) {
      return;
    }
    for (BlockPos connection : new ArrayList<>(self.connections)) {
      final BlockPos target = self.getBlockPos().offset(connection);
      final BlockEntity resolved = ChainTunnelHooks.resolve(level, target);
      if (resolved instanceof ChainConveyorBlockEntity peer
          && peer != self
          && peer.removeConnectionTo(self.getBlockPos())) {
        continue;
      }
      if (resolved == null
          && ChainTunnelHooks.loadedBlockEntity(level, target)
              instanceof ChainConveyorBlockEntity peer
          && peer != self) {
        peer.removeConnectionTo(self.getBlockPos());
      }
    }
  }

  @Redirect(
      method = {
        "canAcceptPackagesFor",
        "tick",
        "removeInvalidConnections",
        "notifyConnectedToValidate",
        "exportToPort",
        "notifyPortToAnticipate",
        "destroy"
      },
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"),
      remap = false)
  private BlockEntity compacttunnels$resolve(Level level, BlockPos pos) {
    final BlockEntity resolved = ChainTunnelHooks.resolve(level, pos);
    return resolved != null ? resolved : ChainTunnelHooks.loadedBlockEntity(level, pos);
  }
}
