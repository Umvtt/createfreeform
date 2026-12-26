package dev.freeform.api;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** The drive or a waypoint. */
public interface RouteNode {
	BlockPos nodePos();

	/** The side the carriage passes on. */
	Direction carriageSide();

	@Nullable
	BlockPos nextNode();

	@Nullable
	BlockPos previousNode();

	/** Client side: points along the leg to the next node, relative to the lower corner of this block. Empty if unlinked. */
	List<Vec3> railPoints();

	/** The block position where the carriage stands at this node. */
	default BlockPos carriagePos() {
		return nodePos().relative(carriageSide());
	}
}
