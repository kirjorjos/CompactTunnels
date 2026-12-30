package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.simibubi.create.content.logistics.packagePort.PackagePortTarget")
public abstract class PackagePortTargetMixin {
  @Redirect(
      method = "be",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/LevelAccessor;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"),
      remap = false)
  private BlockEntity compacttunnels$resolve(LevelAccessor level, BlockPos pos) {
    if (level instanceof Level realLevel) {
      final BlockEntity resolved = ChainTunnelHooks.resolve(realLevel, pos);
      if (resolved != null) {
        return resolved;
      }
    }
    return level.getBlockEntity(pos);
  }
}
