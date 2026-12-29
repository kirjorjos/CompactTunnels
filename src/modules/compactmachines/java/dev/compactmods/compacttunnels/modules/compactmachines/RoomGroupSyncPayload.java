package dev.compactmods.compacttunnels.modules.compactmachines;

import dev.compactmods.compacttunnels.client.ClientRoomGroups;
import dev.compactmods.compacttunnels.common.TunnelConstants;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record RoomGroupSyncPayload(
    ResourceKey<Level> dimension, boolean replaceAll, List<SyncedRoomGroup> groups)
    implements CustomPacketPayload {
  private static final StreamCodec<ByteBuf, ResourceKey<Level>> DIMENSION_CODEC =
      ResourceKey.streamCodec(Registries.DIMENSION);

  public static final Type<RoomGroupSyncPayload> TYPE =
      new Type<>(
          ResourceLocation.fromNamespaceAndPath(TunnelConstants.MOD_ID, "room_group_sync"));

  public static final StreamCodec<ByteBuf, RoomGroupSyncPayload> STREAM_CODEC =
      StreamCodec.of(
          (buf, payload) -> {
            DIMENSION_CODEC.encode(buf, payload.dimension());
            buf.writeBoolean(payload.replaceAll());
            buf.writeInt(payload.groups().size());
            for (SyncedRoomGroup group : payload.groups()) {
              SyncedRoomGroup.STREAM_CODEC.encode(buf, group);
            }
          },
          buf -> {
            final ResourceKey<Level> dimension = DIMENSION_CODEC.decode(buf);
            final boolean replaceAll = buf.readBoolean();
            final int count = buf.readInt();
            final List<SyncedRoomGroup> groups = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
              groups.add(SyncedRoomGroup.STREAM_CODEC.decode(buf));
            }
            return new RoomGroupSyncPayload(dimension, replaceAll, List.copyOf(groups));
          });

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }

  public static void handle(RoomGroupSyncPayload payload, IPayloadContext context) {
    if (FMLEnvironment.dist == Dist.CLIENT) {
      context.enqueueWork(() -> ClientRoomGroups.handle(payload));
    }
  }
}
