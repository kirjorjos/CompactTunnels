package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelHooks;
import dev.compactmods.machines.machine.block.BoundCompactMachineBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
    targets = "com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorConnectionHandler")
public abstract class ChainConveyorConnectionHandlerMixin {
  @Shadow private static BlockPos firstPos;
  @Shadow private static ResourceKey<Level> firstDim;
  @Unique private static BlockPos compacttunnels$specialPos;
  @Unique private static ResourceKey<Level> compacttunnels$specialDim;

  @Inject(method = "onItemUsedOnBlock", at = @At("HEAD"), cancellable = true, remap = false)
  private static void compacttunnels$beforeClick(
      net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event,
      CallbackInfo ci) {
    final ChainTunnelHooks.SelectionState state = new ChainTunnelHooks.SelectionState();
    state.firstPos = firstPos;
    state.firstDim = firstDim;
    state.specialPos = compacttunnels$specialPos;
    state.specialDim = compacttunnels$specialDim;
    final boolean handled = ChainTunnelHooks.handleClick(event, state);
    if (state.changed) {
      firstPos = state.firstPos;
      firstDim = state.firstDim;
      compacttunnels$specialPos = state.specialPos;
      compacttunnels$specialDim = state.specialDim;
    }
    if (handled) {
      ci.cancel();
    }
  }

  @Inject(method = "onRightClick", at = @At("HEAD"), cancellable = true, remap = false)
  private static void compacttunnels$preserveMachineSelection(CallbackInfoReturnable<Boolean> cir) {
    if (firstPos == null) {
      return;
    }
    final Minecraft mc = Minecraft.getInstance();
    if (mc.player == null
        || mc.level == null
        || mc.player.isShiftKeyDown()
        || !mc.player.getMainHandItem().is(Items.CHAIN)) {
      return;
    }
    if (mc.hitResult instanceof BlockHitResult hit
        && mc.level.getBlockEntity(hit.getBlockPos()) instanceof BoundCompactMachineBlockEntity) {
      cir.setReturnValue(false);
    }
  }

  @Redirect(
      method = "onRightClick",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/multiplayer/ClientLevel;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"),
      remap = false)
  private static BlockEntity compacttunnels$resolveClient(ClientLevel level, BlockPos pos) {
    final BlockEntity resolved = ChainTunnelHooks.resolve(level, pos);
    return resolved != null ? resolved : level.getBlockEntity(pos);
  }

  @Redirect(
      method = {"onItemUsedOnBlock", "clientTick"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"),
      remap = false)
  private static BlockEntity compacttunnels$resolve(Level level, BlockPos pos) {
    final BlockEntity resolved = ChainTunnelHooks.resolve(level, pos);
    return resolved != null ? resolved : level.getBlockEntity(pos);
  }
}
