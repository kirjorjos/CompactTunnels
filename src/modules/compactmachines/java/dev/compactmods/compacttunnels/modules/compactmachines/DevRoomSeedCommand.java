package dev.compactmods.compacttunnels.modules.compactmachines;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import dev.compactmods.compacttunnels.common.TunnelConstants;
import java.lang.reflect.Field;
import java.util.Random;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = TunnelConstants.MOD_ID)
public final class DevRoomSeedCommand {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final String DEV_WORLD_PREFIX = "dev";
  private static final String ROOM_CODE_GENERATOR =
      "dev.compactmods.machines.room.RoomCodeGenerator";

  private DevRoomSeedCommand() {}

  @SubscribeEvent
  public static void onRegisterCommands(RegisterCommandsEvent event) {
    if (FMLEnvironment.production) {
      return;
    }

    final LiteralArgumentBuilder<CommandSourceStack> root =
        Commands.literal(TunnelConstants.MOD_ID)
            .then(
                Commands.literal("dev")
                    .requires(
                        source ->
                            source.hasPermission(Commands.LEVEL_GAMEMASTERS) && isDevWorld(source))
                    .then(
                        Commands.literal("seedroom")
                            .then(
                                Commands.argument("seed", LongArgumentType.longArg())
                                    .executes(
                                        ctx -> {
                                          final CommandSourceStack source = ctx.getSource();
                                          final long seed = LongArgumentType.getLong(ctx, "seed");
                                          try {
                                            seedRoomCodes(seed);
                                            source.sendSuccess(
                                                () ->
                                                    Component.literal(
                                                        "Seeded room code RNG with " + seed),
                                                false);
                                            return 1;
                                          } catch (ReflectiveOperationException
                                              | RuntimeException exception) {
                                            LOGGER.warn(
                                                "Could not seed Compact Machines room code RNG",
                                                exception);
                                            source.sendFailure(
                                                Component.literal(
                                                    "Could not seed room code RNG: "
                                                        + exception.getMessage()));
                                            return 0;
                                          }
                                        })))
                    .then(
                        Commands.literal("ftbc_group")
                            .executes(
                                ctx -> {
                                  if (!ModList.get().isLoaded("ftbchunks")) {
                                    ctx.getSource()
                                        .sendFailure(
                                            Component.literal("FTB Chunks is not loaded"));
                                    return 0;
                                  }
                                  return FtbcDevCommandSupport.report(ctx.getSource());
                                }))
                    .then(
                        Commands.literal("config")
                            .then(
                                Commands.literal("chemicals")
                                    .then(
                                        Commands.literal("allow_radioactive")
                                            .then(
                                                Commands.argument("value", BoolArgumentType.bool())
                                                    .executes(
                                                        ctx -> {
                                                          final boolean value =
                                                              BoolArgumentType.getBool(
                                                                  ctx, "value");
                                                          TunnelServerConfig
                                                              .setAllowRadioactiveChemicals(value);
                                                          ctx.getSource()
                                                              .sendSuccess(
                                                                  () ->
                                                                      Component.literal(
                                                                          "Allow radioactive"
                                                                              + " chemicals: "
                                                                              + value),
                                                                  false);
                                                          return 1;
                                                        }))))));

    event.getDispatcher().register(root);
  }

  private static void seedRoomCodes(long seed) throws ReflectiveOperationException {
    final Class<?> generator = Class.forName(ROOM_CODE_GENERATOR);
    final Field randomField = generator.getDeclaredField("RANDOM");
    randomField.setAccessible(true);
    final Object value = randomField.get(null);
    if (!(value instanceof Random random)) {
      throw new IllegalStateException("RoomCodeGenerator.RANDOM is not a Random");
    }

    random.setSeed(seed);
  }

  private static boolean isDevWorld(CommandSourceStack source) {
    return source.getServer().getWorldData().getLevelName().startsWith(DEV_WORLD_PREFIX);
  }
}
