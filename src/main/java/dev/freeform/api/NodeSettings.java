package dev.freeform.api;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Direction.Axis;

/** Collects what the modules on one node ask for. Several modules on one node add up. */
public interface NodeSettings {
	/** Turn about a world axis, counter-clockwise seen from its positive end. Any number of degrees. */
	void turn(Axis axis, float degrees, TurnMode mode);

	/** Extra waiting time here. Waits add up. */
	void waitTicks(int ticks);

	/** Multiplies the travel speed of the leg that starts here (0.1 to 4). Factors multiply. */
	void speedFactor(float factor);

	/**
	 * Ticks from standing still to full speed, and back, on the leg that starts here, in both directions. 0 is at once.
	 * The longest wins. A leg where nobody asks for this takes 15.
	 */
	default void smoothTicks(int ticks) {}

	/** Rounds the corner at this node, in blocks. The largest wins; it is limited to half of the shorter leg. */
	void cornerRadius(float blocks);

	/** Makes this node a stop. An empty name gets a number. */
	void stop(@Nullable String name);
}
