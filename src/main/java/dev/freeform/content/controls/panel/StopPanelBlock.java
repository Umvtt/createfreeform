package dev.freeform.content.controls.panel;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;

import dev.freeform.content.controls.FreeformControls;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A flat panel for inside the cabin. FACING is the side its front looks to. */
public class StopPanelBlock extends HorizontalDirectionalBlock implements IBE<StopPanelBlockEntity>, IWrenchable {
	public static final MapCodec<StopPanelBlock> CODEC = simpleCodec(StopPanelBlock::new);

	private static final VoxelShaper SHAPE =
		VoxelShaper.forHorizontal(Block.box(1, 1, 13, 15, 15, 16), Direction.NORTH);

	public StopPanelBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder.add(FACING));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction clicked = context.getClickedFace();
		return defaultBlockState().setValue(FACING, clicked.getAxis()
			.isHorizontal() ? clicked
				: context.getHorizontalDirection()
					.getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
		BlockHitResult hitResult) {
		// Minecraft asks the block first, so let the wrench through to rotate it
		if (AllItems.WRENCH.isIn(player.getMainHandItem()))
			return InteractionResult.PASS;
		if (level.isClientSide)
			withBlockEntityDo(level, pos, be -> StopPanelCommandPacket.send(be.getSelection(),
				StopListRequestPacket.NO_ENTITY, pos, player.isShiftKeyDown()));
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
		IBE.onRemove(state, level, pos, newState);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE.get(state.getValue(FACING));
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	public Class<StopPanelBlockEntity> getBlockEntityClass() {
		return StopPanelBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends StopPanelBlockEntity> getBlockEntityType() {
		return FreeformControls.STOP_PANEL_BE.get();
	}
}
