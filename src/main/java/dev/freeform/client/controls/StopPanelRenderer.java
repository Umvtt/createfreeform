package dev.freeform.client.controls;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.content.redstone.nixieTube.NixieTubeRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.utility.DyeHelper;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import dev.freeform.content.controls.ControlsLang;
import dev.freeform.content.controls.panel.StopPanelBlock;
import dev.freeform.content.controls.panel.StopPanelBlockEntity;
import dev.freeform.content.controls.panel.StopSelection;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.theme.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Draws the picked stop on the panel, the same way for a placed and for a moving one. */
public class StopPanelRenderer extends SmartBlockEntityRenderer<StopPanelBlockEntity> {
	private static final double VIEW_DISTANCE = 16;

	// The screen in pixels, seen from the front: its size, its centre and how far it leans back
	private static final float SCREEN_WIDTH = 8.5f;
	private static final float CENTRE_Y = 11.31f;
	private static final float CENTRE_Z = 16 - 8.96f;
	private static final float LEAN = 22.5f;

	public StopPanelRenderer(Context context) {
		super(context);
	}

	@Override
	protected void renderSafe(StopPanelBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
		int light, int overlay) {
		super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
		if (isNear(Vec3.atCenterOf(be.getBlockPos())))
			draw(be.getSelection(), be.getBlockState(), be.getLevel()
				.getRandom()
				.nextFloat(), ms, buffer);
	}

	public static void renderInContraption(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionMatrices matrices, MultiBufferSource buffer) {
		if (!(context.temporaryData instanceof StopSelection selection) || context.position == null
			|| !isNear(context.position))
			return;
		// Includes the turn of the build, but not the position within it
		PoseStack ms = matrices.getModelViewProjection();
		ms.pushPose();
		TransformStack.of(ms)
			.translate(context.localPos);
		draw(selection, context.state, renderWorld.random.nextFloat(), ms, buffer);
		ms.popPose();
	}

	private static boolean isNear(Vec3 position) {
		Entity camera = Minecraft.getInstance()
			.getCameraEntity();
		return camera == null || position.closerThan(camera.getEyePosition(), VIEW_DISTANCE);
	}

	private static void draw(StopSelection selection, BlockState state, float flicker, PoseStack ms,
		MultiBufferSource buffer) {
		String text = selection.getText();
		if (text.isBlank() || !state.hasProperty(StopPanelBlock.FACING))
			return;

		Couple<Integer> colors =
			DyeHelper.getDyeColors(selection.isPickedAhead() ? DyeColor.WHITE : DyeColor.ORANGE);
		int bright = Color.mixColors(colors.getFirst(), colors.getSecond(), flicker / 4);
		int shadow = Color.mixColors(colors.getSecond(), 0, .35f);
		String hint = hint(selection);

		ms.pushPose();
		TransformStack.of(ms)
			.rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(state.getValue(StopPanelBlock.FACING))),
				Direction.UP)
			.translate(.5f, CENTRE_Y / 16, CENTRE_Z / 16)
			.rotateXDegrees(-LEAN)
			.translate(0, 0, .1f / 16);
		if (hint.isEmpty())
			drawLine(text, 0, 3, bright, shadow, ms, buffer);
		else {
			drawLine(text, .8f, 3, bright, shadow, ms, buffer);
			drawLine(hint, -1.6f, 1.5f, bright, shadow, ms, buffer);
		}
		ms.popPose();
	}

	/** The small second line: paused, or which way there is more to scroll to. */
	private static String hint(StopSelection selection) {
		if (selection.isPaused())
			return ControlsLang.component("stop_panel.paused")
				.getString();
		boolean more = selection.getPickedIndex() < selection.getStopCount() - 1;
		boolean less = selection.getPickedIndex() > 0;
		return more && less ? "\u25B2 \u25BC" : more ? "\u25B2" : less ? "\u25BC" : "";
	}

	/** One centred line, made smaller if it is too wide. {@code y} is its height above the middle of the screen. */
	private static void drawLine(String text, float y, float height, int bright, int shadow, PoseStack ms,
		MultiBufferSource buffer) {
		Font font = Minecraft.getInstance().font;
		int width = Math.max(1, font.width(text));
		float scale = Math.min(SCREEN_WIDTH / width, height / font.lineHeight) / 16f;
		float shadowOffset = .5f;

		ms.pushPose();
		ms.translate(0, y / 16f, 0);
		ms.scale(scale, -scale, scale);
		ms.translate(-width / 2f, -font.lineHeight / 2f, 0);
		NixieTubeRenderer.drawInWorldString(ms, buffer, text, bright);
		ms.translate(shadowOffset, shadowOffset, -1 / 16f);
		NixieTubeRenderer.drawInWorldString(ms, buffer, text, shadow);
		ms.popPose();
	}
}
