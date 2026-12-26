package dev.freeform.content.controls.sequencer;

import java.util.List;

/** Works through the steps, one call of {@link #tick} per game tick. Free of Minecraft classes, so it can be tested alone. */
public class SequenceRunner {
	/** Ticks between two tries to call a stop. */
	public static final int RETRY_TICKS = 20;

	public record Step(StepType type, int value) {}

	/** What the runner needs to know about the route. Nodes are given by their index. */
	public interface Route {
		/** The node the build rests at or passed last. */
		int currentNode();

		/** True if the build stands still and has nothing to do. */
		boolean isResting();

		/** True while the build still has to go to this node or is on its way. */
		boolean isCalled(int node);

		boolean call(int node);

		/** The node that a GO_TO step means, or -1 if it can't be found. */
		int nodeOf(int step);

		/** All stops, lowest first. */
		List<Integer> stopNodes();
	}

	/** Everything that has to be saved. */
	public record State(boolean running, int step, boolean begun, int timer, boolean callSent, int target,
		int[] repeats) {}

	private List<Step> steps = List.of();
	private StartMode startMode = StartMode.ON_PULSE;

	private boolean running;
	private int step;
	/** False until the current step had its first tick. */
	private boolean begun;
	/** Ticks left to wait, or ticks until the next try to call. */
	private int timer;
	private boolean callSent;
	private boolean blocked;
	/** The node picked by NEXT_STOP or PREVIOUS_STOP. */
	private int target = -1;
	/** Jumps done so far, for each REPEAT step. */
	private int[] repeats = new int[0];

	/** Also stops the program that was running. */
	public void setProgram(List<Step> steps, StartMode startMode) {
		this.steps = List.copyOf(steps);
		this.startMode = startMode;
		stop();
	}

	public void stop() {
		running = false;
		goToStep(0);
		repeats = new int[steps.size()];
	}

	/** Index of the current step, or -1 when idle. */
	public int currentStep() {
		return running ? step : -1;
	}

	/** True while the current step waits for a stop that is missing or can't be called. */
	public boolean isBlocked() {
		return blocked;
	}

	/**
	 * @param powered there is a redstone signal
	 * @param pulsed  the signal came on since the last call
	 */
	public void tick(Route route, boolean powered, boolean pulsed) {
		if (!running) {
			if (isEnd(0) || !startsNow(powered, pulsed))
				return;
			stop();
			running = true;
		}

		// At most one round per tick, so that a list without any waiting can't hang the game.
		for (int i = 0; i < steps.size() && running; i++) {
			int next = runStep(route, pulsed);
			if (next == -1)
				return;
			goToStep(next);
			if (startMode == StartMode.WHILE_POWERED && !powered || startMode == StartMode.ON_PULSE && isEnd(step))
				stop();
			else if (isEnd(step)) {
				stop();
				running = true;
			}
			// Back at the top: go on in the next tick
			if (step == 0)
				return;
		}
	}

	private boolean startsNow(boolean powered, boolean pulsed) {
		return switch (startMode) {
		case ON_PULSE -> pulsed;
		case WHILE_POWERED -> powered;
		case ALWAYS -> true;
		};
	}

	private boolean isEnd(int index) {
		return index >= steps.size() || steps.get(index)
			.type() == StepType.END;
	}

	private void goToStep(int index) {
		step = index;
		begun = false;
		timer = 0;
		callSent = false;
		blocked = false;
		target = -1;
	}

	/** Returns the step to go on with, or -1 while the current one is not done. */
	private int runStep(Route route, boolean pulsed) {
		Step current = steps.get(step);
		boolean first = !begun;
		begun = true;

		boolean done = switch (current.type()) {
		case GO_TO -> travel(route, route.nodeOf(step));
		case NEXT_STOP, PREVIOUS_STOP -> {
			List<Integer> stops = route.stopNodes();
			if (!stops.contains(target)) {
				target = pickStop(stops, route.currentNode(), current.type() == StepType.NEXT_STOP);
				callSent = false;
				timer = 0;
			}
			yield travel(route, target);
		}
		case WAIT -> {
			if (first)
				timer = current.value();
			else
				timer--;
			yield timer <= 0;
		}
		case AWAIT_REDSTONE -> !first && pulsed;
		case REPEAT -> {
			if (current.value() == 0)
				yield false;
			if (repeats[step] < current.value()) {
				repeats[step]++;
				yield false;
			}
			repeats[step] = 0;
			yield true;
		}
		case END -> true;
		};

		if (done)
			return step + 1;
		return current.type() == StepType.REPEAT ? 0 : -1;
	}

	private static int pickStop(List<Integer> stops, int from, boolean forward) {
		if (stops.isEmpty())
			return -1;
		if (forward) {
			for (int stop : stops)
				if (stop > from)
					return stop;
			return stops.get(0);
		}
		for (int i = stops.size() - 1; i >= 0; i--)
			if (stops.get(i) < from)
				return stops.get(i);
		return stops.get(stops.size() - 1);
	}

	/** Sends the build to a node. True once it rests there. */
	private boolean travel(Route route, int node) {
		if (node == -1) {
			callSent = false;
			blocked = true;
			return false;
		}
		// Also if it is called: a call to where the build already rests stays open until it leaves.
		if (route.isResting() && route.currentNode() == node)
			return true;
		if (route.isCalled(node)) {
			callSent = true;
			blocked = false;
			timer = RETRY_TICKS;
			return false;
		}
		if (!route.isResting() && callSent)
			return false;

		// Not called yet, or someone cleared the call.
		if (timer > 0) {
			timer--;
			return false;
		}
		callSent = route.call(node);
		blocked = !callSent;
		timer = RETRY_TICKS - 1;
		return false;
	}

	public State getState() {
		return new State(running, step, begun, timer, callSent, target, repeats.clone());
	}

	/** Call {@link #setProgram} first. A state that doesn't fit the program is ignored. */
	public void restore(State state) {
		stop();
		if (!state.running() || state.step() < 0 || isEnd(state.step()) || state.repeats().length != repeats.length)
			return;
		running = true;
		step = state.step();
		begun = state.begun();
		timer = state.timer();
		callSent = state.callSent();
		target = state.target();
		repeats = state.repeats()
			.clone();
	}
}
