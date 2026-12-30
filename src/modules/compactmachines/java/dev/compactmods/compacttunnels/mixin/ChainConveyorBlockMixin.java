package dev.compactmods.compacttunnels.mixin;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlock;
import dev.compactmods.compacttunnels.modules.compactmachines.IChainConveyorBlock;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ChainConveyorBlock.class)
public abstract class ChainConveyorBlockMixin implements IChainConveyorBlock {}
