package dev.freeform.content.controls.button;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;

import dev.freeform.content.controls.FreeformControls;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Tells the route it is linked to where to go. Takes a redstone signal but gives none. */
public class CallButtonBlock extends FaceAttachedHorizontalDirectionalBlock
	implements IBE<CallButtonBlockEntity>, IWrenchable {
	public static final MapCodec<CallButtonBlock> CODEC = simpleCodec(CallButtonBlock::new);

	/** Pressed in. Has nothing to do with the redstone signal it gets. */
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	/** Its call is waiting or on its way, or the route is paused. */
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public static final int PRESSED_TICKS = 10;
	public static final int HEIGHT = 3;
	public static final int PRESSED_HEIGHT = 2;

	private static final VoxelShaper SHAPE =
		VoxelShaper.forDirectional(Block.box(4, 0, 4, 12, HEIGHT, 12), Direction.UP);
	private static final VoxelShaper PRESSED_SHAPE =
		VoxelShaper.forDirectional(Block.box(4, 0, 4, 12, PRESSED_HEIGHT, 12), Direction.UP);

	public CallButtonBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(POWERED, false)
			.setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder.add(FACE, FACING, POWERED, LIT));
	}

	/** From the button to the block it hangs on. */
	public static Direction supportSide(BlockState state) {
		return getConnectedDirection(state).getOpposite();
	}

	/** With an item in hand the game ends up here too, unless the player sneaks. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
		BlockHitResult hitResult) {
		// Holding the mouse button down must not press it again and again.
		if (state.getValue(POWERED))
			return InteractionResult.CONSUME;
		if (!level.isClientSide)
			press(level, pos, player);
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	private void press(Level level, BlockPos pos, @Nullable Player player) {
		withBlockEntityDo(level, pos, be -> be.press(player));
		// Read again: the press may have changed the light.
		BlockState state = level.getBlockState(pos);
		if (!state.is(this))
			return;
		level.setBlock(pos, state.setValue(POWERED, true), Block.UPDATE_CLIENTS);
		level.scheduleTick(pos, this, PRESSED_TICKS);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(POWERED))
			level.setBlock(pos, state.setValue(POWERED, false), Block.UPDATE_CLIENTS);
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
		boolean isMoving) {
		super.neighborChanged(state, level, pos, block, fromPos, isMoving);
		if (level.isClientSide)
			return;
		CallButtonBlockEntity be = getBlockEntity(level, pos);
		if (be != null && be.readInput())
			press(level, pos, null);
	}

	/** Turning it would take it off its wall. Sneaking still picks it up. */
	@Override
	public InteractionResult onWrenched(BlockState state, UseOnContext context) {
		return InteractionResult.PASS;
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
		IBE.onRemove(state, level, pos, newState);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return (state.getValue(POWERED) ? PRESSED_SHAPE : SHAPE).get(getConnectedDirection(state));
	}

	@Override
	protected MapCodec<? extends FaceAttachedHorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	public Class<CallButtonBlockEntity> getBlockEntityClass() {
		return CallButtonBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends CallButtonBlockEntity> getBlockEntityType() {
		return FreeformControls.CALL_BUTTON_BE.get();
	}
}
