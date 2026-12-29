package dev.compactmods.compacttunnels.modules.compactmachines;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;

public record SyncedRoomGroup(
    ResourceLocation id, int originX, int originZ, int width, int depth, List<ChunkPos> chunks) {
  public static final StreamCodec<ByteBuf, SyncedRoomGroup> STREAM_CODEC =
      StreamCodec.of(
          (buf, group) -> {
            ResourceLocation.STREAM_CODEC.encode(buf, group.id());
            buf.writeInt(group.originX());
            buf.writeInt(group.originZ());
            buf.writeInt(group.width());
            buf.writeInt(group.depth());
            buf.writeInt(group.chunks().size());
            for (ChunkPos chunk : group.chunks()) {
              buf.writeInt(chunk.x);
              buf.writeInt(chunk.z);
            }
          },
          buf -> {
            final ResourceLocation id = ResourceLocation.STREAM_CODEC.decode(buf);
            final int originX = buf.readInt();
            final int originZ = buf.readInt();
            final int width = buf.readInt();
            final int depth = buf.readInt();
            final int count = buf.readInt();
            final List<ChunkPos> chunks = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
              chunks.add(new ChunkPos(buf.readInt(), buf.readInt()));
            }
            return new SyncedRoomGroup(id, originX, originZ, width, depth, List.copyOf(chunks));
          });

  public static SyncedRoomGroup from(RoomGroup group) {
    final RoomGroupDisplay display = group.display();
    final List<ChunkPos> chunks =
        group.chunks().stream().map(pos -> new ChunkPos(pos.x(), pos.z())).toList();
    return new SyncedRoomGroup(
        group.id(),
        display.originX(),
        display.originZ(),
        display.width(),
        display.depth(),
        chunks);
  }

  public RoomGroupDisplay display() {
    return new RoomGroupDisplay(originX, originZ, width, depth);
  }
}
