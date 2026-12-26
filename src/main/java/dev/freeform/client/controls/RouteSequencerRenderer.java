package dev.freeform.client.controls;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;

import dev.freeform.client.FreeformPartials;
import dev.freeform.client.render.PartialRender;
import dev.freeform.content.controls.sequencer.RouteSequencerBlock;
import dev.freeform.content.controls.sequencer.RouteSequencerBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.world.level.block.state.BlockState;

/** Draws the drum, which the block model leaves out. It rolls on with every step. */
public class RouteSequencerRenderer extends SmartBlockEntityRenderer<RouteSequencerBlockEntity> {
	public RouteSequencerRenderer(Context context) {
		super(context);
	}

	@Override
	protected void renderSafe(RouteSequencerBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
		int light, int overlay) {
		super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
		BlockState state = be.getBlockState();
		PartialRender.rolling(FreeformPartials.ROUTE_SEQUENCER_DRUM, state, state.getValue(RouteSequencerBlock.FACING),
			be.drum(partialTicks), 11, 5, ms, buffer, light);
	}
}
