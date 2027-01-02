package dev.compactmods.compacttunnels.modules.compactmachines;

import com.mojang.logging.LogUtils;
import dev.compactmods.compacttunnels.common.TunnelConstants;
import dev.compactmods.machines.api.CompactMachines;
import dev.compactmods.machines.api.dimension.MissingDimensionException;
import dev.compactmods.machines.api.room.RoomInstance;
import dev.compactmods.machines.api.room.template.RoomTemplate;
import dev.compactmods.machines.api.room.template.RoomTemplateHelper;
import dev.compactmods.machines.machine.Machines;
import dev.ftb.mods.ftbchunks.data.ChunkTeamDataImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * Makes dev world
 * Sets time noon
 * Disables mob spawns
 * Gives player machine and shrinking device
 */
@EventBusSubscriber(modid = TunnelConstants.MOD_ID)
public final class DevWorldSetup {
  private static final Logger LOGGER = LogUtils.getLogger();

  private static final String DEV_WORLD_PREFIX = "dev";
  private static final long NOON = 6000L;

  private static final ResourceLocation MAX_ROOM_TEMPLATE_ID =
      ResourceLocation.fromNamespaceAndPath(CompactMachines.MOD_ID, "soaryn");
  private static final String DEV_ROOM_CODE_TAG = "compacttunnels_dev_room";
  private static final ResourceLocation SHRINKING_DEVICE_ID =
      ResourceLocation.fromNamespaceAndPath(
          CompactMachinesModule.MOD_ID, "personal_shrinking_device");

  private static final Map<UUID, String> PENDING_ROOM_CLAIMS = new HashMap<>();

  private DevWorldSetup() {}

  @SubscribeEvent
  public static void onLevelLoad(LevelEvent.Load event) {
    if (!(event.getLevel() instanceof ServerLevel level) || !isDevWorld(level)) {
      return;
    }

    GameRules rules = level.getGameRules();
    rules.getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
    rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
    rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
    rules.getRule(GameRules.RULE_DO_PATROL_SPAWNING).set(false, level.getServer());
    rules.getRule(GameRules.RULE_DO_TRADER_SPAWNING).set(false, level.getServer());
    rules.getRule(GameRules.RULE_DO_IMMEDIATE_RESPAWN).set(true, level.getServer());

    if (level.dimension().equals(Level.OVERWORLD)) {
      level.setDayTime(NOON);
    }

    LOGGER.info(
        "Dev world '{}' configured: time {}, cycles off, spawning off (mob={}, patrol={}, trader={}), respawn={}",
        level.dimension().location(),
        level.getDayTime(),
        rules.getBoolean(GameRules.RULE_DOMOBSPAWNING),
        rules.getBoolean(GameRules.RULE_DO_PATROL_SPAWNING),
        rules.getBoolean(GameRules.RULE_DO_TRADER_SPAWNING),
        rules.getBoolean(GameRules.RULE_DO_IMMEDIATE_RESPAWN));
  }

  @SubscribeEvent
  public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
    if (!(event.getEntity() instanceof ServerPlayer player) || !isDevWorld(player.serverLevel())) {
      return;
    }

    if (isPreSpawnWorld(player)) {
      final RoomInstance room = getOrCreateMaxRoom(player);
      if (room != null) {
        giveOnce(player, Machines.Items.boundToRoom(room.code(), room.defaultMachineColor()));
        if (ModList.get().isLoaded("ftbchunks")) {
          PENDING_ROOM_CLAIMS.put(player.getUUID(), room.code());
        }
      }
    }

    Item device = BuiltInRegistries.ITEM.get(SHRINKING_DEVICE_ID);
    if (device == Items.AIR) {
      LOGGER.warn("Compact Machines item {} is missing.", SHRINKING_DEVICE_ID);
    } else {
      giveOnce(player, device.getDefaultInstance());
    }
  }

  @SubscribeEvent
  public static void onServerTick(ServerTickEvent.Post event) {
    if (PENDING_ROOM_CLAIMS.isEmpty()) {
      return;
    }

    final MinecraftServer server = event.getServer();
    PENDING_ROOM_CLAIMS
        .entrySet()
        .removeIf(
            entry -> {
              final ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
              if (player == null) {
                return true;
              }
              final Optional<RoomInstance> room = CompactMachines.room(server, entry.getValue());
              return room.isEmpty() || claimAndLoadRoom(player, room.get());
            });
  }

  /** The dev room is only spawned in the fresh worlds made by the Dev World button. */
  private static boolean isPreSpawnWorld(ServerPlayer player) {
    final String name = player.server.getWorldData().getLevelName();
    return name.equals(DEV_WORLD_PREFIX) || name.startsWith(DEV_WORLD_PREFIX + " (");
  }

  private static RoomInstance getOrCreateMaxRoom(ServerPlayer player) {
    final MinecraftServer server = player.server;
    final String existing = player.getPersistentData().getString(DEV_ROOM_CODE_TAG);
    if (!existing.isEmpty()) {
      final Optional<RoomInstance> room = CompactMachines.room(server, existing);
      if (room.isPresent()) {
        ensureSpawnInitialized(room.get());
        return room.get();
      }
    }

    final Holder.Reference<RoomTemplate> template =
        RoomTemplateHelper.getTemplateHolder(server.registryAccess(), MAX_ROOM_TEMPLATE_ID);
    if (!template.isBound()) {
      LOGGER.warn("Dev max-size room template {} is missing.", MAX_ROOM_TEMPLATE_ID);
      return null;
    }

    try {
      final RoomInstance room = CompactMachines.newRoom(server, template.value(), player.getUUID());
      ensureSpawnInitialized(room);
      player.getPersistentData().putString(DEV_ROOM_CODE_TAG, room.code());
      RoomChunkGroups.invalidate(server);
      LOGGER.info(
          "Created dev max-size room {} for {}", room.code(), player.getGameProfile().getName());
      return room;
    } catch (MissingDimensionException exception) {
      LOGGER.warn("Could not create dev max-size room", exception);
      return null;
    }
  }

  private static void ensureSpawnInitialized(RoomInstance room) {
    CompactMachines.spawnManagers().get(room.code()).spawns();
  }

  private static boolean claimAndLoadRoom(ServerPlayer player, RoomInstance room) {
    final ClaimedChunkManagerImpl manager = ClaimedChunkManagerImpl.getInstance();
    if (manager == null) {
      return false;
    }
    final ChunkTeamDataImpl teamData = manager.getOrCreateData(player);
    if (teamData == null) {
      return false;
    }

    final CommandSourceStack source =
        player
            .server
            .createCommandSourceStack()
            .withPermission(Commands.LEVEL_GAMEMASTERS)
            .withSuppressedOutput();
    final java.util.List<ChunkDimPos> chunks =
        room.boundaries()
            .innerChunkPositions()
            .map(pos -> new ChunkDimPos(room.levelKey(), pos.x, pos.z))
            .toList();

    for (ChunkDimPos pos : chunks) {
      teamData.claim(source, pos, false);
    }
    for (ChunkDimPos pos : chunks) {
      final ClaimedChunkImpl chunk = manager.getChunk(pos);
      if (chunk != null && chunk.getTeamData() == teamData && !chunk.isForceLoaded()) {
        teamData.forceLoad(source, pos, false);
      }
    }

    for (ChunkDimPos pos : chunks) {
      final ClaimedChunkImpl chunk = manager.getChunk(pos);
      if (chunk == null || chunk.getTeamData() != teamData || !chunk.isForceLoaded()) {
        return false;
      }
    }
    return true;
  }

  /** Limit machine and shrinking device spawn to initial world join. */
  private static void giveOnce(ServerPlayer player, ItemStack stack) {
    boolean alreadyCarried =
        player.getInventory().items.stream().anyMatch(held -> held.is(stack.getItem()));
    if (alreadyCarried) {
      return;
    }

    if (!player.getInventory().add(stack)) {
      player.drop(stack, false);
    }
  }

  private static boolean isDevWorld(ServerLevel level) {
    MinecraftServer server = level.getServer();
    return server.getWorldData().getLevelName().startsWith(DEV_WORLD_PREFIX);
  }
}
