package dev.freeform.client.controls;

import java.lang.ref.WeakReference;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.ContraptionHandler;
import com.simibubi.create.content.contraptions.ContraptionHandlerClient;

import dev.freeform.content.controls.panel.StopPanelBlockEntity;
import dev.freeform.content.controls.panel.StopPanelMovement;
import dev.freeform.content.controls.panel.StopSelection;
import net.createmod.catnip.data.Couple;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;

/** Scrolling while looking at a stop panel picks a stop instead of a hotbar slot. */
public class StopPanelScrollHandler {

	public static void onMouseScrolled(InputEvent.MouseScrollingEvent event) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (mc.screen != null || mc.level == null || player == null || player.isSpectator()
			|| player.isShiftKeyDown())
			return;
		double delta = event.getScrollDeltaY();
		if (delta == 0)
			return;
		Target target = findTarget(mc, player);
		if (target == null)
			return;

		event.setCanceled(true);
		StopSelection selection = target.selection();
		// Away from 0, because one notch can be a little less than 1
		if (!selection.scroll((int) (delta > 0 ? Math.ceil(delta) : Math.floor(delta))))
			return;
		float pitch = Mth.lerp(selection.getPickedIndex() / (float) selection.getStopCount(), 1f, 1.5f);
		AllSoundEvents.SCROLL_VALUE.play(player.level(), player, target.pos(), 1, pitch);
	}

	@Nullable
	private static Target findTarget(Minecraft mc, LocalPlayer player) {
		// This ray already ends at the block the player looks at, so a build that it hits is in front of it
		Couple<Vec3> ray = ContraptionHandlerClient.getRayInputs(player);
		Vec3 origin = ray.getFirst();
		Vec3 end = ray.getSecond();
		AABB area = new AABB(origin, end).inflate(16);

		AbstractContraptionEntity closest = null;
		BlockHitResult closestHit = null;
		double closestDistance = Double.MAX_VALUE;
		for (WeakReference<AbstractContraptionEntity> reference : ContraptionHandler.loadedContraptions.get(mc.level)
			.values()) {
			AbstractContraptionEntity entity = reference.get();
			if (entity == null || entity.getContraption() == null || !entity.getBoundingBox()
				.intersects(area))
				continue;
			BlockHitResult hit = ContraptionHandlerClient.rayTraceContraption(origin, end, entity);
			if (hit == null)
				continue;
			double distance = entity.toGlobalVector(hit.getLocation(), 1)
				.distanceToSqr(origin);
			if (distance >= closestDistance)
				continue;
			closest = entity;
			closestHit = hit;
			closestDistance = distance;
		}

		if (closest != null) {
			StopSelection selection = StopPanelMovement.selectionAt(closest, closestHit.getBlockPos());
			return selection == null ? null
				: new Target(selection, BlockPos.containing(closest.toGlobalVector(closestHit.getLocation(), 1)));
		}

		if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
			&& mc.level.getBlockEntity(hit.getBlockPos()) instanceof StopPanelBlockEntity be)
			return new Target(be.getSelection(), hit.getBlockPos());
		return null;
	}

	/** @param pos where the click is heard */
	private record Target(StopSelection selection, BlockPos pos) {}
}
