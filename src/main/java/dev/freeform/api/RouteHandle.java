package dev.freeform.api;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import dev.freeform.core.RouteLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Everything a button, panel or sequencer may ask or tell a route. Change things on the server only. */
public interface RouteHandle {
	RoutePhase phase();

	RunMode runMode();

	int nodeCount();

	/** The node the build rests at or passed last. */
	int currentNode();

	/** Where it is heading, or -1. */
	int targetNode();

	List<RouteStop> stops();

	/** The index of a drive or waypoint on this route, or -1. */
	int nodeAt(BlockPos nodePos);

	/** Adds a node to the list of calls. False if it is not on the route or already called. */
	boolean call(int node);

	default boolean call(String stopName) {
		for (RouteStop stop : stops())
			if (stop.name().equals(stopName))
				return call(stop.node());
		return false;
	}

	List<Integer> pendingCalls();

	void clearCalls();

	/** Freezes the build where it is, also between nodes. */
	void setHalted(boolean halted);

	boolean isHalted();

	/** The route that a drive or waypoint belongs to. Null if it is not linked to a drive or that part is not loaded. */
	@Nullable
	static RouteHandle ofNode(Level level, BlockPos nodePos) {
		return RouteLookup.ofNode(level, nodePos);
	}

	/** The route of a moving build, also when its drive is not loaded. Null for other entities. */
	@Nullable
	static RouteHandle ofEntity(Entity entity) {
		return entity instanceof RouteHandle handle ? handle : null;
	}
}
