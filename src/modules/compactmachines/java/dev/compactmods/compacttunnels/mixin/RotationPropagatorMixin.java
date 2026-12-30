package dev.compactmods.compacttunnels.mixin;

import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelHooks;
import dev.compactmods.compacttunnels.modules.compactmachines.RotationTunnelHooks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RotationPropagator.class)
public abstract class RotationPropagatorMixin {
  @Shadow private static void propagateNewSource(KineticBlockEntity currentTE) {
    throw new AssertionError();
  }

  @Shadow private static void propagateMissingSource(KineticBlockEntity updateTE) {
    throw new AssertionError();
  }

  @Shadow private static List<KineticBlockEntity> getConnectedNeighbours(KineticBlockEntity be) {
    throw new AssertionError();
  }

  @Inject(method = "findConnectedNeighbour", at = @At("HEAD"), cancellable = true, remap = false)
  private static void compacttunnels$findChainConnectedNeighbour(
      KineticBlockEntity currentTE,
      BlockPos neighbourPos,
      CallbackInfoReturnable<KineticBlockEntity> cir) {
    final BlockEntity chain = ChainTunnelHooks.resolve(currentTE.getLevel(), neighbourPos);
    if (!(chain instanceof ChainConveyorBlockEntity chainBe)) {
      return;
    }
    final BlockState state = chainBe.getBlockState();
    if (!(state.getBlock() instanceof IRotate) || !state.hasBlockEntity()) {
      cir.setReturnValue(null);
      return;
    }
    if (!RotationPropagator.isConnected(currentTE, chainBe)
        && !RotationPropagator.isConnected(chainBe, currentTE)) {
      cir.setReturnValue(null);
      return;
    }
    cir.setReturnValue(chainBe);
  }

  @Inject(method = "findConnectedNeighbour", at = @At("HEAD"), cancellable = true, remap = false)
  private static void compacttunnels$findConnectedNeighbour(
      KineticBlockEntity currentTE,
      BlockPos neighbourPos,
      CallbackInfoReturnable<KineticBlockEntity> cir) {
    final BlockState hooked =
        RotationTunnelHooks.stateFor(
            currentTE.getLevel(), neighbourPos, currentTE.getBlockPos());
    if (hooked == null) {
      return;
    }
    if (!(hooked.getBlock() instanceof IRotate) || !hooked.hasBlockEntity()) {
      cir.setReturnValue(null);
      return;
    }
    final BlockEntity neighbourBE =
        RotationTunnelHooks.blockEntityFor(
            currentTE.getLevel(), neighbourPos, currentTE.getBlockPos());
    if (!(neighbourBE instanceof KineticBlockEntity neighbourKBE)
        || !(neighbourKBE.getBlockState().getBlock() instanceof IRotate)) {
      cir.setReturnValue(null);
      return;
    }
    if (!RotationPropagator.isConnected(currentTE, neighbourKBE)
        && !RotationPropagator.isConnected(neighbourKBE, currentTE)) {
      cir.setReturnValue(null);
      return;
    }
    cir.setReturnValue(neighbourKBE);
  }

  @Inject(method = "handleRemoved", at = @At("HEAD"), cancellable = true, remap = false)
  private static void compacttunnels$handleRemoved(
      Level level,
      BlockPos pos,
      KineticBlockEntity removedBE,
      CallbackInfo ci) {
    ci.cancel();
    if (level.isClientSide || removedBE == null || removedBE.getTheoreticalSpeed() == 0) {
      return;
    }

    for (BlockPos neighbourPos : potentialNeighbourLocations(level, removedBE)) {
      final BlockState hooked = RotationTunnelHooks.stateFor(level, neighbourPos, pos);
      final BlockEntity chainBE = ChainTunnelHooks.resolve(level, neighbourPos);
      final BlockState neighbourState =
          hooked != null
              ? hooked
              : chainBE != null ? chainBE.getBlockState() : level.getBlockState(neighbourPos);
      if (!(neighbourState.getBlock() instanceof IRotate)) {
        continue;
      }
      final BlockEntity hookedBE =
          hooked == null ? null : RotationTunnelHooks.blockEntityFor(level, neighbourPos, pos);
      final BlockEntity blockEntity =
          hookedBE != null
              ? hookedBE
              : chainBE != null ? chainBE : level.getBlockEntity(neighbourPos);
      if (!(blockEntity instanceof KineticBlockEntity neighbourBE)) {
        continue;
      }
      if (!neighbourBE.hasSource() || !neighbourBE.source.equals(pos)) {
        continue;
      }
      propagateMissingSource(neighbourBE);
    }
  }

  @Inject(method = "propagateMissingSource", at = @At("HEAD"), cancellable = true, remap = false)
  private static void compacttunnels$propagateMissingSource(
      KineticBlockEntity updateTE, CallbackInfo ci) {
    ci.cancel();
    final List<KineticBlockEntity> potentialNewSources = new ArrayList<>();
    final List<KineticBlockEntity> frontier = new ArrayList<>();
    frontier.add(updateTE);
    final BlockPos missingSource = updateTE.hasSource() ? updateTE.source : null;

    while (!frontier.isEmpty()) {
      final KineticBlockEntity currentBE = frontier.remove(0);
      currentBE.removeSource();
      currentBE.sendData();

      for (KineticBlockEntity neighbourBE : getConnectedNeighbours(currentBE)) {
        if (neighbourBE.getBlockPos().equals(missingSource)) {
          continue;
        }
        if (!neighbourBE.hasSource()) {
          continue;
        }
        if (!neighbourBE.source.equals(currentBE.getBlockPos())) {
          potentialNewSources.add(neighbourBE);
          continue;
        }
        if (neighbourBE.isSource()) {
          potentialNewSources.add(neighbourBE);
        }
        frontier.add(neighbourBE);
      }
    }

    for (KineticBlockEntity newSource : potentialNewSources) {
      if (newSource.hasSource() || newSource.isSource()) {
        propagateNewSource(newSource);
        return;
      }
    }
  }

  private static List<BlockPos> potentialNeighbourLocations(
      Level level, KineticBlockEntity be) {
    final List<BlockPos> neighbours = new ArrayList<>();
    final BlockPos blockPos = be.getBlockPos();
    if (!level.isLoaded(blockPos)) {
      return neighbours;
    }
    for (Direction facing : Direction.values()) {
      final BlockPos relative = blockPos.relative(facing);
      if (level.isLoaded(relative)) {
        neighbours.add(relative);
      }
    }
    final BlockState blockState = be.getBlockState();
    if (!(blockState.getBlock() instanceof IRotate block)) {
      return neighbours;
    }
    return be.addPropagationLocations(block, blockState, neighbours);
  }
}
