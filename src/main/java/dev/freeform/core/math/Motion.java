package dev.freeform.core.math;

import java.util.function.IntPredicate;

import dev.freeform.core.math.Route.Segment;

/**
 * Moves along a {@link Route}, with soft starts and stops. Server and client run this same code, so only a few numbers
 * have to travel between them.
 */
public class Motion {
	/** Slowest speed while closing in on a halt, as a share of full speed. */
	private static final double CREEP = 0.06;

	public interface Listener {
		/** The build went through this node without halting. */
		void passed(int node);

		/** The build halted exactly at this node. */
		void arrived(int node);
	}

	/**
	 * @param moveSpeed   blocks per tick at speed factor 1
	 * @param maxMove     most blocks per tick, with any speed factor
	 * @param turnSpeed   degrees per tick
	 * @param maxTurn     most degrees per tick, so the far end of a large build doesn't race
	 * @param direction   1 towards higher nodes, -1 back, 0 to come to a halt right here
	 * @param smoothTicks ticks from standing still to full speed
	 * @param haltAt      nodes to halt at
	 */
	public record Order(double moveSpeed, double maxMove, double turnSpeed, double maxTurn, int direction, int smoothTicks,
		IntPredicate haltAt) {}

	private final Route route;
	private int segment;
	private double offset;
	private double velocity;
	private boolean resting;
	private int node;
	private Quat base;

	/** Starts at rest at a node, standing as it is now. */
	public Motion(Route route, int node) {
		this(route, node, Quat.IDENTITY);
	}

	public Motion(Route route, int node, Quat orientation) {
		this.route = route;
		restAt(node);
		base = route.turnAt(node).inverse().mul(orientation);
	}

	/** Restores a state read from {@link #segment()}, {@link #offset()} and so on. */
	public Motion(Route route, int segment, double offset, double velocity, boolean resting, int node, Quat base) {
		this.route = route;
		this.segment = Math.max(0, Math.min(segment, route.segments().size() - 1));
		this.offset = Math.max(0, Math.min(offset, route.segments().get(this.segment).length()));
		this.velocity = velocity;
		this.resting = resting;
		this.node = Math.max(0, Math.min(node, route.size() - 1));
		this.base = base;
	}

	private void restAt(int node) {
		this.node = node;
		resting = true;
		velocity = 0;
		if (node == 0) {
			segment = 0;
			offset = 0;
			return;
		}
		segment = route.lastSegmentOf(node);
		offset = route.segments().get(segment).length();
	}

	/** The node at the border after {@code segment}, or -1 if it only separates a leg from its turn on the spot. */
	private int nodeAfter(int segment) {
		int target = route.segments().get(segment).node();
		return route.lastSegmentOf(target) == segment ? target : -1;
	}

	private int nodeBefore(int segment) {
		if (segment == 0)
			return 0;
		return nodeAfter(segment - 1);
	}

	/** The next segment in a direction, or -1 at the end of an open route. */
	private int neighbour(int segment, int direction) {
		int next = segment + direction;
		int size = route.segments().size();
		if (next >= 0 && next < size)
			return next;
		return route.isLoop() ? (next + size) % size : -1;
	}

	private double fullSpeed(Order order, int segment) {
		Segment s = route.segments().get(segment);
		if (s.spot())
			return Math.min(order.turnSpeed(), order.maxTurn());
		double speed = Math.min(order.maxMove(), order.moveSpeed() * route.node(s.from()).speedFactor());
		double degrees = 0;
		for (NodeSpec.Turn turn : s.turns())
			degrees += Math.abs(turn.degrees());
		// The middle of an eased turn is 1.5 times as fast as its average.
		return degrees == 0 ? speed : Math.min(speed, order.maxTurn() * s.length() / (1.5 * degrees));
	}

	private boolean isHalt(Order order, int segment, int direction) {
		int next = neighbour(segment, direction);
		if (next == -1)
			return true;
		if (route.segments().get(next).spot() != route.segments().get(segment).spot())
			return true;
		int node = direction > 0 ? nodeAfter(segment) : nodeBefore(segment);
		return node != -1 && order.haltAt().test(node);
	}

	private double distanceToHalt(Order order, int direction, double enough) {
		double distance = direction > 0 ? route.segments().get(segment).length() - offset : offset;
		int at = segment;
		for (int guard = 0; guard < route.segments().size(); guard++) {
			if (distance >= enough || isHalt(order, at, direction))
				return distance;
			at = neighbour(at, direction);
			distance += route.segments().get(at).length();
		}
		return distance;
	}

	/** One tick. {@code scale} is below 1 when a client slows down to match a struggling server. */
	public void step(Order order, double scale, Listener listener) {
		int direction = order.direction();
		if (resting) {
			if (direction == 0 || order.moveSpeed() <= 0)
				return;
			if (!leaveNode(direction))
				return;
		}

		double full = fullSpeed(order, segment);
		int going = velocity != 0 ? (velocity > 0 ? 1 : -1) : direction;
		if (going == 0)
			return;
		double speed = Math.abs(velocity);
		if (full <= 0) {
			speed = speed < 0.02 ? 0 : speed * 0.6;
		} else {
			double gain = full / Math.max(1, order.smoothTicks());
			if (going != direction) {
				speed = Math.max(0, speed - gain);
			} else {
				double left = distanceToHalt(order, direction, full * full / gain + full);
				double allowed = Math.max(full * CREEP, Math.min(full, Math.sqrt(2 * gain * left)));
				speed = speed < allowed ? Math.min(allowed, speed + gain) : Math.max(allowed, speed - 2 * gain);
			}
		}
		velocity = going * speed;
		advance(order, going, speed * scale, going == direction, listener);
	}

	private boolean leaveNode(int direction) {
		if (direction > 0 && offset > 0) {
			int next = neighbour(segment, 1);
			if (next == -1)
				return false;
			if (next == 0)
				base = route.lapTurn().mul(base);
			segment = next;
			offset = 0;
		} else if (direction < 0 && offset == 0) {
			int next = neighbour(segment, -1);
			if (next == -1)
				return false;
			if (segment == 0)
				base = route.lapTurn().inverse().mul(base);
			segment = next;
			offset = route.segments().get(segment).length();
		}
		resting = false;
		return true;
	}

	private void advance(Order order, int going, double distance, boolean mayHalt, Listener listener) {
		for (int guard = 0; guard < 64 && distance > 0; guard++) {
			double length = route.segments().get(segment).length();
			double left = going > 0 ? length - offset : offset;
			if (distance < left - 1e-7) {
				offset += going * distance;
				return;
			}
			distance -= left;
			offset = going > 0 ? length : 0;
			int reached = going > 0 ? nodeAfter(segment) : nodeBefore(segment);
			int next = neighbour(segment, going);
			boolean halt = next == -1 || reached != -1 && mayHalt && order.haltAt().test(reached);
			if (reached != -1)
				node = reached;
			if (halt) {
				velocity = 0;
				resting = true;
				listener.arrived(node);
				return;
			}
			if (reached != -1)
				listener.passed(reached);
			boolean change = route.segments().get(next).spot() != route.segments().get(segment).spot();
			if (going > 0 && next == 0)
				base = route.lapTurn().mul(base);
			if (going < 0 && segment == 0)
				base = route.lapTurn().inverse().mul(base);
			segment = next;
			offset = going > 0 ? 0 : route.segments().get(segment).length();
			if (change) {
				velocity = 0;
				return;
			}
		}
	}

	public Pose pose() {
		return route.pose(segment, offset, base);
	}

	public Route route() {
		return route;
	}

	public int segment() {
		return segment;
	}

	public double offset() {
		return offset;
	}

	/** Blocks or degrees per tick, negative when going back. */
	public double velocity() {
		return velocity;
	}

	public boolean isResting() {
		return resting;
	}

	/** The node it rests at or went through last. */
	public int node() {
		return node;
	}

	public boolean isTurningOnTheSpot() {
		return !resting && route.segments().get(segment).spot();
	}

	public Quat base() {
		return base;
	}
}
