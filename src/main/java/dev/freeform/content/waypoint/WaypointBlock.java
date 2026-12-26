package dev.freeform.content.waypoint;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;

import dev.freeform.api.RunMode;
import dev.freeform.content.drive.RouteDriveBlockEntity;
import dev.freeform.core.RouteLookup;
import dev.freeform.registry.FreeformBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

public class WaypointBlock extends Block implements IBE<WaypointBlockEntity>, IWrenchable {
	/** The side the carriage passes on. */
	public static final DirectionProperty FACING = BlockStateProperties.FACING;
	public static final BooleanProperty LINKED = BooleanProperty.create("linked");
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	public WaypointBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP)
			.setValue(LINKED, false)
			.setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder.add(FACING, LINKED, POWERED));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getClickedFace())
			.setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
	}

	/** On a route that waits for calls, a redstone pulse on a waypoint calls the build to it. */
	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from,
		boolean moving) {
		super.neighborChanged(state, level, pos, block, from, moving);
		if (level.isClientSide)
			return;
		boolean powered = level.hasNeighborSignal(pos);
		if (powered == state.getValue(POWERED))
			return;
		level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
		if (powered)
			callHere(level, pos);
	}

	private static void callHere(Level level, BlockPos pos) {
		RouteDriveBlockEntity drive = RouteLookup.driveOf(level, pos);
		if (drive == null || drive.runMode() != RunMode.ON_CALL)
			return;
		drive.call(drive.nodeAt(pos));
	}

	/** A signal doesn't pass through it into the modules on its sides. */
	@Override
	public boolean shouldCheckWeakPower(BlockState state, SignalGetter level, BlockPos pos, Direction side) {
		return false;
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
		IBE.onRemove(state, level, pos, newState);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}

	@Override
	public Class<WaypointBlockEntity> getBlockEntityClass() {
		return WaypointBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends WaypointBlockEntity> getBlockEntityType() {
		return FreeformBlockEntities.WAYPOINT.get();
	}
}
