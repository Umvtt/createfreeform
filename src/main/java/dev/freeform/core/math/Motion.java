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
	 * @param smoothTicks ticks from standing still to full speed, where a leg asks for nothing else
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

	/** How much speed one tick may add or take. */
	private double gain(Order order, int segment, double full) {
		Segment s = route.segments().get(segment);
		int ticks = s.spot() ? NodeSpec.DEFAULT_SMOOTH : route.node(s.from()).smoothTicks();
		return full / Math.max(1, ticks == NodeSpec.DEFAULT_SMOOTH ? order.smoothTicks() : ticks);
	}

	/** The most speed that still leaves room to slow down for the next halt and for slower legs before it. */
	private double speedLimit(Order order, int direction, double full) {
		double best = full * full;
		// The square of the speed that braking takes off up to the end of leg "at".
		double braked = 0;
		int at = segment;
		double length = direction > 0 ? route.segments().get(segment).length() - offset : offset;
		for (int guard = 0; guard < route.segments().size() && braked < best; guard++) {
			double legSpeed = fullSpeed(order, at);
			if (guard > 0)
				best = Math.min(best, braked + legSpeed * legSpeed);
			braked += 2 * gain(order, at, legSpeed) * length;
			if (isHalt(order, at, direction))
				return Math.sqrt(Math.min(best, braked));
			at = neighbour(at, direction);
			length = route.segments().get(at).length();
		}
		return Math.sqrt(best);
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
			double gain = gain(order, segment, full);
			if (going != direction) {
				speed = Math.max(0, speed - gain);
			} else {
				double allowed = Math.max(full * CREEP, speedLimit(order, direction, full));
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
