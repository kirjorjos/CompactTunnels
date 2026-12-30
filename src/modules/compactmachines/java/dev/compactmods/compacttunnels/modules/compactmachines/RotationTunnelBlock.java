package dev.compactmods.compacttunnels.modules.compactmachines;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.HitResult;

public class RotationTunnelBlock extends KineticBlock
    implements IBE<RotationTunnelBlockEntity>, TunnelBase {
  public static final MapCodec<RotationTunnelBlock> CODEC = simpleCodec(RotationTunnelBlock::new);

  public static final BooleanProperty END = BooleanProperty.create("end");

  public RotationTunnelBlock(Properties properties) {
    super(properties);
    registerDefaultState(TunnelBase.defaultTunnelState(this).setValue(END, false));
  }

  @Override
  protected MapCodec<? extends Block> codec() {
    return CODEC;
  }

  @Override
  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
    builder.add(FACING, SIDE, END);
  }

  @Override
  public Axis getRotationAxis(BlockState state) {
    return Axis.Y;
  }

  @Override
  public boolean hasShaftTowards(
      LevelReader world, BlockPos pos, BlockState state, Direction face) {
    return !state.getValue(END) || face == state.getValue(SIDE);
  }

  @Override
  public boolean hideStressImpact() {
    return true;
  }

  @Override
  public ItemStack getCloneItemStack(
      BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
    if (state.getValue(END)) {
      return ItemStack.EMPTY;
    }

    final ItemStack picked = super.getCloneItemStack(state, target, level, pos, player);
    TunnelBase.copySide(picked, state, level);
    return picked;
  }

  @Override
  public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
    if (state.getValue(END)) {
      return List.of();
    }
    return super.getDrops(state, params);
  }

  @Override
  public BlockState getStateForPlacement(BlockPlaceContext context) {
    return TunnelBase.stateForPlacement(this, context);
  }

  @Override
  public boolean isTunnelVirtual(BlockState state) {
    return state.getValue(END);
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
    if (level.getBlockEntity(pos) instanceof RotationTunnelBlockEntity tunnel) {
      tunnel.ensureEnd(level);
    }
  }

  @Override
  public void beforeTunnelRemoved(ServerLevel level, BlockPos pos, BlockState state) {
    if (level.getBlockEntity(pos) instanceof RotationTunnelBlockEntity tunnel) {
      tunnel.removeEnd();
    }
  }

  @Override
  public void onTunnelSideChanged(
      ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState) {
    if (level.getBlockEntity(pos) instanceof RotationTunnelBlockEntity tunnel) {
      tunnel.onSideChanged(level);
    }
  }

  @Override
  public void onRemove(
      BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
    if (state.is(newState.getBlock())
        || !(level instanceof ServerLevel serverLevel)
        || state.getValue(END)) {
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

    if (level instanceof ServerLevel serverLevel && !state.getValue(END)) {
      onTunnelNeighborChanged(state, serverLevel, pos);
    }
  }

  @Override
  public Class<RotationTunnelBlockEntity> getBlockEntityClass() {
    return RotationTunnelBlockEntity.class;
  }

  @Override
  public BlockEntityType<? extends RotationTunnelBlockEntity> getBlockEntityType() {
    return CreateTunnels.ROTATION_TUNNEL_ENTITY.get();
  }
}
