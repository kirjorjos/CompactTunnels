package dev.compactmods.compacttunnels.client;

import dev.compactmods.compacttunnels.modules.compactmachines.RoomGroupDisplay;
import dev.compactmods.compacttunnels.modules.compactmachines.RoomGroupSyncPayload;
import dev.compactmods.compacttunnels.modules.compactmachines.SyncedRoomGroup;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.map.MapChunk;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftbteams.api.Team;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

public final class ClientRoomGroups {
  private static final String DATA_FILE = "compacttunnels_groups.dat";

  private static final Map<ResourceKey<Level>, State> STATES = new HashMap<>();

  public record VisibleGroup(RoomGroupDisplay display, Team team, boolean forceLoaded) {}

  private record ChunkData(
      Team team, MapChunk.DateInfo dateInfo, boolean claimed, boolean forceLoaded) {}

  private static final class GroupState {
    final Set<ChunkPos> claimed = new HashSet<>();
    final Set<ChunkPos> forceLoaded = new HashSet<>();
    Team team;
    MapChunk.DateInfo dateInfo;
  }

  private static final class State {
    boolean loaded;
    boolean dirty;
    final Map<ResourceLocation, RoomGroupDisplay> displays = new HashMap<>();
    final Map<ChunkPos, ResourceLocation> chunkGroupIds = new HashMap<>();
    final Map<ChunkPos, ChunkData> chunkData = new HashMap<>();
    final Map<ResourceLocation, GroupState> groups = new HashMap<>();
  }

  private ClientRoomGroups() {}

  public static void handle(RoomGroupSyncPayload payload) {
    final State state = state(payload.dimension());
    boolean changed;
    synchronized (state) {
      state.loaded = true;
      changed =
          payload.replaceAll() && (!state.displays.isEmpty() || !state.chunkGroupIds.isEmpty());
      if (payload.replaceAll()) {
        state.displays.clear();
        state.chunkGroupIds.clear();
      }
      for (SyncedRoomGroup group : payload.groups()) {
        final RoomGroupDisplay display = group.display();
        if (!Objects.equals(state.displays.put(group.id(), display), display)) {
          changed = true;
        }
        for (ChunkPos chunk : group.chunks()) {
          if (!group.id().equals(state.chunkGroupIds.put(chunk, group.id()))) {
            changed = true;
          }
        }
      }
      rebuildGroupsLocked(state);
      if (changed) {
        state.dirty = true;
      }
    }

    if (changed) {
      MapManager.getInstance()
          .ifPresent(
              manager -> {
                final MapDimension dimension;
                synchronized (manager.lock) {
                  dimension = manager.getDimensions().get(payload.dimension());
                }
                if (dimension != null) {
                  dimension.markDirty();
                  for (MapRegion region : dimension.getLoadedRegions()) {
                    region.update(false);
                  }
                  FTBChunksClient.INSTANCE.scheduleMinimapUpdate();
                }
              });
    }
  }

  public static void onChunkUpdated(
      MapDimension dimension,
      XZ actualPos,
      Team team,
      MapChunk.DateInfo dateInfo,
      boolean claimed,
      boolean forceLoaded) {
    final State state = stateFor(dimension);
    final ChunkPos pos = new ChunkPos(actualPos.x(), actualPos.z());
    boolean changed;
    boolean displayAffected;
    synchronized (state) {
      final ResourceLocation oldId = effectiveGroupIdLocked(state, pos);
      final boolean oldDisplay = oldId != null && state.displays.containsKey(oldId);
      state.chunkData.put(pos, new ChunkData(team, dateInfo, claimed, forceLoaded));
      changed = true;
      rebuildGroupsLocked(state);
      final ResourceLocation newId = effectiveGroupIdLocked(state, pos);
      final boolean newDisplay = newId != null && state.displays.containsKey(newId);
      displayAffected = oldDisplay || newDisplay;
    }

    if (changed && displayAffected) {
      for (MapRegion region : dimension.getLoadedRegions()) {
        region.update(false);
      }
    }
  }

  @Nullable public static ResourceLocation groupIdFor(MapDimension dimension, ChunkPos pos) {
    final State state = stateFor(dimension);
    synchronized (state) {
      return state.chunkGroupIds.get(pos);
    }
  }

  public static boolean hasDisplay(MapDimension dimension, @Nullable ResourceLocation groupId) {
    if (groupId == null) {
      return false;
    }
    final State state = stateFor(dimension);
    synchronized (state) {
      return state.displays.containsKey(groupId);
    }
  }

  @Nullable public static RoomGroupDisplay displayFor(
      MapDimension dimension, @Nullable ResourceLocation groupId) {
    if (groupId == null) {
      return null;
    }
    final State state = stateFor(dimension);
    synchronized (state) {
      return state.displays.get(groupId);
    }
  }

  public static List<VisibleGroup> visibleGroups(MapDimension dimension) {
    final State state = stateFor(dimension);
    synchronized (state) {
      if (state.groups.isEmpty()) {
        return List.of();
      }
      final List<VisibleGroup> result = new ArrayList<>();
      for (Map.Entry<ResourceLocation, GroupState> entry : state.groups.entrySet()) {
        final GroupState groupState = entry.getValue();
        if (groupState.team == null || groupState.claimed.isEmpty()) {
          continue;
        }
        final RoomGroupDisplay display = state.displays.get(entry.getKey());
        if (display != null) {
          result.add(new VisibleGroup(display, groupState.team, !groupState.forceLoaded.isEmpty()));
        }
      }
      return result;
    }
  }

  public static void save(MapDimension dimension) {
    final State state = state(dimension.dimension);
    final byte[] data;
    synchronized (state) {
      if (!state.loaded || !state.dirty) {
        return;
      }
      final ByteArrayOutputStream baos = new ByteArrayOutputStream();
      try (DataOutputStream stream =
          new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(baos)))) {
        stream.writeByte(0);
        stream.writeByte(1);
        stream.writeInt(state.displays.size());
        for (Map.Entry<ResourceLocation, RoomGroupDisplay> entry : state.displays.entrySet()) {
          stream.writeUTF(entry.getKey().toString());
          final RoomGroupDisplay display = entry.getValue();
          stream.writeInt(display.originX());
          stream.writeInt(display.originZ());
          stream.writeInt(display.width());
          stream.writeInt(display.depth());
        }
        stream.writeInt(state.chunkGroupIds.size());
        for (Map.Entry<ChunkPos, ResourceLocation> entry : state.chunkGroupIds.entrySet()) {
          stream.writeInt(entry.getKey().x);
          stream.writeInt(entry.getKey().z);
          stream.writeUTF(entry.getValue().toString());
        }
      } catch (IOException exception) {
        return;
      }
      data = baos.toByteArray();
      state.dirty = false;
    }

    try {
      Files.createDirectories(dimension.directory);
      Files.write(dimension.directory.resolve(DATA_FILE), data);
    } catch (IOException ignored) {
    }
  }

  public static void saveAllAndClear() {
    MapManager.getInstance()
        .ifPresent(
            manager -> {
              synchronized (manager.lock) {
                for (MapDimension dimension : manager.getDimensions().values()) {
                  save(dimension);
                }
              }
            });
    synchronized (STATES) {
      STATES.clear();
    }
  }

  private static State stateFor(MapDimension dimension) {
    final State state = state(dimension.dimension);
    ensureLoaded(dimension, state);
    return state;
  }

  private static State state(ResourceKey<Level> dimension) {
    synchronized (STATES) {
      return STATES.computeIfAbsent(dimension, ignored -> new State());
    }
  }

  private static void ensureLoaded(MapDimension dimension, State state) {
    synchronized (state) {
      if (state.loaded) {
        return;
      }
      state.loaded = true;
      final Path file = dimension.directory.resolve(DATA_FILE);
      if (!Files.isRegularFile(file)) {
        return;
      }
      try (DataInputStream stream =
          new DataInputStream(
              new BufferedInputStream(new InflaterInputStream(Files.newInputStream(file))))) {
        stream.readByte();
        final int version = stream.readByte();
        if (version != 1) {
          return;
        }
        final int displayCount = stream.readInt();
        for (int i = 0; i < displayCount; i++) {
          final ResourceLocation id = ResourceLocation.parse(stream.readUTF());
          state.displays.put(
              id,
              new RoomGroupDisplay(
                  stream.readInt(), stream.readInt(), stream.readInt(), stream.readInt()));
        }
        final int chunkCount = stream.readInt();
        for (int i = 0; i < chunkCount; i++) {
          final ChunkPos pos = new ChunkPos(stream.readInt(), stream.readInt());
          state.chunkGroupIds.put(pos, ResourceLocation.parse(stream.readUTF()));
        }
      } catch (Exception ignored) {
        // A corrupt or old cache is harmless; the server resyncs group data.
      }
    }
  }

  @Nullable private static ResourceLocation effectiveGroupIdLocked(State state, ChunkPos pos) {
    final ChunkData data = state.chunkData.get(pos);
    if (data == null || !data.claimed()) {
      return null;
    }
    return state.chunkGroupIds.get(pos);
  }

  private static void rebuildGroupsLocked(State state) {
    state.groups.clear();
    for (Map.Entry<ChunkPos, ChunkData> entry : state.chunkData.entrySet()) {
      final ChunkData data = entry.getValue();
      if (!data.claimed()) {
        continue;
      }
      final ResourceLocation groupId = state.chunkGroupIds.get(entry.getKey());
      if (groupId == null) {
        continue;
      }
      final GroupState groupState =
          state.groups.computeIfAbsent(groupId, ignored -> new GroupState());
      groupState.claimed.add(entry.getKey());
      if (data.forceLoaded()) {
        groupState.forceLoaded.add(entry.getKey());
      }
      groupState.team = data.team();
      groupState.dateInfo = data.dateInfo();
    }
  }
}
