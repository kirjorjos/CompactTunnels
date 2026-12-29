package dev.compactmods.compacttunnels.mixin;

import dev.architectury.networking.NetworkManager;
import dev.compactmods.compacttunnels.modules.compactmachines.RoomGroupOps;
import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.net.SendGeneralDataPacket;
import java.util.Collection;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(SendGeneralDataPacket.class)
public abstract class SendGeneralDataPacketMixin {
  @Overwrite
  public static void send(ChunkTeamData teamData, Collection<ServerPlayer> players) {
    final SendGeneralDataPacket data =
        new SendGeneralDataPacket(
            new SendGeneralDataPacket.GeneralChunkData(
                RoomGroupOps.claimCost(teamData),
                RoomGroupOps.forceLoadCost(teamData),
                teamData.getMaxClaimChunks(),
                teamData.getMaxForceLoadChunks()));

    players.forEach(
        player ->
            teamData
                .getTeamManager()
                .getTeamForPlayer(player)
                .ifPresent(
                    team -> {
                      if (team.getId().equals(teamData.getTeam().getId())) {
                        NetworkManager.sendToPlayer(player, data);
                      }
                    }));
  }
}
