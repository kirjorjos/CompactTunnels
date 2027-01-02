package dev.compactmods.compacttunnels.modules.compactmachines;

import dev.ftb.mods.ftbchunks.data.ChunkTeamDataImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;

final class FtbcDevCommandSupport {
  private FtbcDevCommandSupport() {}

  static int report(CommandSourceStack source) {
    final ServerPlayer player = source.getPlayer();
    if (player == null) {
      source.sendFailure(Component.literal("No player for FTB Chunks group report"));
      return 0;
    }

    final ClaimedChunkManagerImpl manager = ClaimedChunkManagerImpl.getInstance();
    if (manager == null) {
      send(player, "error=no_manager");
      return 0;
    }

    final ServerLevel level = player.serverLevel();
    final ChunkPos playerChunk = player.chunkPosition();
    final ChunkDimPos key = new ChunkDimPos(level.dimension(), playerChunk.x, playerChunk.z);
    final RoomGroup group = RoomGroupOps.groupAt(manager, key);
    if (group == null) {
      send(player, "error=no_group");
      return 0;
    }

    final ChunkTeamDataImpl teamData = manager.getOrCreateData(player);
    int claimed = 0;
    int loaded = 0;
    for (ChunkDimPos pos : group.chunks()) {
      final ClaimedChunkImpl chunk = manager.getChunk(pos);
      if (chunk != null && chunk.getTeamData() == teamData) {
        claimed++;
        if (chunk.isForceLoaded()) {
          loaded++;
        }
      }
    }

    final int teamClaimCost = RoomGroupOps.claimCost(manager, teamData);
    final int teamForceCost = RoomGroupOps.forceLoadCost(manager, teamData);
    final RoomGroupDisplay display = group.display();
    send(
        player,
        String.format(
            Locale.ROOT,
            "id=%s chunks=%d claimed=%d loaded=%d"
                + " team_claim_cost=%d team_force_cost=%d"
                + " team_claimed_chunks=%d team_force_chunks=%d"
                + " display_x=%d display_z=%d display_w=%d display_d=%d",
            group.id(),
            group.chunks().size(),
            claimed,
            loaded,
            teamClaimCost,
            teamForceCost,
            teamData.getClaimedChunks().size(),
            teamData.getForceLoadedChunks().size(),
            display.originX(),
            display.originZ(),
            display.width(),
            display.depth()));
    return 1;
  }

  private static void send(ServerPlayer player, String message) {
    final String line = "COMPACTTUNNELS_FTBC " + message;
    player.displayClientMessage(Component.literal(line), false);
    final Path out =
        player.server.getWorldPath(LevelResource.ROOT).resolve("compacttunnels-dev-group.txt");
    try {
      Files.writeString(out, line + "\n", StandardCharsets.UTF_8);
    } catch (IOException ignored) {
    }
  }
}
