package dev.freeform.registry;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.OrientedRotatingVisual;
import com.tterrag.registrate.util.entry.BlockEntityEntry;

import dev.engine_room.flywheel.lib.model.Models;
import dev.freeform.Freeform;
import dev.freeform.client.render.RouteDriveRenderer;
import dev.freeform.client.render.WaypointRenderer;
import dev.freeform.content.drive.RouteDriveBlock;
import dev.freeform.content.drive.RouteDriveBlockEntity;
import dev.freeform.content.waypoint.WaypointBlockEntity;
import net.minecraft.core.Direction;

public class FreeformBlockEntities {
	public static final BlockEntityEntry<RouteDriveBlockEntity> ROUTE_DRIVE = Freeform.REGISTRATE
		.blockEntity("route_drive", RouteDriveBlockEntity::new)
		.visual(() -> (context, drive, partialTick) -> new OrientedRotatingVisual<>(context, drive, partialTick,
			Direction.SOUTH, drive.getBlockState().getValue(RouteDriveBlock.FACING).getOpposite(),
			Models.partial(AllPartialModels.SHAFT_HALF)))
		.validBlocks(FreeformBlocks.ROUTE_DRIVE)
		.renderer(() -> RouteDriveRenderer::new)
		.register();

	public static final BlockEntityEntry<WaypointBlockEntity> WAYPOINT = Freeform.REGISTRATE
		.blockEntity("waypoint", WaypointBlockEntity::new)
		.validBlocks(FreeformBlocks.WAYPOINT)
		.renderer(() -> WaypointRenderer::new)
		.register();

	public static void register() {}
}
