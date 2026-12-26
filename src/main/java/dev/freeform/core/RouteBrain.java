package dev.freeform.core;

import java.util.ArrayList;
import java.util.List;

import dev.freeform.api.RouteStop;
import dev.freeform.api.RunMode;
import dev.freeform.core.math.NodeSpec;
import dev.freeform.core.math.Route;
import net.minecraft.nbt.CompoundTag;

/**
 * Decides where a build goes next. It lives in the drive while the build stands as blocks, and travels with the build
 * while it moves.
 */
public class RouteBrain {
	/** How long a named stop is kept, if no module asks for longer. */
	public static final int STOP_TICKS = 20;

	public RunMode mode = RunMode.CONTINUOUS;
	/** Redstone on the drive. */
	public boolean powered;
	public boolean halted;
	/** Where the current trip ends, -1 for no end (a loop) or no trip. */
	public int target = -1;
	/** 1 or -1 while a trip runs. */
	public int direction;
	/** Ticks left to rest here. */
	public int wait;
	/** The land ahead is not loaded, or the drive is gone. */
	public boolean blocked;
	/** No waypoint is left to go to. */
	public boolean lost;
	/** Asked to become blocks at the next node where it fits. */
	public boolean placeRequested;
	private int heading = 1;
	private boolean stepRequested;
	private List<Integer> calls = new ArrayList<>();

	public List<Integer> calls() {
		return List.copyOf(calls);
	}

	public boolean call(int node, int size) {
		if (node < 0 || node >= size || calls.contains(node))
			return false;
		calls.add(node);
		return true;
	}

	public void clearCalls() {
		calls.clear();
	}

	public void requestStep() {
		stepRequested = true;
	}

	/** The drive turns the other way now. A trip that runs by itself goes back. */
	public void reverse(RoutePlan plan) {
		heading = -heading;
		if (mode != RunMode.CONTINUOUS || direction == 0)
			return;
		direction = heading;
		target = plan.isLoop() ? -1 : heading > 0 ? plan.size() - 1 : 0;
	}

	public void faceForward(boolean forward) {
		heading = forward ? 1 : -1;
	}

	/** True if a build resting at {@code node} has somewhere to go right now. Changes nothing. */
	public boolean wantsToLeave(int node) {
		if (halted || lost)
			return false;
		return switch (mode) {
			case CONTINUOUS -> !powered;
			case STEP -> stepRequested;
			case ON_CALL -> calls.stream().anyMatch(call -> call != node);
		};
	}

	/** Picks the next trip from {@code node}. False if there is none. */
	public boolean depart(RoutePlan plan, int node) {
		calls.remove((Integer) node);
		if (!wantsToLeave(node))
			return false;
		Route route = plan.route();
		int last = plan.size() - 1;
		switch (mode) {
			case CONTINUOUS -> {
				if (route.isLoop()) {
					target = -1;
				} else {
					turnAtTheEnds(route, node);
					target = heading > 0 ? last : 0;
				}
				direction = heading;
			}
			case STEP -> {
				stepRequested = false;
				turnAtTheEnds(route, node);
				target = nextStop(plan, node);
				direction = heading;
			}
			case ON_CALL -> {
				target = calls.get(0);
				direction = directionTo(route, node, target);
			}
		}
		return true;
	}

	private void turnAtTheEnds(Route route, int node) {
		if (route.isLoop())
			return;
		if (node == route.size() - 1)
			heading = -1;
		if (node == 0)
			heading = 1;
	}

	private int nextStop(RoutePlan plan, int node) {
		Route route = plan.route();
		int size = plan.size();
		boolean anyStops = !plan.stops().isEmpty();
		int at = node;
		for (int i = 0; i < size; i++) {
			int next = at + heading;
			if (route.isLoop())
				next = Math.floorMod(next, size);
			else if (next < 0 || next >= size)
				return at;
			at = next;
			if (!anyStops || route.node(at).isStop())
				return at;
		}
		return at;
	}

	private static int directionTo(Route route, int from, int to) {
		if (!route.isLoop())
			return to > from ? 1 : -1;
		double forward = 0;
		double total = 0;
		for (Route.Segment segment : route.segments()) {
			if (segment.spot())
				continue;
			total += segment.length();
			if (Math.floorMod(segment.from() - from, route.size()) < Math.floorMod(to - from, route.size()))
				forward += segment.length();
		}
		return forward <= total / 2 ? 1 : -1;
	}

	/** True if a moving build has to come to rest at this node. */
	public boolean haltsAt(Route route, int node) {
		NodeSpec spec = route.node(node);
		if (lost || node == target || spec.waitTicks() > 0 || spec.mayHold())
			return true;
		return switch (mode) {
			case CONTINUOUS -> spec.isStop() || powered;
			case STEP -> false;
			case ON_CALL -> calls.contains(node);
		};
	}

	/** The build came to rest at this node. */
	public void arrive(Route route, int node) {
		NodeSpec spec = route.node(node);
		wait = spec.waitTicks();
		if (mode == RunMode.CONTINUOUS && spec.isStop() || mode == RunMode.ON_CALL && calls.contains(node))
			wait = Math.max(wait, STOP_TICKS);
		calls.remove((Integer) node);
		if (node == target) {
			target = -1;
			direction = 0;
		}
		endTripAtDeadEnd(route, node);
	}

	/** Someone wants it to stay here: forget the trip and all calls. */
	public void endTrip() {
		calls.clear();
		stepRequested = false;
		target = -1;
		direction = 0;
	}

	/** Ends a trip that points out of an open route, which happens when the route was changed on the way. */
	public void endTripAtDeadEnd(Route route, int node) {
		if (direction != 0 && !route.isLoop() && node == (direction > 0 ? route.size() - 1 : 0)) {
			target = -1;
			direction = 0;
		}
	}

	/** The build went by. Whoever called it here has seen it. */
	public void pass(int node) {
		calls.remove((Integer) node);
	}

	/** True if the build only rests halfway its trip. */
	public boolean isOnTrip() {
		return direction != 0;
	}

	/** Moves everything over to a route that was changed. */
	public void remap(RoutePlan from, RoutePlan to) {
		List<Integer> moved = new ArrayList<>();
		for (int call : calls) {
			int index = call < from.size() ? to.indexOf(from.entry(call).pos()) : -1;
			if (index != -1)
				moved.add(index);
		}
		calls = moved;
		if (target == -1)
			return;
		target = target < from.size() ? to.indexOf(from.entry(target).pos()) : -1;
		// Its goal is gone, so the trip ends here.
		if (target == -1)
			direction = 0;
	}

	public String nameOf(RoutePlan plan, int node) {
		for (RouteStop stop : plan.stops())
			if (stop.node() == node)
				return stop.name();
		return String.valueOf(node);
	}

	public CompoundTag write() {
		CompoundTag tag = new CompoundTag();
		tag.putByte("Mode", (byte) mode.ordinal());
		tag.putBoolean("Powered", powered);
		tag.putBoolean("Halted", halted);
		tag.putInt("Target", target);
		tag.putByte("Direction", (byte) direction);
		tag.putInt("Wait", wait);
		tag.putByte("Heading", (byte) heading);
		tag.putBoolean("Step", stepRequested);
		tag.putBoolean("Blocked", blocked);
		tag.putBoolean("Lost", lost);
		tag.putBoolean("Place", placeRequested);
		tag.putIntArray("Calls", calls);
		return tag;
	}

	public void read(CompoundTag tag) {
		if (tag.isEmpty())
			return;
		RunMode[] modes = RunMode.values();
		mode = modes[Math.floorMod(tag.getByte("Mode"), modes.length)];
		powered = tag.getBoolean("Powered");
		halted = tag.getBoolean("Halted");
		target = tag.getInt("Target");
		direction = Integer.signum(tag.getByte("Direction"));
		wait = tag.getInt("Wait");
		heading = tag.getByte("Heading") < 0 ? -1 : 1;
		stepRequested = tag.getBoolean("Step");
		blocked = tag.getBoolean("Blocked");
		lost = tag.getBoolean("Lost");
		placeRequested = tag.getBoolean("Place");
		calls = new ArrayList<>();
		for (int call : tag.getIntArray("Calls"))
			calls.add(call);
	}
}
