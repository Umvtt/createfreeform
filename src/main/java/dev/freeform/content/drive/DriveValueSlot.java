package dev.freeform.content.drive;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** One of the two dark pads near the carriage end of each long side of the drive. */
class DriveValueSlot extends ValueBoxTransform.Sided {
	private static final double OUT = 7.5 / 16;
	private static final double TOWARDS_CARRIAGE = 5 / 16d;
	private static final double ASIDE = 4 / 16d;

	private final boolean left;

	/** Left as seen from outside, with the carriage on top. */
	DriveValueSlot(boolean left) {
		this.left = left;
	}

	@Override
	public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
		Vec3 facing = Vec3.atLowerCornerOf(state.getValue(RouteDriveBlock.FACING).getNormal());
		Vec3 side = Vec3.atLowerCornerOf(getSide().getNormal());
		Vec3 right = facing.cross(side);
		return new Vec3(0.5, 0.5, 0.5).add(side.scale(OUT))
			.add(facing.scale(TOWARDS_CARRIAGE))
			.add(right.scale(left ? -ASIDE : ASIDE));
	}

	/** Not used, the place depends on two directions. */
	@Override
	protected Vec3 getSouthLocation() {
		return Vec3.ZERO;
	}

	@Override
	protected boolean isSideActive(BlockState state, Direction side) {
		return side.getAxis() != state.getValue(RouteDriveBlock.FACING).getAxis();
	}
}
