package dev.freeform.registry;

import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.simibubi.create.foundation.data.SharedProperties;
import com.tterrag.registrate.util.entry.BlockEntry;

import dev.freeform.Freeform;
import dev.freeform.content.carriage.CarriageBlock;
import dev.freeform.content.drive.RouteDriveBlock;
import dev.freeform.content.waypoint.WaypointBlock;
import dev.freeform.content.waypoint.WaypointItem;
import net.minecraft.world.level.material.MapColor;

public class FreeformBlocks {
	private static final CreateRegistrate REGISTRATE = Freeform.REGISTRATE;

	public static final BlockEntry<RouteDriveBlock> ROUTE_DRIVE = REGISTRATE.block("route_drive", RouteDriveBlock::new)
		.initialProperties(SharedProperties::stone)
		.properties(p -> p.noOcclusion().mapColor(MapColor.PODZOL))
		.onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 4.0))
		.simpleItem()
		.register();

	public static final BlockEntry<WaypointBlock> WAYPOINT = REGISTRATE.block("waypoint", WaypointBlock::new)
		.initialProperties(SharedProperties::stone)
		.properties(p -> p.noOcclusion().mapColor(MapColor.PODZOL))
		.item(WaypointItem::new)
		.build()
		.register();

	public static final BlockEntry<CarriageBlock> CARRIAGE = REGISTRATE.block("carriage", CarriageBlock::new)
		.initialProperties(SharedProperties::stone)
		.properties(p -> p.noOcclusion().mapColor(MapColor.PODZOL))
		.simpleItem()
		.register();

	public static void register() {}
}
