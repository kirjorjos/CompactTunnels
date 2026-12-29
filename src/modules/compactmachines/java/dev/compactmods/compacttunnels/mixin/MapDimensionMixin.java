package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.client.ClientRoomGroups;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.client.map.WaypointImpl;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MapDimension.class)
public abstract class MapDimensionMixin {
  @Inject(method = "writeData", at = @At("TAIL"))
  private void compacttunnels$writeData(
      List<WaypointImpl> waypoints, List<MapRegion> regionList, CallbackInfo callback) {
    ClientRoomGroups.save((MapDimension) (Object) this);
  }
}
