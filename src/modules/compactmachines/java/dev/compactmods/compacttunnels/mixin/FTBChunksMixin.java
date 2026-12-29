package dev.compactmods.compacttunnels.mixin;

import dev.architectury.networking.NetworkManager;
import dev.compactmods.compacttunnels.modules.compactmachines.RoomGroup;
import dev.compactmods.compacttunnels.modules.compactmachines.RoomGroupOps;
import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.FTBChunksExpected;
import dev.ftb.mods.ftbchunks.data.ChunkSyncInfo;
import dev.ftb.mods.ftbchunks.data.ChunkTeamDataImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftbchunks.net.SendManyChunksPacket;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(FTBChunks.class)
public abstract class FTBChunksMixin {
  @Overwrite
  private void transferClaims(
      ChunkTeamDataImpl transferFrom,
      ChunkTeamDataImpl transferTo,
      Collection<ClaimedChunkImpl> chunksToTransfer) {
    final CommandSourceStack sourceStack =
        ClaimedChunkManagerImpl.getInstance().getMinecraftServer().createCommandSourceStack();
    final ClaimedChunkManagerImpl manager = ClaimedChunkManagerImpl.getInstance();

    final String fromName = transferFrom.getTeam().getShortName();
    final String toName = transferTo.getTeam().getShortName();

    transferFrom.clearClaimCaches();
    transferTo.clearClaimCaches();

    final int nChunks = transferTo.getClaimedChunks().size();

    final Map<ResourceKey<Level>, List<ChunkSyncInfo>> chunksToSend = new HashMap<>();
    final Map<ResourceKey<Level>, List<ChunkSyncInfo>> chunksToUnclaim = new HashMap<>();
    int transferred = 0;
    int unclaimed = 0;
    final long now = System.currentTimeMillis();

    FTBChunks.LOGGER.info(
        "attempting to transfer {} chunks from {} to {}",
        chunksToTransfer.size(),
        fromName,
        toName);

    final Set<ChunkDimPos> processed = new HashSet<>();
    for (ClaimedChunkImpl chunk : chunksToTransfer) {
      if (!processed.add(chunk.getPos())) {
        continue;
      }

      final RoomGroup group = RoomGroupOps.groupAt(manager, chunk.getPos());
      final List<ClaimedChunkImpl> batch =
          group == null ? List.of(chunk) : RoomGroupOps.groupChunks(manager, chunk);
      for (ClaimedChunkImpl member : batch) {
        processed.add(member.getPos());
      }

      final int cost = group == null ? 1 : Math.max(0, group.claimCost());
      if (RoomGroupOps.computeCost(manager, transferTo.getClaimedChunks(), false) + cost
          > transferTo.getMaxClaimChunks()) {
        for (ClaimedChunkImpl member : batch) {
          final ChunkDimPos cdp = member.getPos();
          member.unclaim(sourceStack, false);
          chunksToUnclaim
              .computeIfAbsent(cdp.dimension(), s -> new ArrayList<>())
              .add(ChunkSyncInfo.create(now, cdp.x(), cdp.z(), null));
          unclaimed++;
        }
      } else {
        for (ClaimedChunkImpl member : batch) {
          final ChunkDimPos cdp = member.getPos();
          member.setTeamData(transferTo);
          chunksToSend
              .computeIfAbsent(cdp.dimension(), s -> new ArrayList<>())
              .add(ChunkSyncInfo.create(now, cdp.x(), cdp.z(), member));
          transferred++;
        }
      }

      for (ClaimedChunkImpl member : batch) {
        if (member.isForceLoaded()) {
          final ChunkDimPos cdp = member.getPos();
          final ServerLevel level = manager.getMinecraftServer().getLevel(cdp.dimension());
          if (level != null) {
            FTBChunksExpected.addChunkToForceLoaded(
                level, FTBChunks.MOD_ID, transferFrom.getTeamId(), cdp.x(), cdp.z(), false);
            if (member.isActuallyForceLoaded()) {
              FTBChunksExpected.addChunkToForceLoaded(
                  level, FTBChunks.MOD_ID, transferTo.getTeamId(), cdp.x(), cdp.z(), true);
            }
          }
        }
      }
    }

    transferFrom.updateLimits();
    transferTo.updateLimits();

    if (transferred > 0 || unclaimed > 0) {
      chunksToSend.forEach(
          (dimension, chunkPackets) -> {
            if (!chunkPackets.isEmpty()) {
              new SendManyChunksPacket(dimension, transferTo.getTeamId(), chunkPackets)
                  .sendToAll(sourceStack.getServer(), transferTo);
            }
          });

      chunksToUnclaim.forEach(
          (dimension, chunkPackets) -> {
            if (!chunkPackets.isEmpty()) {
              NetworkManager.sendToPlayers(
                  sourceStack.getServer().getPlayerList().getPlayers(),
                  new SendManyChunksPacket(dimension, Util.NIL_UUID, chunkPackets));
            }
          });
    }

    FTBChunks.LOGGER.info(
        "Transferred {} chunks from {} ({}) to {} ({})",
        transferred,
        transferFrom,
        fromName,
        transferTo,
        toName);
    FTBChunks.LOGGER.info(
        "Unclaimed {} chunks for {} ({}) due to claim limits", unclaimed, transferFrom, fromName);
    FTBChunks.LOGGER.info(
        "Team {} had {} claimed chunks, now has {}", toName, nChunks, nChunks + transferred);
  }
}
