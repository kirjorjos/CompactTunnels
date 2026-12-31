package dev.compactmods.compacttunnels.modules.compactmachines;

import appeng.api.AECapabilities;
import dev.compactmods.machines.machine.Machines;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

final class AeCapabilityCompat {
  private AeCapabilityCompat() {}

  static void registerCapabilities(RegisterCapabilitiesEvent event) {
    registerTunnelAndMachine(event, AECapabilities.ME_STORAGE);
    registerTunnelAndMachine(event, AECapabilities.GENERIC_INTERNAL_INV);
    registerTunnelAndMachine(event, AECapabilities.CRAFTING_MACHINE);

    event.registerBlockEntity(
        AECapabilities.IN_WORLD_GRID_NODE_HOST,
        AeTunnels.AE_TUNNEL_ENTITY.get(),
        (tunnel, context) -> tunnel);

    event.registerBlockEntity(
        AECapabilities.IN_WORLD_GRID_NODE_HOST,
        Machines.BlockEntities.MACHINE.get(),
        (machine, context) -> new AeMachineNodeHost(machine));
  }

  private static <T> void registerTunnelAndMachine(
      RegisterCapabilitiesEvent event, BlockCapability<T, Direction> capability) {
    event.registerBlockEntity(
        capability,
        CompactMachinesTunnels.CAPABILITY_TUNNEL_ENTITY.get(),
        (tunnel, side) ->
            side == null
                ? null
                : tunnel.acrossWall(
                    (farLevel, pos, querySide) ->
                        farLevel.getCapability(capability, pos, querySide)));

    event.registerBlockEntity(
        capability,
        Machines.BlockEntities.MACHINE.get(),
        (machine, side) ->
            MachineOutsideEnd.handler(
                machine,
                side,
                (farLevel, pos, querySide) ->
                    farLevel.getCapability(capability, pos, querySide)));
  }
}
