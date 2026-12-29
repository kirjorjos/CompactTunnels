package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.client.ClientRoomGroups;
import dev.compactmods.compacttunnels.client.MapChunkAccess;
import dev.ftb.mods.ftbchunks.client.map.MapChunk;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.data.ChunkSyncInfo;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import java.util.Date;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MapChunk.class)
public abstract class MapChunkMixin implements MapChunkAccess {
  @Shadow private MapRegion region;
  @Shadow private Team team;
  @Shadow private MapChunk.DateInfo dateInfo;

  @Shadow
  public abstract XZ getActualPos();

  @Overwrite
  public void updateFromServer(Date now, ChunkSyncInfo packet, UUID teamId) {
    team = FTBTeamsAPI.api().getClientManager().getTeamByID(teamId).orElse(null);
    dateInfo = packet.getDateInfo(team != null, now.getTime());
    region.update(false);

    ClientRoomGroups.onChunkUpdated(
        region.dimension, getActualPos(), team, dateInfo, packet.claimed(), packet.forceLoaded());

    final XZ actual = getActualPos();
    MapManager.getInstance()
        .ifPresent(
            mgr ->
                mgr.addPendingUpdateEvent(
                    team, actual.dim(region.dimension.dimension), dateInfo));
  }

  @Inject(method = "connects", at = @At("HEAD"), cancellable = true)
  private void compacttunnels$connects(
      MapChunk other, CallbackInfoReturnable<Boolean> callback) {
    if (other == null) {
      return;
    }

    final ResourceLocation own =
        ClientRoomGroups.groupIdFor(region.dimension, chunkPos((MapChunk) (Object) this));
    if (own == null) {
      return;
    }

    final ResourceLocation theirs =
        ClientRoomGroups.groupIdFor(
            ((MapChunkAccess) other).compacttunnels$dimensionObject(), chunkPos(other));
    if (own.equals(theirs)) {
      callback.setReturnValue(true);
    }
  }

  @Override
  public MapDimension compacttunnels$dimensionObject() {
    return region.dimension;
  }

  private static ChunkPos chunkPos(MapChunk chunk) {
    final XZ pos = chunk.getActualPos();
    return new ChunkPos(pos.x(), pos.z());
  }
}
