package dev.freeform.api;

import net.minecraft.core.BlockPos;

/** A block entity next to the drive that decides where the build goes. While present, the run mode is ON_CALL. */
public interface RouteController {
	BlockPos attachedDrive();

	/** False hands the run mode back to the drive. */
	default boolean isControlling() {
		return true;
	}

	/** Server side, each tick, while the route is loaded. */
	default void controlTick(RouteHandle route) {}
}
