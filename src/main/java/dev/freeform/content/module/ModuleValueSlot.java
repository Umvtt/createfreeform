package dev.freeform.content.module;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.math.AngleHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Scroll box in the middle of a module's outer side. */
public class ModuleValueSlot extends ValueBoxTransform {
	/** Distance of the box from the node, a little inside the plate like Create's own boxes. */
	private static final double HEIGHT = (RouteModuleBlock.THICKNESS - 0.5) / 16d;

	@Override
	public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
		Direction facing = state.getValue(RouteModuleBlock.FACING);
		double fromCentre = HEIGHT - 0.5;
		return new Vec3(0.5 + facing.getStepX() * fromCentre, 0.5 + facing.getStepY() * fromCentre,
			0.5 + facing.getStepZ() * fromCentre);
	}

	@Override
	public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
		Direction facing = state.getValue(RouteModuleBlock.FACING);
		float yRot = AngleHelper.horizontalAngle(facing) + 180;
		float xRot = facing == Direction.UP ? 90 : facing == Direction.DOWN ? 270 : 0;
		TransformStack.of(ms)
			.rotateYDegrees(yRot)
			.rotateXDegrees(xRot);
	}
}
