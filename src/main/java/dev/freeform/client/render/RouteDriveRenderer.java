package dev.freeform.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;

import dev.freeform.client.FreeformPartials;
import dev.freeform.content.drive.RouteDriveBlock;
import dev.freeform.content.drive.RouteDriveBlockEntity;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public class RouteDriveRenderer extends KineticBlockEntityRenderer<RouteDriveBlockEntity> {
	public RouteDriveRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void renderSafe(RouteDriveBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
		int light, int overlay) {
		super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
		BlockState state = be.getBlockState();
		Direction facing = state.getValue(RouteDriveBlock.FACING);
		float shaft = (float) Math.toDegrees(getAngleForBe(be, be.getBlockPos(), facing.getAxis()));
		PartialRender.spinning(FreeformPartials.ROUTE_DRIVE_WHEEL, state, facing,
			PartialRender.inStepWithShaft(facing, shaft), ms, buffer, light);
		RouteRailRenderer.render(be, partialTicks, ms, buffer, light);
	}

	@Override
	protected SuperByteBuffer getRotatedModel(RouteDriveBlockEntity be, BlockState state) {
		return CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state,
			state.getValue(RouteDriveBlock.FACING).getOpposite());
	}

	@Override
	public boolean shouldRenderOffScreen(RouteDriveBlockEntity be) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 192;
	}
}
