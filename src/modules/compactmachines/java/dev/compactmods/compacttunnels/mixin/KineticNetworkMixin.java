package dev.compactmods.compacttunnels.mixin;

import com.simibubi.create.content.kinetics.KineticNetwork;
import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelHooks;
import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelKinetics;
import dev.compactmods.compacttunnels.modules.compactmachines.RotationTunnelBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KineticNetwork.class)
public abstract class KineticNetworkMixin {
  @Redirect(
      method = {"calculateCapacity", "calculateStress"},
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

  @Inject(method = "calculateCapacity", at = @At("RETURN"), cancellable = true, remap = false)
  private void compacttunnels$calculateCapacity(CallbackInfoReturnable<Float> cir) {
    final KineticNetwork self = (KineticNetwork) (Object) this;
    final float extra =
        RotationTunnelBridge.extraCapacity(self) + ChainTunnelKinetics.extraCapacity(self);
    if (extra != 0) {
      cir.setReturnValue(cir.getReturnValueF() + extra);
    }
  }

  @Inject(method = "calculateStress", at = @At("RETURN"), cancellable = true, remap = false)
  private void compacttunnels$calculateStress(CallbackInfoReturnable<Float> cir) {
    final KineticNetwork self = (KineticNetwork) (Object) this;
    final float extra =
        RotationTunnelBridge.extraStress(self) + ChainTunnelKinetics.extraStress(self);
    if (extra != 0) {
      cir.setReturnValue(cir.getReturnValueF() + extra);
    }
  }
}
