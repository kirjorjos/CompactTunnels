package dev.compactmods.compacttunnels.modules.compactmachines;

import dev.compactmods.machines.machine.Machines;
import javax.annotation.Nullable;
import mekanism.api.Action;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

final class MekanismChemicalCompat {
  private MekanismChemicalCompat() {}

  static void registerCapabilities(RegisterCapabilitiesEvent event) {
    final BlockCapability<IChemicalHandler, Direction> chemical = Capabilities.CHEMICAL.block();

    event.registerBlockEntity(
        chemical,
        CompactMachinesTunnels.CAPABILITY_TUNNEL_ENTITY.get(),
        (tunnel, side) ->
            side == null
                ? null
                : wrap(
                    tunnel.acrossWall(
                        (farLevel, pos, querySide) -> {
                          return farLevel.getCapability(chemical, pos, querySide);
                        })));

    event.registerBlockEntity(
        chemical,
        Machines.BlockEntities.MACHINE.get(),
        (machine, side) ->
            wrap(
                MachineOutsideEnd.handler(
                    machine,
                    side,
                    (farLevel, pos, querySide) ->
                        farLevel.getCapability(chemical, pos, querySide))));
  }

  @Nullable private static IChemicalHandler wrap(@Nullable IChemicalHandler handler) {
    return handler == null ? null : new RadioactiveChemicalFilter(handler);
  }

  private static final class RadioactiveChemicalFilter implements IChemicalHandler {
    private final IChemicalHandler delegate;

    private RadioactiveChemicalFilter(IChemicalHandler delegate) {
      this.delegate = delegate;
    }

    private static boolean blocks(ChemicalStack stack) {
      boolean allow = TunnelServerConfig.allowRadioactiveChemicals();
      boolean radioactive = !stack.isEmpty() && stack.isRadioactive();
      return radioactive && !allow;
    }

    @Override
    public int getChemicalTanks() {
      return delegate == null ? 0 : delegate.getChemicalTanks();
    }

    @Override
    public ChemicalStack getChemicalInTank(int tank) {
      return delegate.getChemicalInTank(tank);
    }

    @Override
    public void setChemicalInTank(int tank, ChemicalStack stack) {
      delegate.setChemicalInTank(tank, stack);
    }

    @Override
    public long getChemicalTankCapacity(int tank) {
      return delegate.getChemicalTankCapacity(tank);
    }

    @Override
    public boolean isValid(int tank, ChemicalStack stack) {
      return !blocks(stack) && delegate.isValid(tank, stack);
    }

    @Override
    public ChemicalStack insertChemical(int tank, ChemicalStack stack, Action action) {
      if (blocks(stack)) {
        return stack;
      }
      if (stack.isRadioactive()) {
        return insertRadioactive(tank, stack, action);
      }
      return delegate.insertChemical(tank, stack, action);
    }

    private ChemicalStack insertRadioactive(int tank, ChemicalStack stack, Action action) {
      try {
        Object sidedHandler = getUnderlyingSidedHandler();
        if (sidedHandler == null) {
          return delegate.insertChemical(tank, stack, action);
        }
        net.minecraft.core.Direction side = getUnderlyingSide();
        java.lang.reflect.Method gt =
            sidedHandler
                .getClass()
                .getMethod("getChemicalTanks", net.minecraft.core.Direction.class);
        java.util.List tanks = (java.util.List) gt.invoke(sidedHandler, side);
        if (tank >= tanks.size()) {
          return delegate.insertChemical(tank, stack, action);
        }
        Object underlyingTank = tanks.get(tank);
        mekanism.api.chemical.IChemicalTank iTank =
            (mekanism.api.chemical.IChemicalTank) underlyingTank;
        ChemicalStack current = iTank.getStack();
        long capacity = iTank.getCapacity();
        long currentAmount = current.isEmpty() ? 0 : current.getAmount();
        long toAdd = Math.min(stack.getAmount(), capacity - currentAmount);
        if (toAdd <= 0) {
          return stack;
        }
        if (action.execute()) {
          ChemicalStack grown;
          if (current.isEmpty()) {
            grown = stack.copyWithAmount(toAdd);
          } else {
            grown = current.copy();
            grown.grow(toAdd);
          }
          java.lang.reflect.Method ssu =
              underlyingTank
                  .getClass()
                  .getMethod("setStackUnchecked", mekanism.api.chemical.ChemicalStack.class);
          ssu.invoke(underlyingTank, grown);
        }
        return stack.copyWithAmount(stack.getAmount() - toAdd);
      } catch (Exception e) {
        return delegate.insertChemical(tank, stack, action);
      }
    }

    private Object getUnderlyingSidedHandler() {
      try {
        java.lang.reflect.Field h = delegate.getClass().getDeclaredField("sidedHandler");
        h.setAccessible(true);
        return h.get(delegate);
      } catch (Exception e) {
        return null;
      }
    }

    private net.minecraft.core.Direction getUnderlyingSide() {
      try {
        java.lang.reflect.Field sf = delegate.getClass().getSuperclass().getDeclaredField("side");
        sf.setAccessible(true);
        return (net.minecraft.core.Direction) sf.get(delegate);
      } catch (Exception e) {
        return null;
      }
    }

    @Override
    public ChemicalStack insertChemical(ChemicalStack stack, Action action) {
      if (blocks(stack)) {
        return stack;
      }
      if (stack.isRadioactive()) {
        ChemicalStack remaining = stack.copy();
        Object sidedHandler = getUnderlyingSidedHandler();
        net.minecraft.core.Direction side = getUnderlyingSide();
        if (sidedHandler != null && side != null) {
          try {
            java.lang.reflect.Method gt =
                sidedHandler
                    .getClass()
                    .getMethod("getChemicalTanks", net.minecraft.core.Direction.class);
            java.util.List tanks = (java.util.List) gt.invoke(sidedHandler, side);
            for (int t = 0; t < tanks.size() && !remaining.isEmpty(); t++) {
              Object underlyingTank = tanks.get(t);
              mekanism.api.chemical.IChemicalTank iTank =
                  (mekanism.api.chemical.IChemicalTank) underlyingTank;
              ChemicalStack current = iTank.getStack();
              if (!current.isEmpty() && !ChemicalStack.isSameChemical(current, remaining)) {
                continue;
              }
              long capacity = iTank.getCapacity();
              long currentAmount = current.isEmpty() ? 0 : current.getAmount();
              long toAdd = Math.min(remaining.getAmount(), capacity - currentAmount);
              if (toAdd <= 0) {
                continue;
              }
              if (action.execute()) {
                ChemicalStack grown;
                if (current.isEmpty()) {
                  grown = remaining.copyWithAmount(toAdd);
                } else {
                  grown = current.copy();
                  grown.grow(toAdd);
                }
                java.lang.reflect.Method ssu =
                    underlyingTank
                        .getClass()
                        .getMethod("setStackUnchecked", mekanism.api.chemical.ChemicalStack.class);
                ssu.invoke(underlyingTank, grown);
              }
              remaining = remaining.copyWithAmount(remaining.getAmount() - toAdd);
            }
            return remaining;
          } catch (Exception e) {
          }
        }
      }
      ChemicalStack r = delegate.insertChemical(stack, action);
      return r;
    }

    @Override
    public ChemicalStack extractChemical(int tank, long amount, Action action) {
      if (blocks(delegate.getChemicalInTank(tank))) {
        return ChemicalStack.EMPTY;
      }
      return delegate.extractChemical(tank, amount, action);
    }

    @Override
    public ChemicalStack extractChemical(long amount, Action action) {
      ChemicalStack result = ChemicalStack.EMPTY;
      long remaining = amount;
      for (int tank = 0; tank < delegate.getChemicalTanks() && remaining > 0; tank++) {
        ChemicalStack stored = delegate.getChemicalInTank(tank);
        if (stored.isEmpty() || blocks(stored)) {
          continue;
        }
        if (!result.isEmpty() && !ChemicalStack.isSameChemical(result, stored)) {
          continue;
        }
        ChemicalStack extracted = delegate.extractChemical(tank, remaining, action);
        if (extracted.isEmpty()) {
          continue;
        }
        if (result.isEmpty()) {
          result = extracted;
        } else {
          result.grow(extracted.getAmount());
        }
        remaining -= extracted.getAmount();
      }
      return result;
    }

    @Override
    public ChemicalStack extractChemical(ChemicalStack stack, Action action) {
      if (blocks(stack)) {
        return ChemicalStack.EMPTY;
      }
      return delegate.extractChemical(stack, action);
    }
  }
}
