package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.simibubi.create.foundation.block.IBE")
public interface IBEMixin {
  @Inject(method = "getBlockEntity", at = @At("HEAD"), cancellable = true, remap = false)
  private void compacttunnels$resolve(
      BlockGetter world, BlockPos pos, CallbackInfoReturnable<BlockEntity> cir) {
    if (world instanceof Level level) {
      final BlockEntity resolved = ChainTunnelHooks.resolve(level, pos);
      if (resolved != null) {
        cir.setReturnValue(resolved);
      }
    }
  }
}
