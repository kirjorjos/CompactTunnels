package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.client.ClientRoomGroups;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FTBChunksClient.class)
public abstract class FTBChunksClientMixin {
  @Inject(method = "loggedOut", at = @At("HEAD"))
  private void compacttunnels$loggedOut(@Nullable LocalPlayer player, CallbackInfo callback) {
    ClientRoomGroups.saveAllAndClear();
  }
}
