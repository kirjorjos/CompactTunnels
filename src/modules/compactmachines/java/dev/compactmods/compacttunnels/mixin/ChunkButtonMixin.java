package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.client.ChunkButtonAccess;
import dev.compactmods.compacttunnels.client.ClientRoomGroups;
import dev.compactmods.compacttunnels.client.MapChunkAccess;
import dev.ftb.mods.ftbchunks.client.map.MapChunk;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.ui.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "dev.ftb.mods.ftbchunks.client.gui.ChunkScreenPanel$ChunkButton")
public abstract class ChunkButtonMixin implements ChunkButtonAccess {
  @Shadow private XZ chunkPos;
  @Shadow private MapChunk chunk;

  @Override
  public XZ compacttunnels$chunkPos() {
    return chunkPos;
  }

  @Inject(method = "drawBackground", at = @At("HEAD"), cancellable = true)
  private void compacttunnels$drawGroupTileElsewhere(
      GuiGraphics graphics, Theme theme, int x, int y, int w, int h, CallbackInfo ci) {
    if (chunk == null) {
      return;
    }
    final MapChunkAccess access = (MapChunkAccess) chunk;
    final var groupId =
        ClientRoomGroups.groupIdFor(
            access.compacttunnels$dimensionObject(), new ChunkPos(chunkPos.x(), chunkPos.z()));
    if (groupId != null) {
      ci.cancel();
    }
  }
}
