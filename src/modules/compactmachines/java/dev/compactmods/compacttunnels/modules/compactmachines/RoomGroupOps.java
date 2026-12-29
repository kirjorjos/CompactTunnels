package dev.compactmods.compacttunnels.modules.compactmachines;

import dev.compactmods.machines.api.dimension.CompactDimension;
import dev.compactmods.machines.api.dimension.MissingDimensionException;
import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.data.ChunkTeamDataImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

public final class RoomGroupOps {
  private RoomGroupOps() {}

  @Nullable
  public static RoomGroup groupAt(ChunkDimPos pos) {
    return groupAt(ClaimedChunkManagerImpl.getInstance(), pos);
  }

  @Nullable
  public static RoomGroup groupAt(@Nullable ClaimedChunkManagerImpl manager, ChunkDimPos pos) {
    if (manager == null) {
      return null;
    }

    final MinecraftServer server = manager.getMinecraftServer();
    if (server == null) {
      return null;
    }

    final ServerLevel level = server.getLevel(pos.dimension());
    if (level == null) {
      return null;
    }

    return RoomChunkGroups.findGroup(level, pos.chunkPos()).orElse(null);
  }

  @Nullable
  public static RoomGroup groupAt(ClaimedChunkImpl chunk) {
    return groupAt(chunk.getTeamData().getManager(), chunk.getPos());
  }

  public static List<ClaimedChunkImpl> groupChunks(
      ClaimedChunkManagerImpl manager, ClaimedChunkImpl chunk) {
    final RoomGroup group = groupAt(manager, chunk.getPos());
    if (group == null) {
      return List.of(chunk);
    }

    final List<ClaimedChunkImpl> result = new ArrayList<>();
    for (ChunkDimPos pos : group.chunks()) {
      final ClaimedChunkImpl member = manager.getChunk(pos);
      if (member != null && member.getTeamData() == chunk.getTeamData()) {
        result.add(member);
      }
    }
    if (!result.contains(chunk)) {
      result.add(chunk);
    }
    return result;
  }

  public static int claimCost(ChunkTeamData teamData) {
    return computeCost(teamData.getClaimedChunks(), false);
  }

  public static int forceLoadCost(ChunkTeamData teamData) {
    return computeCost(teamData.getForceLoadedChunks(), true);
  }

  public static int computeCost(Collection<? extends ClaimedChunk> chunks, boolean loadCost) {
    final ClaimedChunkManagerImpl manager = ClaimedChunkManagerImpl.getInstance();
    final Set<ResourceLocation> countedGroups = new HashSet<>();
    int total = 0;
    for (ClaimedChunk chunk : chunks) {
      final RoomGroup group = groupAt(manager, chunk.getPos());
      if (group != null) {
        if (countedGroups.add(group.id())) {
          total += Math.max(0, loadCost ? group.loadCost() : group.claimCost());
        }
      } else {
        total++;
      }
    }
    return total;
  }

  public static int claimCost(ClaimedChunkManagerImpl manager, ChunkTeamDataImpl teamData) {
    return computeCost(manager, teamData.getClaimedChunks(), false);
  }

  public static int forceLoadCost(ClaimedChunkManagerImpl manager, ChunkTeamDataImpl teamData) {
    return computeCost(manager, teamData.getForceLoadedChunks(), true);
  }

  public static int computeCost(
      ClaimedChunkManagerImpl manager,
      Collection<? extends ClaimedChunk> chunks,
      boolean loadCost) {
    final Set<ResourceLocation> countedGroups = new HashSet<>();
    int total = 0;
    for (ClaimedChunk chunk : chunks) {
      final RoomGroup group = groupAt(manager, chunk.getPos());
      if (group != null) {
        if (countedGroups.add(group.id())) {
          total += Math.max(0, loadCost ? group.loadCost() : group.claimCost());
        }
      } else {
        total++;
      }
    }
    return total;
  }

  public static void syncGroup(@Nullable MinecraftServer server, RoomGroup group) {
    if (server == null || server.getPlayerList().getPlayers().isEmpty()) {
      return;
    }

    final ResourceKey<Level> dimension = group.chunks().iterator().next().dimension();
    PacketDistributor.sendToAllPlayers(
        new RoomGroupSyncPayload(
            dimension, false, List.of(SyncedRoomGroup.from(group))));
  }

  public static void syncSnapshot(
      @Nullable MinecraftServer server, @Nullable ServerPlayer target) {
    if (server == null) {
      return;
    }

    if (target == null && server.getPlayerList().getPlayers().isEmpty()) {
      return;
    }

    final ResourceKey<Level> dimension = compactDimension(server);
    if (dimension == null) {
      return;
    }

    final var registrar = dev.compactmods.machines.api.CompactMachines.roomRegistrar(server);
    final Set<RoomGroup> groups = new LinkedHashSet<>();
    if (registrar != null) {
      registrar
          .allRooms()
          .forEach(room -> RoomChunkGroups.groupForRoom(room).ifPresent(groups::add));
    }

    final List<SyncedRoomGroup> synced = groups.stream().map(SyncedRoomGroup::from).toList();
    final RoomGroupSyncPayload payload =
        new RoomGroupSyncPayload(dimension, true, synced);
    if (target != null) {
      PacketDistributor.sendToPlayer(target, payload);
    } else {
      PacketDistributor.sendToAllPlayers(payload);
    }
  }

  public static void onPlayerLogin(ServerPlayer player) {
    syncSnapshot(player.server, player);
  }

  @Nullable
  private static ResourceKey<Level> compactDimension(MinecraftServer server) {
    try {
      return CompactDimension.forServer(server).dimension();
    } catch (MissingDimensionException ignored) {
      return null;
    }
  }
}
