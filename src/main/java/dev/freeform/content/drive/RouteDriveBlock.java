package dev.freeform.content.drive;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;

import dev.freeform.registry.FreeformBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The start of a route. The carriage sits on its front, rotation comes in at its back. */
public class RouteDriveBlock extends DirectionalKineticBlock implements IBE<RouteDriveBlockEntity> {

	public RouteDriveBlock(Properties properties) {
		super(properties);
	}

	@Override
	public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
		return face == state.getValue(FACING).getOpposite();
	}

	@Override
	public Axis getRotationAxis(BlockState state) {
		return state.getValue(FACING).getAxis();
	}

	/** An empty hand starts the route, or has the build set down at the next node. */
	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
		Player player, InteractionHand hand, BlockHitResult hit) {
		if (!player.mayBuild() || player.isShiftKeyDown() || !stack.isEmpty())
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		if (!level.isClientSide)
			withBlockEntityDo(level, pos, drive -> drive.toggle(player));
		return ItemInteractionResult.SUCCESS;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from,
		boolean moving) {
		super.neighborChanged(state, level, pos, block, from, moving);
		if (!level.isClientSide)
			withBlockEntityDo(level, pos, RouteDriveBlockEntity::redstoneChanged);
	}

	@Override
	public Class<RouteDriveBlockEntity> getBlockEntityClass() {
		return RouteDriveBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends RouteDriveBlockEntity> getBlockEntityType() {
		return FreeformBlockEntities.ROUTE_DRIVE.get();
	}

	/** A signal doesn't pass through it into the modules on its sides. */
	@Override
	public boolean shouldCheckWeakPower(BlockState state, SignalGetter level, BlockPos pos, Direction side) {
		return false;
	}
}
