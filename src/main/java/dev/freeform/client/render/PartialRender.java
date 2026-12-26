package dev.freeform.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Moving parts for block entity renderers. Six-way blocks are modelled facing up, four-way blocks facing north, and
 * the parts are turned exactly as the blockstate files turn the block: on walls the model's north edge points up.
 * <p>
 * Angles are in degrees. Offsets and pivots are in pixels of the unturned model.
 */
public final class PartialRender {
	private PartialRender() {}

	/** Turns about the facing axis through the block centre: counter-clockwise when looked at from the front. */
	public static void spinning(PartialModel part, BlockState state, Direction facing, float degrees, PoseStack ms,
		MultiBufferSource buffer, int light) {
		SuperByteBuffer model = facingFromUp(part, state, facing);
		model.rotateYCenteredDegrees(degrees);
		draw(model, ms, buffer, light);
	}

	/** Slides to the model's own right, +x. */
	public static void sliding(PartialModel part, BlockState state, Direction facing, float pixels, PoseStack ms,
		MultiBufferSource buffer, int light) {
		SuperByteBuffer model = facingFromUp(part, state, facing);
		model.translate(pixels / 16f, 0, 0);
		draw(model, ms, buffer, light);
	}

	/**
	 * A drum in a block that faces north, east, south or west. It turns about the left-right line through
	 * (pivotY, pivotZ); more degrees roll the top of the front face down towards the viewer.
	 */
	public static void rolling(PartialModel part, BlockState state, Direction facing, float degrees, float pivotY,
		float pivotZ, PoseStack ms, MultiBufferSource buffer, int light) {
		SuperByteBuffer model = facingFromNorth(part, state, facing);
		model.translate(0, pivotY / 16f, pivotZ / 16f);
		model.rotateXDegrees(-degrees);
		model.translate(0, -pivotY / 16f, -pivotZ / 16f);
		draw(model, ms, buffer, light);
	}

	/**
	 * Create's shafts turn about the positive end of their axis. This gives the angle for {@link #spinning} that keeps
	 * a part in step with such a shaft whichever way the block faces.
	 */
	public static float inStepWithShaft(Direction facing, float shaftDegrees) {
		return facing.getAxisDirection() == AxisDirection.POSITIVE ? shaftDegrees : -shaftDegrees;
	}

	/** A part modelled facing up, turned to {@code facing}. Add more turns, light and {@code renderInto} at once: the buffer is shared. */
	public static SuperByteBuffer facingFromUp(PartialModel part, BlockState state, Direction facing) {
		SuperByteBuffer model = CachedBuffers.partial(part, state);
		// {up: none, down: x180, south: x270, west: x270 y90, north: x270 y180, east: x270 y270}, as in the blockstates.
		// A blockstate's turns run clockwise, so they are negative here; x comes first, then y.
		if (facing.getAxis()
			.isHorizontal())
			model.rotateYCenteredDegrees(-facing.toYRot());
		if (facing != Direction.UP)
			model.rotateXCenteredDegrees(facing == Direction.DOWN ? -180 : 90);
		return model;
	}

	/** A part modelled facing north, turned to a horizontal {@code facing}. The buffer is shared, as above. */
	public static SuperByteBuffer facingFromNorth(PartialModel part, BlockState state, Direction facing) {
		SuperByteBuffer model = CachedBuffers.partial(part, state);
		model.rotateYCenteredDegrees(-yFromNorth(facing));
		return model;
	}

	/** north 0, east 90, south 180, west 270: the blockstate's y. */
	private static float yFromNorth(Direction facing) {
		return (facing.toYRot() + 180) % 360;
	}

	private static void draw(SuperByteBuffer model, PoseStack ms, MultiBufferSource buffer, int light) {
		model.light(light)
			.renderInto(ms, buffer.getBuffer(RenderType.cutoutMipped()));
	}
}
