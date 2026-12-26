package dev.freeform.content.controls.sequencer;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;

import dev.freeform.client.controls.RouteSequencerScreen;
import dev.freeform.content.controls.FreeformControls;
import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** Sits against a route drive and tells it where to go. FACING points away from the drive. */
public class RouteSequencerBlock extends HorizontalDirectionalBlock
	implements IBE<RouteSequencerBlockEntity>, IWrenchable {
	public static final MapCodec<RouteSequencerBlock> CODEC = simpleCodec(RouteSequencerBlock::new);

	/** It gets a redstone signal. */
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	public RouteSequencerBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)
			.setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder.add(FACING, POWERED));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction clicked = context.getClickedFace();
		Direction facing = clicked.getAxis()
			.isHorizontal() ? clicked
				: context.getHorizontalDirection()
					.getOpposite();
		return defaultBlockState().setValue(FACING, facing)
			.setValue(POWERED, context.getLevel()
				.hasNeighborSignal(context.getClickedPos()));
	}

	/** Don't pass a signal on to the drive. */
	@Override
	public boolean shouldCheckWeakPower(BlockState state, SignalGetter level, BlockPos pos, Direction side) {
		return false;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
		boolean isMoving) {
		super.neighborChanged(state, level, pos, block, fromPos, isMoving);
		if (level.isClientSide)
			return;
		boolean powered = level.hasNeighborSignal(pos);
		if (powered == state.getValue(POWERED))
			return;
		level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
		if (powered)
			withBlockEntityDo(level, pos, RouteSequencerBlockEntity::onPulse);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
		BlockHitResult hitResult) {
		// The wrench gets its turn after this.
		if (player.isShiftKeyDown() || AllItems.WRENCH.isIn(player.getMainHandItem()))
			return InteractionResult.PASS;
		CatnipServices.PLATFORM
			.executeOnClientOnly(() -> () -> withBlockEntityDo(level, pos, be -> openScreen(be, player)));
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@OnlyIn(Dist.CLIENT)
	private static void openScreen(RouteSequencerBlockEntity be, Player player) {
		if (player instanceof LocalPlayer)
			ScreenOpener.open(new RouteSequencerScreen(be));
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	/** The number of the current step, 0 when idle. */
	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
		return getBlockEntityOptional(level, pos).map(RouteSequencerBlockEntity::getCurrentStep)
			.orElse(0);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
		IBE.onRemove(state, level, pos, newState);
	}

	@Override
	public Class<RouteSequencerBlockEntity> getBlockEntityClass() {
		return RouteSequencerBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends RouteSequencerBlockEntity> getBlockEntityType() {
		return FreeformControls.ROUTE_SEQUENCER_BE.get();
	}
}
