package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelHooks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorRidingHandler")
public abstract class ChainConveyorRidingHandlerMixin {
  @Redirect(
      method = {"embark", "clientTick", "updateTargetPosition"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/multiplayer/ClientLevel;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"),
      remap = false)
  private static BlockEntity compacttunnels$resolve(ClientLevel level, BlockPos pos) {
    final BlockEntity resolved = ChainTunnelHooks.resolve(level, pos);
    return resolved != null ? resolved : level.getBlockEntity(pos);
  }
}
