package dev.freeform.core.math;

import java.util.List;

/**
 * One node as the motion sees it.
 *
 * @param pos          where the pivot is at this node
 * @param wayTurns     turns made during the leg that ends here
 * @param spotTurns    turns made standing still after arriving
 * @param speedFactor  for the leg that starts here
 * @param smoothTicks  ticks to full speed on the leg that starts here, or {@link #DEFAULT_SMOOTH}
 * @param cornerRadius 0 for a sharp corner
 * @param stopName     null if this is no named stop
 * @param mayHold      a module here may keep the build waiting
 */
public record NodeSpec(V3 pos, List<Turn> wayTurns, List<Turn> spotTurns, int waitTicks, float speedFactor,
	int smoothTicks, float cornerRadius, String stopName, boolean mayHold) {

	/** For {@link #smoothTicks}: nobody asked for anything. */
	public static final int DEFAULT_SMOOTH = -1;

	public record Turn(int axis, float degrees) {}

	public static NodeSpec plain(double x, double y, double z) {
		return new NodeSpec(new V3(x, y, z), List.of(), List.of(), 0, 1, DEFAULT_SMOOTH, 0, null, false);
	}

	public boolean isStop() {
		return stopName != null;
	}

	/** True if the pivot has to go exactly through this node, so its corner can't be rounded. */
	public boolean isExact() {
		return isStop() || mayHold || waitTicks > 0 || !spotTurns.isEmpty();
	}
}
