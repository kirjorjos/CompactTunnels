package dev.compactmods.compacttunnels.mixin;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelHooks;
import dev.compactmods.compacttunnels.modules.compactmachines.RotationTunnelHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GeneratingKineticBlockEntity.class)
public abstract class GeneratingKineticBlockEntityMixin {
  @Redirect(
      method = "setSource",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"),
      remap = false)
  private BlockEntity compacttunnels$resolve(Level level, BlockPos pos) {
    final GeneratingKineticBlockEntity self = (GeneratingKineticBlockEntity) (Object) this;
    final BlockEntity rotation =
        RotationTunnelHooks.blockEntityFor(level, pos, self.getBlockPos());
    if (rotation != null) {
      return rotation;
    }
    final BlockEntity chain = ChainTunnelHooks.resolve(level, pos);
    return chain != null ? chain : level.getBlockEntity(pos);
  }
}
