package dev.compactmods.compacttunnels.modules.compactmachines;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class AeTunnelBlock extends Block
    implements EntityBlock, TunnelBase, JadeTunnelBlock {
  public static final MapCodec<AeTunnelBlock> CODEC = simpleCodec(AeTunnelBlock::new);

  public AeTunnelBlock(Properties properties) {
    super(properties);
    registerDefaultState(TunnelBase.defaultTunnelState(this));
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
  protected ItemInteractionResult useItemOn(
      ItemStack stack,
      BlockState state,
      Level level,
      BlockPos pos,
      Player player,
      InteractionHand hand,
      BlockHitResult hitResult) {
    if (player.isShiftKeyDown()) {
      return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    return ItemInteractionResult.SUCCESS;
  }

  @Override
  public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
    return new AeTunnelBlockEntity(pos, state);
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
    onTunnelNeighborChanged(state, level, pos);
  }

  @Override
  public void onRemove(
      BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
    super.onRemove(state, level, pos, newState, movedByPiston);

    if (state.is(newState.getBlock()) || !(level instanceof ServerLevel serverLevel)) {
      return;
    }

    onTunnelRemoved(serverLevel, pos, state);
  }

  @Override
  public void beforeTunnelRemoved(ServerLevel level, BlockPos pos, BlockState state) {
    if (level.getBlockEntity(pos) instanceof AeTunnelBlockEntity tunnel) {
      tunnel.shutdown();
    }
  }

  @Override
  public void onTunnelSideChanged(
      ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState) {
    if (level.getBlockEntity(pos) instanceof AeTunnelBlockEntity tunnel) {
      tunnel.onSideChanged(level, newState);
    }
  }
}
