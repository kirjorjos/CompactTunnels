package dev.compactmods.compacttunnels.modules.compactmachines;

import net.minecraft.core.Direction;

interface ClaimableTunnel {
  Direction side();

  Direction farSide();
}
