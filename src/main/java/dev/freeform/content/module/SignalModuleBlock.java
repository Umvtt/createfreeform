package dev.freeform.content.module;

import com.mojang.serialization.MapCodec;

import dev.freeform.content.controls.FreeformControls;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** POWERED means that it gives a signal, or in the holding modes that it gets one. */
public class SignalModuleBlock extends RouteModuleBlock<SignalModuleBlockEntity> {
	public static final MapCodec<SignalModuleBlock> CODEC = simpleCodec(SignalModuleBlock::new);

	public SignalModuleBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends DirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected boolean readsRedstone() {
		return false;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
		boolean isMoving) {
		super.neighborChanged(state, level, pos, block, fromPos, isMoving);
		if (!level.isClientSide)
			withBlockEntityDo(level, pos, SignalModuleBlockEntity::readInput);
	}

	@Override
	protected boolean isSignalSource(BlockState state) {
		return true;
	}

	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
		// Not into the node: a signal on the drive means something else there.
		if (!state.getValue(POWERED) || side == state.getValue(FACING))
			return 0;
		SignalModuleBlockEntity be = getBlockEntity(level, pos);
		return be != null && be.mode().output ? 15 : 0;
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
		boolean removed = !state.is(newState.getBlock());
		super.onRemove(state, level, pos, newState, isMoving);
		if (removed && state.getValue(POWERED))
			level.updateNeighborsAt(pos, this);
	}

	@Override
	public Class<SignalModuleBlockEntity> getBlockEntityClass() {
		return SignalModuleBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends SignalModuleBlockEntity> getBlockEntityType() {
		return FreeformControls.SIGNAL_MODULE_BE.get();
	}
}
