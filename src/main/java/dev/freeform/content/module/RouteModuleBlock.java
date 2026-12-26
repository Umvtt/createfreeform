package dev.freeform.content.module;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.foundation.block.IBE;

import dev.freeform.api.RouteNode;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A plate stuck to one side of a route node. FACING points away from the node. */
public abstract class RouteModuleBlock<T extends RouteModuleBlockEntity> extends DirectionalBlock
	implements IBE<T>, IWrenchable {

	public static final int THICKNESS = 5;
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	private static final VoxelShaper SHAPE =
		VoxelShaper.forDirectional(Block.box(2, 0, 2, 14, THICKNESS, 14), Direction.UP);

	protected RouteModuleBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP)
			.setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder.add(FACING, POWERED));
	}

	public static BlockPos nodePos(BlockState state, BlockPos pos) {
		return pos.relative(state.getValue(FACING)
			.getOpposite());
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = defaultBlockState().setValue(FACING, context.getClickedFace());
		if (!isFreeSide(level, nodePos(state, pos), state.getValue(FACING)))
			return null;
		return state.setValue(POWERED, readsRedstone() && hasSignal(state, level, pos));
	}

	/** Leaves out the side of the node: a signal on a drive or waypoint is not meant for its modules. */
	public static boolean hasSignal(BlockState state, Level level, BlockPos pos) {
		for (Direction side : Direction.values())
			if (side != state.getValue(FACING)
				.getOpposite() && level.hasSignal(pos.relative(side), side))
				return true;
		return false;
	}

	/** Not where the carriage passes and not where a shaft goes in. */
	private static boolean isFreeSide(LevelReader level, BlockPos nodePos, Direction side) {
		if (!(level.getBlockEntity(nodePos) instanceof RouteNode node) || node.carriageSide() == side)
			return false;
		BlockState nodeState = level.getBlockState(nodePos);
		return !(nodeState.getBlock() instanceof IRotate rotating)
			|| !rotating.hasShaftTowards(level, nodePos, nodeState, side);
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return level.getBlockEntity(nodePos(state, pos)) instanceof RouteNode;
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
		LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
		if (direction == state.getValue(FACING)
			.getOpposite() && !state.canSurvive(level, pos))
			return Blocks.AIR.defaultBlockState();
		return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
	}

	/** True if POWERED follows the redstone signal this block receives. */
	protected boolean readsRedstone() {
		return true;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
		boolean isMoving) {
		super.neighborChanged(state, level, pos, block, fromPos, isMoving);
		if (level.isClientSide || !readsRedstone())
			return;
		boolean powered = hasSignal(state, level, pos);
		if (powered != state.getValue(POWERED))
			level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
	}

	/** It can only sit on its node, so there is nothing to rotate to. Sneaking still picks it up. */
	@Override
	public InteractionResult onWrenched(BlockState state, UseOnContext context) {
		return InteractionResult.PASS;
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
		IBE.onRemove(state, level, pos, newState);
	}

	@Override
	protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE.get(state.getValue(FACING));
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}
}
