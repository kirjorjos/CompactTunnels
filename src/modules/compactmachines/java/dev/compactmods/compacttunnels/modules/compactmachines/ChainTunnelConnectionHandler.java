package dev.compactmods.compacttunnels.modules.compactmachines;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorConnectionPacket;
import com.simibubi.create.foundation.utility.CreateLang;
import com.simibubi.create.infrastructure.config.AllConfigs;
import dev.compactmods.machines.machine.block.BoundCompactMachineBlockEntity;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class ChainTunnelConnectionHandler {
  private ChainTunnelConnectionHandler() {}

  static boolean handleClick(PlayerInteractEvent.RightClickBlock event) {
    return handleClick(event, null);
  }

  static boolean handleClick(
      PlayerInteractEvent.RightClickBlock event,
      @javax.annotation.Nullable ChainTunnelHooks.SelectionState selection) {
    final ItemStack stack = event.getItemStack();
    if (!stack.is(Items.CHAIN)) {
      return false;
    }
    final Player player = event.getEntity();
    if (!player.mayBuild() || player instanceof FakePlayer) {
      return false;
    }

    final Level level = event.getLevel();
    final BlockPos pos = event.getPos();
    final BlockState state = level.getBlockState(pos);
    final Direction clickFace = event.getFace();

    final boolean tunnel = state.getBlock() instanceof ChainTunnelBlock;
    final boolean real = state.getBlock() instanceof IChainConveyorBlock;
    boolean machineFace = false;
    if (!real
        && clickFace != null
        && level.getBlockEntity(pos) instanceof BoundCompactMachineBlockEntity machine) {
      if (level.isClientSide()) {
        machineFace = true;
      } else if (level instanceof ServerLevel serverLevel) {
        final String roomCode = machine.connectedRoom();
        final GlobalPos tunnelPos =
            roomCode == null ? null : TunnelClaims.tunnelFor(roomCode, clickFace);
        if (tunnelPos != null) {
          final ServerLevel roomLevel = serverLevel.getServer().getLevel(tunnelPos.dimension());
          if (roomLevel != null
              && roomLevel.getBlockState(tunnelPos.pos()).getBlock() instanceof ChainTunnelBlock) {
            machineFace = true;
          }
        }
      }
    }

    if (!real && !machineFace) {
      return false;
    }

    if (!level.isClientSide()) {
      if (tunnel || machineFace) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        return true;
      }
      return false;
    }

    final BlockPos endpoint = machineFace ? pos.relative(clickFace) : pos;
    final ResourceKey<Level> dim = level.dimension();

    BlockPos first = null;
    boolean firstSpecial = false;
    if (selection != null) {
      if (selection.specialPos != null && selection.specialDim == dim) {
        first = selection.specialPos;
        firstSpecial = true;
      } else if (selection.firstPos != null && selection.firstDim == dim) {
        first = selection.firstPos;
      }
    }

    if (real && !tunnel && !machineFace) {
      final boolean firstIsTunnel =
          first != null
              && !firstSpecial
              && level.getBlockState(first).getBlock() instanceof ChainTunnelBlock;
      if (!firstIsTunnel && !firstSpecial) {
        return false;
      }
    }

    event.setCanceled(true);
    event.setCancellationResult(InteractionResult.CONSUME);

    if (first == null) {
      if (machineFace) {
        if (selection != null) {
          selection.setSpecial(endpoint, dim);
        }
      } else {
        if (!tunnel
            && level.getBlockEntity(endpoint) instanceof ChainConveyorBlockEntity conveyor
            && conveyor.connections.size()
                >= AllConfigs.server().kinetics.maxChainConveyorConnections.get()) {
          return fail(player, "chain_conveyor.cannot_add_more_connections");
        }
        if (tunnel
            && level.getBlockEntity(endpoint) instanceof ChainConveyorBlockEntity conveyor
            && !conveyor.connections.isEmpty()) {
          return fail(player, "chain_conveyor.cannot_add_more_connections");
        }
        if (selection != null) {
          selection.setReal(endpoint, dim);
        }
      }
      player.swing(event.getHand());
      return true;
    }

    if (endpoint.equals(first)) {
      if (selection != null) {
        selection.clear();
      }
      AllSoundEvents.DENY.play(level, player, endpoint);
      return true;
    }

    if (player.isShiftKeyDown()) {
      if (selection != null) {
        selection.clear();
      }
      CreateLang.translate("chain_conveyor.selection_cleared").sendStatus(player);
      AllSoundEvents.DENY.play(level, player, endpoint);
      return true;
    }

    final boolean valid =
        validateAndConnect(level, player, stack, first, endpoint, firstSpecial, machineFace);
    if (selection != null) {
      selection.clear();
    }
    if (!valid) {
      AllSoundEvents.DENY.play(level, player, endpoint);
      return true;
    }

    final BlockPos packetPos = firstSpecial ? endpoint : first;
    final BlockPos targetPos = firstSpecial ? first : endpoint;

    if (level.getBlockEntity(packetPos) instanceof ChainConveyorBlockEntity) {
      CatnipServices.NETWORK.sendToServer(
          new ChainConveyorConnectionPacket(packetPos, targetPos, stack, true));
      final SoundType sound = Blocks.CHAIN.defaultBlockState().getSoundType();
      level.playSound(
          player,
          endpoint,
          sound.getPlaceSound(),
          SoundSource.BLOCKS,
          (sound.getVolume() + 1.0F) / 2.0F,
          sound.getPitch() * 0.8F);
      CreateLang.text("").sendStatus(player);
    }
    return true;
  }

  private static boolean validateAndConnect(
      Level level,
      Player player,
      ItemStack chain,
      BlockPos first,
      BlockPos second,
      boolean firstVirtual,
      boolean secondVirtual) {
    if (second.equals(first)) {
      return false;
    }
    if (!second.closerThan(first, AllConfigs.server().kinetics.maxChainConveyorLength.get())) {
      return fail(player, "chain_conveyor.too_far");
    }
    if (second.closerThan(first, 2.5)) {
      return fail(player, "chain_conveyor.too_close");
    }

    final Vec3 diff = Vec3.atLowerCornerOf(second.subtract(first));
    final double horizontalDistance = diff.multiply(1, 0, 1).length() - 1.5;
    if (horizontalDistance <= 0) {
      return fail(player, "chain_conveyor.cannot_connect_vertically");
    }
    if (Math.abs(diff.y) / horizontalDistance > 1) {
      return fail(player, "chain_conveyor.too_steep");
    }

    final int maxConnections = AllConfigs.server().kinetics.maxChainConveyorConnections.get();
    if (!secondVirtual) {
      if (!(level.getBlockEntity(second) instanceof ChainConveyorBlockEntity target)) {
        return fail(player, "chain_conveyor.blocks_invalid");
      }
      if (target instanceof ChainTunnelBlockEntity) {
        if (!target.connections.isEmpty()) {
          return fail(player, "chain_conveyor.cannot_add_more_connections");
        }
      } else if (target.connections.size() >= maxConnections) {
        return fail(player, "chain_conveyor.cannot_add_more_connections");
      }
      if (target.connections.contains(first.subtract(second))) {
        return fail(player, "chain_conveyor.already_connected");
      }
    }
    if (!firstVirtual && level.getBlockEntity(first) instanceof ChainConveyorBlockEntity source) {
      if (source instanceof ChainTunnelBlockEntity) {
        if (!source.connections.isEmpty()) {
          return fail(player, "chain_conveyor.cannot_add_more_connections");
        }
      } else if (source.connections.size() >= maxConnections) {
        return fail(player, "chain_conveyor.cannot_add_more_connections");
      }
    }

    if (!player.isCreative()) {
      final int chainCost = ChainConveyorBlockEntity.getChainCost(second.subtract(first));
      if (!ChainConveyorBlockEntity.getChainsFromInventory(player, chain, chainCost, true)) {
        return fail(player, "chain_conveyor.not_enough_chains");
      }
    }

    return true;
  }

  private static boolean fail(Player player, String message) {
    CreateLang.translate(message).style(ChatFormatting.RED).sendStatus(player);
    return false;
  }
}
