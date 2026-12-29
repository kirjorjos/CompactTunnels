package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.modules.compactmachines.RoomChunkGroups;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClaimedChunkManagerImpl.class)
public abstract class ClaimedChunkManagerImplMixin {
  @Inject(method = "shutdown", at = @At("HEAD"))
  private static void compacttunnels$shutdown(CallbackInfo ci) {
    RoomChunkGroups.clear();
  }
}
