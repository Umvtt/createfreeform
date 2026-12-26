package dev.freeform.core;

import org.jetbrains.annotations.Nullable;

import dev.freeform.FreeformConfig;
import dev.freeform.api.RouteHandle;
import dev.freeform.api.RouteNode;
import dev.freeform.content.drive.RouteDriveBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public class RouteLookup {
	/** Walks back from any node to the drive at its start. */
	@Nullable
	public static RouteDriveBlockEntity driveOf(Level level, BlockPos nodePos) {
		BlockPos pos = nodePos;
		for (int i = 0; i < FreeformConfig.MAX_POINTS.get() && pos != null && level.isLoaded(pos); i++) {
			BlockEntity be = level.getBlockEntity(pos);
			if (be instanceof RouteDriveBlockEntity drive)
				return drive;
			if (!(be instanceof RouteNode node))
				return null;
			pos = node.previousNode();
		}
		return null;
	}

	@Nullable
	public static RouteHandle ofNode(Level level, BlockPos nodePos) {
		return driveOf(level, nodePos);
	}
}
