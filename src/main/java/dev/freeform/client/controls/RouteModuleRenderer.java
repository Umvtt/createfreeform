package dev.freeform.client.controls;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.freeform.client.FreeformPartials;
import dev.freeform.client.render.PartialRender;
import dev.freeform.content.module.CurveModuleBlockEntity;
import dev.freeform.content.module.RouteModuleBlock;
import dev.freeform.content.module.RouteModuleBlockEntity;
import dev.freeform.content.module.SpeedModuleBlockEntity;
import dev.freeform.content.module.TurnModuleBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Draws the hand or slider that shows a module's setting. */
public class RouteModuleRenderer<T extends RouteModuleBlockEntity> extends SmartBlockEntityRenderer<T> {
	public RouteModuleRenderer(Context context) {
		super(context);
	}

	@Override
	protected void renderSafe(T be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
		int overlay) {
		super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
		BlockState state = be.getBlockState();
		Direction facing = state.getValue(RouteModuleBlock.FACING);
		float hand = be.hand(partialTicks);
		if (be instanceof CurveModuleBlockEntity) {
			PartialRender.sliding(FreeformPartials.CURVE_MODULE_SLIDER, state, facing, hand, ms, buffer, light);
			return;
		}
		PartialModel part = be instanceof TurnModuleBlockEntity ? FreeformPartials.TURN_MODULE_HAND
			: be instanceof SpeedModuleBlockEntity ? FreeformPartials.SPEED_MODULE_HAND
				: FreeformPartials.WAIT_MODULE_HAND;
		PartialRender.spinning(part, state, facing, hand, ms, buffer, light);
	}
}
