package dev.compactmods.compacttunnels.modules.compactmachines;

import dev.compactmods.compacttunnels.common.TunnelConstants;
import dev.compactmods.machines.api.CompactMachines;
import dev.compactmods.machines.api.dimension.CompactDimension;
import dev.compactmods.machines.api.dimension.MissingDimensionException;
import dev.compactmods.machines.api.room.RoomInstance;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import javax.annotation.Nullable;

public final class RoomChunkGroups {
  private static final ConcurrentHashMap<ChunkDimPos, Optional<RoomGroup>> CACHE =
      new ConcurrentHashMap<>();

  private RoomChunkGroups() {}

  public static Optional<RoomGroup> findGroup(ServerLevel level, ChunkPos pos) {
    if (!CompactDimension.isLevelCompact(level)) {
      return Optional.empty();
    }

    final ChunkDimPos key = new ChunkDimPos(level.dimension(), pos.x, pos.z);
    return CACHE.computeIfAbsent(key, ignored -> resolve(level, pos, key));
  }

  private static Optional<RoomGroup> resolve(ServerLevel level, ChunkPos pos, ChunkDimPos key) {
    final var chunkManager = CompactMachines.chunkManager();
    if (chunkManager == null) {
      return Optional.empty();
    }

    final Optional<String> code = chunkManager.findRoomByChunk(pos);
    if (code.isEmpty()) {
      return Optional.empty();
    }

    final Optional<RoomInstance> room = CompactMachines.room(level.getServer(), code.get());
    if (room.isEmpty()) {
      return Optional.empty();
    }

    final Optional<RoomGroup> group = groupForRoom(room.get());
    if (group.isEmpty() || !group.get().chunks().contains(key)) {
      return Optional.empty();
    }
    return group;
  }

  public static Optional<RoomGroup> groupForRoom(RoomInstance room) {
    final Set<ChunkDimPos> chunks =
        room.boundaries()
            .innerChunkPositions()
            .map(chunk -> new ChunkDimPos(room.levelKey(), chunk.x, chunk.z))
            .collect(Collectors.toUnmodifiableSet());
    if (chunks.isEmpty()) {
      return Optional.empty();
    }

    final ResourceLocation id =
        ResourceLocation.tryBuild(TunnelConstants.MOD_ID, "room/" + sanitize(room.code()));
    if (id == null) {
      return Optional.empty();
    }

    final AABB outer = room.boundaries().outerBounds();
    final int minX = Mth.floor(outer.minX);
    final int maxX = Mth.floor(outer.maxX);
    final int minZ = Mth.floor(outer.minZ);
    final int maxZ = Mth.floor(outer.maxZ);
    final int width = maxX - minX;
    final int depth = maxZ - minZ;
    if (width <= 0 || depth <= 0) {
      return Optional.empty();
    }
    final RoomGroupDisplay display =
        new RoomGroupDisplay(minX + width / 2, minZ + depth / 2, width, depth);
    return Optional.of(new RoomGroup(id, chunks, display));
  }

  public static void invalidate(MinecraftServer server) {
    ServerLevel compact;
    try {
      compact = CompactDimension.forServer(server);
    } catch (MissingDimensionException ignored) {
      return;
    }

    CACHE.keySet().removeIf(key -> key.dimension().equals(compact.dimension()));
  }

  public static void clear() {
    CACHE.clear();
  }

  private static String sanitize(String roomCode) {
    return roomCode.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
  }
}
