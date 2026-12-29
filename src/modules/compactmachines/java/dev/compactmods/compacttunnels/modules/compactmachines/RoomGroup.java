package dev.compactmods.compacttunnels.modules.compactmachines;

import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

public record RoomGroup(ResourceLocation id, Set<ChunkDimPos> chunks, RoomGroupDisplay display) {
  public int claimCost() {
    return 1;
  }

  public int loadCost() {
    return 1;
  }
}
