package dev.compactmods.compacttunnels.modules.compactmachines;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlock;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.HitResult;

public class ChainTunnelBlock extends ChainConveyorBlock
    implements IChainConveyorBlock, TunnelBase {
  public static final MapCodec<ChainTunnelBlock> CODEC = simpleCodec(ChainTunnelBlock::new);
  public static final net.minecraft.world.level.block.state.properties.DirectionProperty SIDE =
      TunnelBase.HORIZONTAL_SIDE;

  public ChainTunnelBlock(Properties properties) {
    super(properties);
    registerDefaultState(TunnelBase.defaultTunnelState(this));
  }

  @Override
  public net.minecraft.world.level.block.state.properties.DirectionProperty sideProperty() {
    return SIDE;
  }

  @Override
  protected MapCodec<? extends Block> codec() {
    return CODEC;
  }

  @Override
  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
    builder.add(FACING, SIDE);
  }

  @Override
  public boolean hasShaftTowards(
      LevelReader world, BlockPos pos, BlockState state, Direction face) {
    return false;
  }

  @Override
  public ItemStack getCloneItemStack(
      BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
    final ItemStack picked = super.getCloneItemStack(state, target, level, pos, player);
    TunnelBase.copySide(picked, state, level);
    return picked;
  }

  @Override
  public BlockState getStateForPlacement(BlockPlaceContext context) {
    return TunnelBase.stateForPlacement(this, context);
  }

  @Override
  public void setPlacedBy(
      Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
    super.setPlacedBy(level, pos, state, placer, stack);

    if (level instanceof ServerLevel serverLevel) {
      onTunnelPlaced(serverLevel, pos, state, placer);
    }
  }

  @Override
  public void afterTunnelPlaced(ServerLevel level, BlockPos pos, BlockState state) {
    if (level.getBlockEntity(pos) instanceof ChainTunnelBlockEntity tunnel) {
      tunnel.ensureOutside(level);
    }
  }

  @Override
  public void onTunnelSideChanged(
      ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState) {
    if (level.getBlockEntity(pos) instanceof ChainTunnelBlockEntity tunnel) {
      tunnel.onSideChanged(level);
    }
  }

  @Override
  public void onRemove(
      BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
    if (state.is(newState.getBlock()) || !(level instanceof ServerLevel serverLevel)) {
      super.onRemove(state, level, pos, newState, movedByPiston);
      return;
    }

    onTunnelRemoved(serverLevel, pos, state);
    super.onRemove(state, level, pos, newState, movedByPiston);
  }

  @Override
  public void neighborChanged(
      BlockState state,
      Level level,
      BlockPos pos,
      Block neighborBlock,
      BlockPos neighborPos,
      boolean movedByPiston) {
    super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);

    if (level instanceof ServerLevel serverLevel) {
      onTunnelNeighborChanged(state, serverLevel, pos);
    }
  }

  @Override
  public Class<ChainConveyorBlockEntity> getBlockEntityClass() {
    return ChainConveyorBlockEntity.class;
  }

  @Override
  public BlockEntityType<? extends ChainConveyorBlockEntity> getBlockEntityType() {
    return CreateTunnels.CHAIN_TUNNEL_ENTITY.get();
  }
}
