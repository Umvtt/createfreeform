package dev.freeform.content.controls.panel;

import java.util.Comparator;

import org.apache.commons.lang3.tuple.MutablePair;
import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.freeform.api.RouteHandle;
import dev.freeform.client.controls.StopPanelRenderer;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class StopPanelMovement implements MovementBehaviour {

	/** Client side: the state of a panel on a moving build. Null if there is none, or before its first tick. */
	@Nullable
	public static StopSelection selectionAt(AbstractContraptionEntity entity, BlockPos localPos) {
		if (entity.getContraption() == null)
			return null;
		MutablePair<StructureBlockInfo, MovementContext> actor = entity.getContraption()
			.getActorAt(localPos);
		return actor != null && actor.right != null && actor.right.temporaryData instanceof StopSelection selection
			? selection
			: null;
	}

	@Override
	@Nullable
	public ItemStack canBeDisabledVia(MovementContext context) {
		return null;
	}

	@Override
	public void tick(MovementContext context) {
		AbstractContraptionEntity entity = context.contraption.entity;
		if (!context.world.isClientSide || entity == null || context.position == null)
			return;
		if (!(context.temporaryData instanceof StopSelection))
			context.temporaryData = new StopSelection();
		StopSelection selection = (StopSelection) context.temporaryData;
		CatnipServices.PLATFORM.executeOnClientOnly(() -> () -> StopListRequestPacket.sendIfNeeded(selection,
			entity.getId(), context.localPos, context.position));
	}

	/** Leaves the closest stop behind for the placed panel, so that it still knows its route. */
	@Override
	public void stopMoving(MovementContext context) {
		AbstractContraptionEntity entity = context.contraption.entity;
		if (context.world.isClientSide || entity == null || context.blockEntityData == null)
			return;
		RouteHandle route = RouteHandle.ofEntity(entity);
		if (route == null)
			return;
		Vec3 position = context.position == null ? entity.position() : context.position;
		route.stops()
			.stream()
			.min(Comparator.comparingDouble(stop -> stop.pos()
				.distToCenterSqr(position)))
			.ifPresent(stop -> {
				context.blockEntityData.put(StopPanelBlockEntity.ROUTE_NODE, NbtUtils.writeBlockPos(stop.pos()));
				context.blockEntityData.remove(StopPanelBlockEntity.SAVED_AT);
			});
	}

	@Override
	public boolean disableBlockEntityRendering() {
		return true;
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void renderInContraption(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionMatrices matrices, MultiBufferSource buffer) {
		StopPanelRenderer.renderInContraption(context, renderWorld, matrices, buffer);
	}
}
