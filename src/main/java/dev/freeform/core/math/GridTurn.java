package dev.freeform.core.math;


/** A turn that real blocks can take: quarter turns about one axis. */
public record GridTurn(int axis, int quarters) {
	public static final GridTurn NONE = new GridTurn(1, 0);

	public Quat toQuat() {
		return Quat.about(axis, quarters * 90);
	}

	public float degrees() {
		return quarters * 90f;
	}

	/** The matching turn, or null if blocks can't stand like that. */
	public static GridTurn exact(Quat q) {
		GridTurn turn = nearest(q);
		return turn.toQuat().angleTo(q) < 0.5 ? turn : null;
	}

	public static GridTurn nearest(Quat q) {
		GridTurn best = NONE;
		double bestAngle = q.angleTo(Quat.IDENTITY);
		for (int axis : new int[] { 1, 0, 2 })
			for (int quarters = 1; quarters < 4; quarters++) {
				GridTurn turn = new GridTurn(axis, quarters);
				double angle = turn.toQuat().angleTo(q);
				if (angle < bestAngle - 1e-6) {
					best = turn;
					bestAngle = angle;
				}
			}
		return best;
	}
}
