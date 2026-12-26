package dev.freeform.content.module;

import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Scroll box on the dark pad that every one of a module's four sides has. */
public class ModuleValueSlot extends CenteredSideValueBoxTransform {
	// From the block's centre: outwards on the side that is looked at, and back towards the node
	private static final double OUT = 6.5 / 16;
	private static final double BACK = 2 / 16d;

	public ModuleValueSlot() {
		super((state, side) -> side.getAxis() != state.getValue(RouteModuleBlock.FACING)
			.getAxis());
	}

	@Override
	public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
		return Vec3.atLowerCornerOf(getSide().getNormal())
			.scale(OUT)
			.subtract(Vec3.atLowerCornerOf(state.getValue(RouteModuleBlock.FACING)
				.getNormal())
				.scale(BACK))
			.add(.5, .5, .5);
	}
}
