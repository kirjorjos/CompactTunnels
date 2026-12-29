package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.modules.compactmachines.RoomGroup;
import dev.compactmods.compacttunnels.modules.compactmachines.RoomGroupOps;
import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.api.event.ClaimedChunkEvent;
import dev.ftb.mods.ftbchunks.data.ChunkTeamDataImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftbchunks.net.SendGeneralDataPacket;
import dev.ftb.mods.ftbchunks.util.DimensionFilter;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftbteams.api.Team;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ChunkTeamDataImpl.class)
public abstract class ChunkTeamDataImplMixin {
  @Shadow private ClaimedChunkManagerImpl manager;
  @Shadow private Team team;

  @Shadow
  public abstract Collection<ClaimedChunkImpl> getClaimedChunks();

  @Shadow
  public abstract Collection<ClaimedChunkImpl> getForceLoadedChunks();

  @Shadow
  public abstract int getMaxClaimChunks();

  @Shadow
  public abstract int getMaxForceLoadChunks();

  @Shadow
  public abstract void markDirty();

  @Overwrite
  public ClaimResult claim(CommandSourceStack source, ChunkDimPos pos, boolean checkOnly) {
    if (manager.getChunk(pos) != null) {
      return ClaimResult.StandardProblem.ALREADY_CLAIMED;
    } else if (!DimensionFilter.isDimensionOK(pos.dimension())) {
      return ClaimResult.StandardProblem.DIMENSION_FORBIDDEN;
    }

    final RoomGroup group = RoomGroupOps.groupAt(manager, pos);
    final Set<ChunkDimPos> targets = group == null ? Set.of(pos) : group.chunks();
    final List<ClaimedChunkImpl> newChunks = new ArrayList<>();
    ClaimedChunkImpl requested = null;
    boolean groupAlreadyClaimed = false;

    for (ChunkDimPos target : targets) {
      final ClaimedChunkImpl existing = manager.getChunk(target);
      if (existing != null) {
        if (existing.getTeamData() != (ChunkTeamDataImpl) (Object) this) {
          return ClaimResult.StandardProblem.NOT_OWNER;
        }
        groupAlreadyClaimed = true;
        if (target.equals(pos)) {
          return ClaimResult.StandardProblem.ALREADY_CLAIMED;
        }
        continue;
      } else if (!DimensionFilter.isDimensionOK(target.dimension())) {
        return ClaimResult.StandardProblem.DIMENSION_FORBIDDEN;
      }

      final ClaimedChunkImpl newChunk = new ClaimedChunkImpl((ChunkTeamDataImpl) (Object) this, target);
      newChunks.add(newChunk);
      if (target.equals(pos)) {
        requested = newChunk;
      }
    }
    if (requested == null) {
      requested = newChunks.getFirst();
    }

    final int additionalCost =
        group == null ? 1 : (groupAlreadyClaimed ? 0 : Math.max(0, group.claimCost()));
    if (!team.isServerTeam()
        && RoomGroupOps.computeCost(manager, getClaimedChunks(), false) + additionalCost
            > getMaxClaimChunks()) {
      return ClaimResult.StandardProblem.NOT_ENOUGH_POWER;
    }

    ClaimResult eventResult = null;
    for (ClaimedChunkImpl candidate : newChunks) {
      final ClaimResult result =
          ClaimedChunkEvent.BEFORE_CLAIM.invoker().before(source, candidate).object();
      if (result != null) {
        eventResult = result;
        if (!result.isSuccess()) {
          return result;
        }
      }
    }
    if (checkOnly) {
      return eventResult != null ? eventResult : requested;
    }

    final long now = System.currentTimeMillis();
    for (ClaimedChunkImpl candidate : newChunks) {
      candidate.setClaimedTime(now);
      manager.registerClaim(candidate.getPos(), candidate);
      ClaimedChunkEvent.AFTER_CLAIM.invoker().after(source, candidate);
    }
    markDirty();
    if (group != null) {
      RoomGroupOps.syncGroup(manager.getMinecraftServer(), group);
    }
    SendGeneralDataPacket.send((ChunkTeamData) (Object) this, team.getOnlineMembers());
    return requested;
  }

  @Overwrite
  public ClaimResult unclaim(
      CommandSourceStack source, ChunkDimPos pos, boolean checkOnly, boolean adminOverride) {
    final ClaimedChunkImpl chunk = manager.getChunk(pos);

    if (chunk == null) {
      return ClaimResult.StandardProblem.NOT_CLAIMED;
    } else if (chunk.getTeamData() != (ChunkTeamDataImpl) (Object) this
        && !(adminOverride && source.hasPermission(Commands.LEVEL_GAMEMASTERS))) {
      return ClaimResult.StandardProblem.NOT_OWNER;
    }

    final RoomGroup group = RoomGroupOps.groupAt(manager, pos);
    final Set<ChunkDimPos> targets = group == null ? Set.of(pos) : group.chunks();
    final List<ClaimedChunkImpl> toUnclaim = new ArrayList<>();
    final boolean canAdmin =
        adminOverride && source.hasPermission(Commands.LEVEL_GAMEMASTERS);
    for (ChunkDimPos target : targets) {
      final ClaimedChunkImpl candidate = manager.getChunk(target);
      if (candidate != null && (candidate.getTeamData() == (ChunkTeamDataImpl) (Object) this || canAdmin)) {
        toUnclaim.add(candidate);
      }
    }
    if (!toUnclaim.contains(chunk)) {
      toUnclaim.add(chunk);
    }

    ClaimResult eventResult = null;
    for (ClaimedChunkImpl candidate : toUnclaim) {
      final ClaimResult result =
          ClaimedChunkEvent.BEFORE_UNCLAIM.invoker().before(source, candidate).object();
      if (result != null) {
        eventResult = result;
        if (!result.isSuccess()) {
          return result;
        }
      }
    }
    if (checkOnly) {
      return eventResult != null ? eventResult : chunk;
    }

    for (ClaimedChunkImpl candidate : toUnclaim) {
      candidate.unclaim(source, true);
    }
    markDirty();
    SendGeneralDataPacket.send((ChunkTeamData) (Object) this, team.getOnlineMembers());
    return chunk;
  }

  @Overwrite
  public ClaimResult forceLoad(
      CommandSourceStack source, ChunkDimPos pos, boolean checkOnly, boolean adminOverride) {
    final ClaimedChunkImpl chunk = manager.getChunk(pos);

    if (chunk == null) {
      return ClaimResult.StandardProblem.NOT_CLAIMED;
    } else if (chunk.getTeamData() != (ChunkTeamDataImpl) (Object) this
        && !(adminOverride && source.hasPermission(Commands.LEVEL_GAMEMASTERS))) {
      return ClaimResult.StandardProblem.NOT_OWNER;
    } else if (chunk.isForceLoaded()) {
      return ClaimResult.StandardProblem.ALREADY_LOADED;
    }

    final RoomGroup group = RoomGroupOps.groupAt(manager, pos);
    final Set<ChunkDimPos> targets = group == null ? Set.of(pos) : group.chunks();
    final List<ClaimedChunkImpl> toLoad = new ArrayList<>();
    boolean groupAlreadyLoaded = false;
    final boolean canAdmin =
        adminOverride && source.hasPermission(Commands.LEVEL_GAMEMASTERS);
    for (ChunkDimPos target : targets) {
      final ClaimedChunkImpl candidate = manager.getChunk(target);
      if (candidate == null) {
        return ClaimResult.StandardProblem.NOT_CLAIMED;
      } else if (candidate.getTeamData() != (ChunkTeamDataImpl) (Object) this && !canAdmin) {
        return ClaimResult.StandardProblem.NOT_OWNER;
      }
      if (candidate.isForceLoaded()) {
        groupAlreadyLoaded = true;
      } else {
        toLoad.add(candidate);
      }
    }
    if (!toLoad.contains(chunk)) {
      toLoad.add(chunk);
    }

    final int additionalCost =
        group == null ? 1 : (groupAlreadyLoaded ? 0 : Math.max(0, group.loadCost()));
    if (!team.isServerTeam()
        && RoomGroupOps.computeCost(manager, getForceLoadedChunks(), true) + additionalCost
            > getMaxForceLoadChunks()) {
      return ClaimResult.StandardProblem.NOT_ENOUGH_POWER;
    }

    ClaimResult eventResult = null;
    for (ClaimedChunkImpl candidate : toLoad) {
      final ClaimResult result =
          ClaimedChunkEvent.BEFORE_LOAD.invoker().before(source, candidate).object();
      if (result != null) {
        eventResult = result;
        if (!result.isSuccess()) {
          return result;
        }
      }
    }
    if (checkOnly) {
      return eventResult != null ? eventResult : chunk;
    }

    final long now = System.currentTimeMillis();
    for (ClaimedChunkImpl candidate : toLoad) {
      candidate.setForceLoadedTime(now);
      ClaimedChunkEvent.AFTER_LOAD.invoker().after(source, candidate);
      candidate.getTeamData().markDirty();
      candidate.sendUpdateToAll();
    }
    SendGeneralDataPacket.send((ChunkTeamData) (Object) this, team.getOnlineMembers());
    return chunk;
  }

  @Overwrite
  public ClaimResult unForceLoad(
      CommandSourceStack source, ChunkDimPos pos, boolean checkOnly, boolean adminOverride) {
    final ClaimedChunkImpl chunk = manager.getChunk(pos);

    if (chunk == null) {
      return ClaimResult.StandardProblem.NOT_CLAIMED;
    } else if (chunk.getTeamData() != (ChunkTeamDataImpl) (Object) this
        && !(adminOverride && source.hasPermission(Commands.LEVEL_GAMEMASTERS))) {
      return ClaimResult.StandardProblem.NOT_OWNER;
    } else if (!chunk.isForceLoaded()) {
      return ClaimResult.StandardProblem.NOT_LOADED;
    }

    final RoomGroup group = RoomGroupOps.groupAt(manager, pos);
    final Set<ChunkDimPos> targets = group == null ? Set.of(pos) : group.chunks();
    final List<ClaimedChunkImpl> toUnload = new ArrayList<>();
    final boolean canAdmin =
        adminOverride && source.hasPermission(Commands.LEVEL_GAMEMASTERS);
    for (ChunkDimPos target : targets) {
      final ClaimedChunkImpl candidate = manager.getChunk(target);
      if (candidate != null
          && candidate.isForceLoaded()
          && (candidate.getTeamData() == (ChunkTeamDataImpl) (Object) this || canAdmin)) {
        toUnload.add(candidate);
      }
    }
    if (!toUnload.contains(chunk)) {
      toUnload.add(chunk);
    }

    ClaimResult eventResult = null;
    for (ClaimedChunkImpl candidate : toUnload) {
      final ClaimResult result =
          ClaimedChunkEvent.BEFORE_UNLOAD.invoker().before(source, candidate).object();
      if (result != null) {
        eventResult = result;
        if (!result.isSuccess()) {
          return result;
        }
      }
    }
    if (checkOnly) {
      return eventResult != null ? eventResult : chunk;
    }

    for (ClaimedChunkImpl candidate : toUnload) {
      candidate.unload(source);
    }
    SendGeneralDataPacket.send((ChunkTeamData) (Object) this, team.getOnlineMembers());
    return chunk;
  }
}
