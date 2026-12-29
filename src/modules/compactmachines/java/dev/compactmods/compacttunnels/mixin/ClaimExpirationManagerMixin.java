package dev.compactmods.compacttunnels.mixin;

import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.data.ClaimExpirationManager;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftbchunks.data.ChunkSyncInfo;
import dev.ftb.mods.ftbchunks.net.SendManyChunksPacket;
import dev.compactmods.compacttunnels.modules.compactmachines.RoomGroupOps;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftbteams.data.ServerTeam;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ClaimExpirationManager.class)
public abstract class ClaimExpirationManagerMixin {
  @Shadow
  private static void unclaimChunk(
      long now,
      ClaimedChunk chunk,
      Map<ResourceKey<Level>, List<ChunkSyncInfo>> toSync,
      CommandSourceStack sourceStack) {
    throw new AssertionError();
  }

  @Shadow
  private static void unloadChunk(
      long now,
      ClaimedChunk chunk,
      Map<ResourceKey<Level>, List<ChunkSyncInfo>> toSync,
      CommandSourceStack sourceStack) {
    throw new AssertionError();
  }

  @Shadow
  private static void syncChunks(
      Map<ResourceKey<Level>, List<ChunkSyncInfo>> toSync, MinecraftServer server, UUID teamId) {
    throw new AssertionError();
  }

  @Overwrite
  private void checkForIdleTeams(
      MinecraftServer server, final long now, Map<UUID, Collection<ClaimedChunk>> chunkMap) {
    final long maxClaim = (long) (FTBChunksWorldConfig.MAX_IDLE_DAYS_BEFORE_UNCLAIM.get() * 86_400_000L);
    final long maxForce = (long) (FTBChunksWorldConfig.MAX_IDLE_DAYS_BEFORE_UNFORCE.get() * 86_400_000L);

    if (maxClaim == 0L && maxForce == 0L) {
      return;
    }

    final List<ClaimedChunk> expiredClaims = new ArrayList<>();
    final List<ClaimedChunk> expiredForceloads = new ArrayList<>();

    chunkMap.forEach(
        (id, chunks) -> {
          final List<ClaimedChunk> toExpireClaims = new ArrayList<>();
          final List<ClaimedChunk> toExpireForce = new ArrayList<>();
          final Set<ChunkDimPos> seenClaims = new HashSet<>();
          final Set<ChunkDimPos> seenForce = new HashSet<>();
          chunks.forEach(
              cc -> {
                final ChunkTeamData teamData = cc.getTeamData();
                final boolean idleClaims =
                    maxClaim > 0
                        && now - teamData.getLastLoginTime() > maxClaim
                        && teamData.getTeam().getOnlineMembers().isEmpty();
                final boolean idleForce =
                    maxForce > 0
                        && cc.isForceLoaded()
                        && now - teamData.getLastLoginTime() > maxForce
                        && teamData.getTeam().getOnlineMembers().isEmpty();
                if (idleClaims) {
                  for (ClaimedChunkImpl member :
                      RoomGroupOps.groupChunks(
                          ClaimedChunkManagerImpl.getInstance(), (ClaimedChunkImpl) cc)) {
                    if (seenClaims.add(member.getPos())) {
                      toExpireClaims.add(member);
                    }
                  }
                }
                if (idleForce) {
                  for (ClaimedChunkImpl member :
                      RoomGroupOps.groupChunks(
                          ClaimedChunkManagerImpl.getInstance(), (ClaimedChunkImpl) cc)) {
                    if (member.isForceLoaded() && seenForce.add(member.getPos())) {
                      toExpireForce.add(member);
                    }
                  }
                }
              });
          if (!toExpireClaims.isEmpty()) {
            FTBChunks.LOGGER.info(
                "all chunk claims for team {} have expired due to team inactivity; unclaiming {} chunks",
                id.toString(),
                toExpireClaims.size());
            expiredClaims.addAll(toExpireClaims);
          }
          if (!toExpireForce.isEmpty()) {
            FTBChunks.LOGGER.info(
                "all forceloads for team {} have expired due to team inactivity; unforcing {} chunks",
                id.toString(),
                toExpireForce.size());
            expiredForceloads.addAll(toExpireForce);
          }
        });

    final CommandSourceStack sourceStack = server.createCommandSourceStack();
    final Map<ResourceKey<Level>, List<ChunkSyncInfo>> toSync = new HashMap<>();

    if (!expiredForceloads.isEmpty()) {
      expiredForceloads.forEach(cc -> unloadChunk(now, cc, toSync, sourceStack));
    }
    if (!expiredClaims.isEmpty()) {
      expiredClaims.forEach(cc -> unclaimChunk(now, cc, toSync, sourceStack));
    }
    if (!toSync.isEmpty()) {
      syncChunks(toSync, server, net.minecraft.Util.NIL_UUID);
    }
  }

  @Overwrite
  private void checkForTemporaryClaims(
      MinecraftServer server, final long now, Map<UUID, Collection<ClaimedChunk>> chunkMap) {
    chunkMap.forEach(
        (teamId, chunks) -> {
          final List<ClaimedChunk> expired =
              chunks.stream()
                  .filter(cc -> cc.isForceLoaded() && cc.hasForceLoadExpired(now))
                  .toList();
          if (!expired.isEmpty()) {
            final ChunkTeamData teamData = expired.get(0).getTeamData();
            final CommandSourceStack sourceStack = server.createCommandSourceStack();
            final Map<ResourceKey<Level>, List<ChunkSyncInfo>> toSync = new HashMap<>();
            final Set<ChunkDimPos> seen = new HashSet<>();
            expired.forEach(
                cc -> {
                  for (ClaimedChunkImpl member :
                      RoomGroupOps.groupChunks(
                          ClaimedChunkManagerImpl.getInstance(), (ClaimedChunkImpl) cc)) {
                    if (member.isForceLoaded() && seen.add(member.getPos())) {
                      FTBChunks.LOGGER.info(
                          "un-forceloading chunk {} - expiry time {} passed",
                          member,
                          member.getForceLoadExpiryTime());
                      unloadChunk(now, member, toSync, sourceStack);
                    }
                  }
                });
            syncChunks(toSync, server, teamData.getTeam().getId());
          }
        });
  }
}
