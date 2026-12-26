package dev.freeform.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import dev.freeform.content.waypoint.WaypointBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public class WaypointRenderer extends SafeBlockEntityRenderer<WaypointBlockEntity> {
	public WaypointRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	protected void renderSafe(WaypointBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
		int light, int overlay) {
		RouteRailRenderer.render(be, partialTicks, ms, buffer, light);
	}

	@Override
	public boolean shouldRenderOffScreen(WaypointBlockEntity be) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 192;
	}
}
