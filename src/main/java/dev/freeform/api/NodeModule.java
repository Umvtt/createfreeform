package dev.freeform.api;

import net.minecraft.core.BlockPos;

/** Implemented by the block entity of a module that sits against a route node. Server side unless noted. */
public interface NodeModule {
	/** The position of the node this module is stuck to. Modules pointing elsewhere are ignored. */
	BlockPos attachedNode();

	/** Called whenever the route is read, on both sides. Must only read this block entity. */
	void contribute(NodeSettings settings);

	/** The build came to rest at this node, or passed it without stopping (see {@link NodeVisit#stopping()}). */
	default void onArrive(NodeVisit visit) {}

	/** The build left this node. */
	default void onDepart(NodeVisit visit) {}

	/** Asked every tick while the build rests here. True keeps it waiting. Makes the node one where the build halts. */
	default boolean holdsDeparture(NodeVisit visit) {
		return false;
	}

	/** True if {@link #holdsDeparture} may ever answer true, so the build has to halt here to ask. */
	default boolean mayHold() {
		return false;
	}
}
