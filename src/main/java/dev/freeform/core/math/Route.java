package dev.freeform.core.math;

import java.util.ArrayList;
import java.util.List;

import dev.freeform.core.math.NodeSpec.Turn;

/**
 * The whole route as a row of segments. A segment is either a leg (length in blocks) or a turn on the spot (length in
 * degrees). Node k is fully reached at the end of its own turn on the spot.
 */
public class Route {
	private static final int CORNER_STEPS = 12;

	/** @param node the node this segment ends at. {@code from} is the node before it. */
	public record Segment(int from, int node, boolean spot, double length, Curve curve, List<Turn> turns) {}

	private final List<NodeSpec> nodes;
	private final boolean loop;
	private final List<Segment> segments = new ArrayList<>();
	/** Orientation at the start of each segment, plus one entry for the end of the last. */
	private final List<Quat> startTurns = new ArrayList<>();
	/** The segment that ends at each node. -1 for the first node of an open route. */
	private final int[] lastSegment;

	public Route(List<NodeSpec> nodes, boolean loop) {
		this.nodes = List.copyOf(nodes);
		this.loop = loop && nodes.size() > 1;
		lastSegment = new int[nodes.size()];
		lastSegment[0] = -1;
		int legs = this.loop ? nodes.size() : nodes.size() - 1;
		for (int from = 0; from < legs; from++) {
			int to = (from + 1) % nodes.size();
			NodeSpec target = nodes.get(to);
			Curve curve = leg(from, to);
			// Two nodes at the same place still get a tiny leg, so every node has one.
			segments.add(new Segment(from, to, false, Math.max(curve.length(), 1e-3), curve, target.wayTurns()));
			if (!target.spotTurns().isEmpty()) {
				double degrees = 0;
				for (Turn turn : target.spotTurns())
					degrees = Math.max(degrees, Math.abs(turn.degrees()));
				if (degrees > 0)
					segments.add(new Segment(to, to, true, degrees, null, target.spotTurns()));
			}
			lastSegment[to] = segments.size() - 1;
		}
		Quat turn = Quat.IDENTITY;
		startTurns.add(turn);
		for (Segment segment : segments) {
			turn = turned(segment.turns(), 1).mul(turn);
			startTurns.add(turn);
		}
	}

	private static Quat turned(List<Turn> turns, double fraction) {
		Quat result = Quat.IDENTITY;
		for (Turn turn : turns)
			result = Quat.about(turn.axis(), turn.degrees() * fraction).mul(result);
		return result;
	}

	/** How far before and after the node its corner starts to bend. */
	private double cornerReach(int node) {
		NodeSpec spec = nodes.get(node);
		if (spec.isExact() || spec.cornerRadius() <= 0)
			return 0;
		if (!loop && (node == 0 || node == nodes.size() - 1))
			return 0;
		int size = nodes.size();
		double before = spec.pos().distance(nodes.get((node + size - 1) % size).pos());
		double after = spec.pos().distance(nodes.get((node + 1) % size).pos());
		return Math.min(spec.cornerRadius(), Math.min(before, after) / 2);
	}

	private V3 corner(int node, double reach, double t) {
		int size = nodes.size();
		V3 at = nodes.get(node).pos();
		V3 before = nodes.get((node + size - 1) % size).pos();
		V3 after = nodes.get((node + 1) % size).pos();
		V3 in = at.lerp(before, reach / at.distance(before));
		V3 out = at.lerp(after, reach / at.distance(after));
		return in.lerp(at, t).lerp(at.lerp(out, t), t);
	}

	private Curve leg(int from, int to) {
		Curve curve = new Curve();
		double start = cornerReach(from);
		double end = cornerReach(to);
		if (start > 0)
			for (int i = 0; i <= CORNER_STEPS; i++)
				curve.add(corner(from, start, 0.5 + 0.5 * i / CORNER_STEPS));
		else
			curve.add(nodes.get(from).pos());
		if (end > 0)
			for (int i = 0; i <= CORNER_STEPS; i++)
				curve.add(corner(to, end, 0.5 * i / CORNER_STEPS));
		else
			curve.add(nodes.get(to).pos());
		return curve.finish();
	}

	public List<NodeSpec> nodes() {
		return nodes;
	}

	public NodeSpec node(int index) {
		return nodes.get(index);
	}

	public int size() {
		return nodes.size();
	}

	public boolean isLoop() {
		return loop;
	}

	public List<Segment> segments() {
		return segments;
	}

	public int lastSegmentOf(int node) {
		return loop && lastSegment[node] == -1 ? segments.size() - 1 : lastSegment[node];
	}

	/** Orientation at a node, if the route was started unturned at node 0. For node 0 of a loop: before the first lap. */
	public Quat turnAt(int node) {
		return node == 0 ? Quat.IDENTITY : startTurns.get(lastSegment[node] + 1);
	}

	/** What one lap of a loop adds. */
	public Quat lapTurn() {
		return startTurns.get(segments.size());
	}

	public Pose pose(int segmentIndex, double offset, Quat base) {
		Segment segment = segments.get(segmentIndex);
		double fraction = Math.max(0, Math.min(1, offset / segment.length()));
		V3 pos = segment.spot() ? nodes.get(segment.node()).pos() : segment.curve().at(fraction * segment.curve().length());
		double eased = segment.spot() ? fraction : fraction * fraction * (3 - 2 * fraction);
		Quat turn = segment.turns().isEmpty() ? startTurns.get(segmentIndex)
			: turned(segment.turns(), eased).mul(startTurns.get(segmentIndex));
		return new Pose(pos, turn.mul(base));
	}
}
