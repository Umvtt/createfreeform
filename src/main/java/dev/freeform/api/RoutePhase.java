package dev.freeform.api;

public enum RoutePhase {
	/** The build stands as real blocks. */
	PLACED,
	MOVING,
	TURNING,
	/** Counting down a wait. */
	WAITING,
	/** Resting with nothing to do, or held by a module. */
	RESTING,
	/** Halted through {@link RouteHandle#setHalted}, or the drive has no rotation. */
	HALTED,
	/** It moves or rests in a part of the world that is not loaded. Nobody can tell where. */
	AWAY,
	/** No carriage on the route, or fewer than two nodes. */
	NO_ROUTE
}
