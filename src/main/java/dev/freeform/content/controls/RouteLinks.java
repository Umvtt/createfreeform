package dev.freeform.content.controls;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import dev.freeform.api.NodeModule;
import dev.freeform.api.RouteHandle;
import dev.freeform.api.RouteNode;
import dev.freeform.api.RoutePhase;
import dev.freeform.api.RouteStop;
import dev.freeform.content.drive.RouteDriveBlockEntity;
import dev.freeform.content.module.StopModuleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Finds the route node that a clicked or nearby block stands for. */
public class RouteLinks {

	/** The node at this position, or the node that the module at this position sits on. Null for anything else. */
	@Nullable
	public static BlockPos nodeBehind(LevelReader level, BlockPos pos) {
		BlockEntity be = level.getBlockEntity(pos);
		if (be instanceof RouteNode)
			return pos.immutable();
		if (be instanceof NodeModule module && level.getBlockEntity(module.attachedNode()) instanceof RouteNode)
			return module.attachedNode();
		return null;
	}

	/**
	 * The closest node within {@code range} blocks, looking only at loaded chunks.
	 *
	 * @param stopsOnly only look for nodes with a stop module on them
	 */
	@Nullable
	public static BlockPos nearestNode(Level level, BlockPos around, int range, boolean stopsOnly) {
		BlockPos best = null;
		double bestDistance = (double) range * range;
		int minX = SectionPos.blockToSectionCoord(around.getX() - range);
		int maxX = SectionPos.blockToSectionCoord(around.getX() + range);
		int minZ = SectionPos.blockToSectionCoord(around.getZ() - range);
		int maxZ = SectionPos.blockToSectionCoord(around.getZ() + range);
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				if (!level.hasChunk(x, z))
					continue;
				// A copy, because looking up a block entity can change the chunk's own list.
				for (BlockEntity be : List.copyOf(level.getChunk(x, z)
					.getBlockEntities()
					.values())) {
					BlockPos node = null;
					if (be instanceof StopModuleBlockEntity stop)
						node = nodeBehind(level, stop.getBlockPos());
					else if (!stopsOnly && be instanceof RouteNode)
						node = be.getBlockPos();
					if (node == null)
						continue;
					double distance = be.getBlockPos()
						.distSqr(around);
					if (distance > bestDistance)
						continue;
					bestDistance = distance;
					best = node;
				}
			}
		}
		return best;
	}

	/** True if this node surely belongs to no route. False if the start of its line is not loaded. */
	public static boolean hasNoDrive(Level level, BlockPos nodePos) {
		BlockPos pos = nodePos;
		for (int i = 0; i < 256 && pos != null; i++) {
			if (!level.isLoaded(pos))
				return false;
			if (!(level.getBlockEntity(pos) instanceof RouteNode node))
				return true;
			if (node instanceof RouteDriveBlockEntity)
				return false;
			pos = node.previousNode();
		}
		return true;
	}

	/** The stop at a node, or null if that node is not a stop on this route. */
	@Nullable
	public static RouteStop stopAt(RouteHandle route, BlockPos nodePos) {
		for (RouteStop stop : route.stops())
			if (stop.pos()
				.equals(nodePos))
				return stop;
		return null;
	}

	/** Index of a node on the route, or -1. */
	public static int indexOf(RouteHandle route, @Nullable BlockPos nodePos) {
		return nodePos == null ? -1 : route.nodeAt(nodePos);
	}

	/** True if the build stands still at this node. */
	public static boolean restsAt(RouteHandle route, int node) {
		return route.currentNode() == node && switch (route.phase()) {
		case PLACED, RESTING, WAITING -> true;
		case MOVING, TURNING, HALTED, AWAY, NO_ROUTE -> false;
		};
	}

	/** Calls the build. True if it comes, is called already, or stands there. */
	public static boolean call(RouteHandle route, int node) {
		return restsAt(route, node) || route.pendingCalls()
			.contains(node) || route.call(node) || route.phase() == RoutePhase.HALTED && route.currentNode() == node;
	}
}
