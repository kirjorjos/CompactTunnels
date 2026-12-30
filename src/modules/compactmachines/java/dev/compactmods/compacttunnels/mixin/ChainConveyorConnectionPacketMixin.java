package dev.compactmods.compacttunnels.mixin;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorConnectionPacket")
public abstract class ChainConveyorConnectionPacketMixin {
  @Shadow @Final private BlockPos targetPos;
  @Shadow @Final private ItemStack chain;
  @Shadow @Final private boolean connect;

  @Inject(
      method =
          "applySettings(Lnet/minecraft/server/level/ServerPlayer;Lcom/simibubi/create/content/kinetics/chainConveyor/ChainConveyorBlockEntity;)V",
      at = @At("HEAD"),
      cancellable = true,
      remap = false)
  private void compacttunnels$validate(
      ServerPlayer player, ChainConveyorBlockEntity source, CallbackInfo ci) {
    if (!ChainTunnelHooks.validateServerPacket(player, source, targetPos, chain, connect)) {
      ci.cancel();
    }
  }

  @Redirect(
      method = "applySettings",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"),
      remap = false)
  private BlockEntity compacttunnels$resolve(Level level, BlockPos pos) {
    final BlockEntity resolved = ChainTunnelHooks.resolve(level, pos);
    return resolved != null ? resolved : level.getBlockEntity(pos);
  }
}
