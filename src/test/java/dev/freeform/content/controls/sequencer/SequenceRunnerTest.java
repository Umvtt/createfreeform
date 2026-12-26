package dev.freeform.content.controls.sequencer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.freeform.content.controls.sequencer.SequenceRunner.Step;

class SequenceRunnerTest {
	private static final int TRAVEL_TICKS = 5;

	/** Stops at nodes 0, 2 and 5. The build needs a few ticks to get anywhere. */
	private static class FakeRoute implements SequenceRunner.Route {
		List<Integer> stops = new ArrayList<>(List.of(0, 2, 5));
		/** GO_TO step to node. */
		final Map<Integer, Integer> nodes = new HashMap<>();
		final List<Integer> pending = new ArrayList<>();
		final List<Integer> accepted = new ArrayList<>();
		final List<Integer> arrivals = new ArrayList<>();
		int current;
		int heading = -1;
		int travelled;
		int tries;
		boolean refuses;

		void move() {
			if (heading == -1 && !pending.isEmpty()) {
				heading = pending.remove(0);
				travelled = 0;
			} else if (heading != -1 && ++travelled == TRAVEL_TICKS) {
				current = heading;
				arrivals.add(current);
				heading = -1;
			}
		}

		@Override
		public int currentNode() {
			return current;
		}

		@Override
		public boolean isResting() {
			return heading == -1;
		}

		@Override
		public boolean isCalled(int node) {
			return pending.contains(node) || heading == node;
		}

		@Override
		public boolean call(int node) {
			tries++;
			if (refuses || isCalled(node) || isResting() && current == node)
				return false;
			accepted.add(node);
			return pending.add(node);
		}

		@Override
		public int nodeOf(int step) {
			int node = nodes.getOrDefault(step, -1);
			return stops.contains(node) ? node : -1;
		}

		@Override
		public List<Integer> stopNodes() {
			return stops;
		}
	}

	private final FakeRoute route = new FakeRoute();
	private SequenceRunner runner = new SequenceRunner();
	private boolean powered;
	private boolean pulsed;

	private static Step step(StepType type) {
		return new Step(type, type.defaultValue);
	}

	private static Step step(StepType type, int value) {
		return new Step(type, value);
	}

	private void power(boolean on) {
		pulsed |= on && !powered;
		powered = on;
	}

	private void pulse() {
		power(false);
		power(true);
		power(false);
	}

	private void tick() {
		runner.tick(route, powered, pulsed);
		pulsed = false;
		route.move();
	}

	private void ticks(int count) {
		for (int i = 0; i < count; i++)
			tick();
	}

	/** Go to node 2, wait, go to node 0, wait. */
	private void shuttle(StartMode mode) {
		route.nodes.put(0, 2);
		route.nodes.put(2, 0);
		runner.setProgram(List.of(step(StepType.GO_TO), step(StepType.WAIT, 10), step(StepType.GO_TO),
			step(StepType.WAIT, 10), step(StepType.END)), mode);
	}

	@Test
	void alwaysGoesBackAndForth() {
		shuttle(StartMode.ALWAYS);
		ticks(100);
		assertEquals(List.of(2, 0, 2, 0), route.arrivals.subList(0, 4));
		// Each call is made once.
		assertEquals(route.accepted.size(), route.tries);
		assertTrue(runner.currentStep() >= 0);
	}

	@Test
	void waitTakesItsTime() {
		runner.setProgram(List.of(step(StepType.WAIT, 10), step(StepType.AWAIT_REDSTONE)), StartMode.ALWAYS);
		ticks(10);
		assertEquals(0, runner.currentStep());
		tick();
		assertEquals(1, runner.currentStep());
	}

	@Test
	void pulseRunsTheListOnce() {
		shuttle(StartMode.ON_PULSE);
		ticks(50);
		assertEquals(-1, runner.currentStep());
		assertEquals(List.of(), route.accepted);
		pulse();
		tick();
		assertEquals(0, runner.currentStep());
		pulse();
		ticks(100);
		assertEquals(List.of(2, 0), route.arrivals);
		assertEquals(-1, runner.currentStep());
	}

	@Test
	void stayingPoweredIsOnePulse() {
		shuttle(StartMode.ON_PULSE);
		power(true);
		ticks(200);
		assertEquals(List.of(2, 0), route.arrivals);
	}

	@Test
	void whilePoweredFinishesTheStepAndStops() {
		shuttle(StartMode.WHILE_POWERED);
		power(true);
		ticks(100);
		assertTrue(route.arrivals.size() > 2);
		while (runner.currentStep() != 2)
			tick();
		tick();
		int arrivals = route.arrivals.size();
		power(false);
		tick();
		assertEquals(2, runner.currentStep());
		ticks(100);
		assertEquals(-1, runner.currentStep());
		assertEquals(arrivals + 1, route.arrivals.size());
		assertEquals(0, route.current);
	}

	@Test
	void alreadyThereIsDoneAtOnce() {
		route.current = 2;
		shuttle(StartMode.ALWAYS);
		tick();
		assertEquals(1, runner.currentStep());
		assertEquals(0, route.tries);
	}

	@Test
	void awaitNeedsAFreshPulse() {
		runner.setProgram(List.of(step(StepType.AWAIT_REDSTONE), step(StepType.WAIT, 50), step(StepType.END)),
			StartMode.ON_PULSE);
		power(true);
		ticks(30);
		assertEquals(0, runner.currentStep());
		power(false);
		ticks(5);
		assertEquals(0, runner.currentStep());
		power(true);
		tick();
		assertEquals(1, runner.currentStep());
	}

	@Test
	void awaitIgnoresAPulseFromTheStepBefore() {
		runner.setProgram(List.of(step(StepType.WAIT, 5), step(StepType.AWAIT_REDSTONE), step(StepType.END)),
			StartMode.ALWAYS);
		ticks(5);
		pulse();
		ticks(20);
		assertEquals(1, runner.currentStep());
	}

	private int countRuns(List<Step> program, int stepToCount, int ticks) {
		runner.setProgram(program, StartMode.ON_PULSE);
		pulse();
		int runs = 0;
		int before = -1;
		for (int i = 0; i < ticks; i++) {
			tick();
			if (runner.currentStep() == stepToCount && before != stepToCount)
				runs++;
			before = runner.currentStep();
		}
		return runs;
	}

	@Test
	void repeatCounts() {
		List<Step> program =
			List.of(step(StepType.WAIT, 2), step(StepType.WAIT, 2), step(StepType.REPEAT, 3), step(StepType.END));
		assertEquals(4, countRuns(program, 0, 200));
		assertEquals(-1, runner.currentStep());
		// The count starts anew with the next run.
		assertEquals(4, countRuns(program, 0, 200));
	}

	@Test
	void repeatsInsideRepeats() {
		List<Step> program = List.of(step(StepType.WAIT, 2), step(StepType.WAIT, 2), step(StepType.REPEAT, 1),
			step(StepType.WAIT, 2), step(StepType.REPEAT, 2), step(StepType.END));
		assertEquals(6, countRuns(program, 0, 500));
		assertEquals(3, countRuns(program, 3, 500));
	}

	@Test
	void repeatZeroIsForever() {
		List<Step> program =
			List.of(step(StepType.WAIT, 1), step(StepType.WAIT, 1), step(StepType.REPEAT, 0), step(StepType.END));
		assertTrue(countRuns(program, 0, 1000) > 200);
		assertTrue(runner.currentStep() >= 0);
	}

	@Test
	void nextAndPreviousWrapAround() {
		runner.setProgram(List.of(step(StepType.NEXT_STOP), step(StepType.WAIT, 1)), StartMode.ALWAYS);
		ticks(100);
		assertEquals(List.of(2, 5, 0, 2), route.arrivals.subList(0, 4));

		route.arrivals.clear();
		route.pending.clear();
		route.heading = -1;
		route.current = 2;
		runner.setProgram(List.of(step(StepType.PREVIOUS_STOP), step(StepType.WAIT, 1)), StartMode.ALWAYS);
		ticks(100);
		assertEquals(List.of(0, 5, 2, 0), route.arrivals.subList(0, 4));
	}

	@Test
	void missingStopIsWaitedFor() {
		route.stops.remove((Integer) 2);
		shuttle(StartMode.ALWAYS);
		ticks(100);
		assertEquals(0, runner.currentStep());
		assertTrue(runner.isBlocked());
		assertEquals(0, route.tries);
		route.stops.add(1, 2);
		ticks(TRAVEL_TICKS + 5);
		assertEquals(List.of(2), route.arrivals);
		assertFalse(runner.isBlocked());
		assertEquals(1, runner.currentStep());
	}

	@Test
	void refusedCallIsTriedEveryTwentyTicks() {
		route.refuses = true;
		shuttle(StartMode.ALWAYS);
		ticks(60);
		assertEquals(3, route.tries);
		assertTrue(runner.isBlocked());
		route.refuses = false;
		tick();
		assertEquals(List.of(2), route.accepted);
		assertFalse(runner.isBlocked());
	}

	@Test
	void clearedCallIsMadeAgain() {
		shuttle(StartMode.ALWAYS);
		runner.tick(route, false, false);
		route.pending.clear();
		ticks(SequenceRunner.RETRY_TICKS + TRAVEL_TICKS + 2);
		assertEquals(List.of(2), route.arrivals);
	}

	@Test
	void callMadeBySomeoneElseCounts() {
		route.pending.add(2);
		shuttle(StartMode.ALWAYS);
		ticks(10);
		assertEquals(0, route.tries);
		assertEquals(1, runner.currentStep());
	}

	@Test
	void listsWithoutWaitingDontHang() {
		for (StartMode mode : StartMode.values()) {
			for (List<Step> program : List.of(List.<Step>of(), List.of(step(StepType.END)),
				List.of(step(StepType.REPEAT, 0)), List.of(step(StepType.REPEAT, 0), step(StepType.REPEAT, 5)),
				List.of(step(StepType.REPEAT, 100), step(StepType.END)))) {
				runner.setProgram(program, mode);
				power(false);
				power(true);
				ticks(300);
			}
		}
		runner.setProgram(List.of(step(StepType.END)), StartMode.ALWAYS);
		ticks(5);
		assertEquals(-1, runner.currentStep());
	}

	/** Every change of the step is sent to all players nearby. */
	@Test
	void standingAtTheStopDoesNotFlickerThroughTheSteps() {
		route.nodes.put(0, route.current);
		runner.setProgram(List.of(step(StepType.GO_TO), step(StepType.REPEAT, 0), step(StepType.END)), StartMode.ALWAYS);
		tick();
		int shown = runner.currentStep();
		for (int i = 0; i < 10; i++) {
			tick();
			assertEquals(shown, runner.currentStep());
		}
	}

	@Test
	void savedStateGoesOnWhereItWas() {
		List<Step> program = List.of(step(StepType.WAIT, 10), step(StepType.NEXT_STOP), step(StepType.REPEAT, 2),
			step(StepType.AWAIT_REDSTONE), step(StepType.END));
		runner.setProgram(program, StartMode.ON_PULSE);
		pulse();
		for (int i = 0; i < 200; i++) {
			tick();
			SequenceRunner loaded = new SequenceRunner();
			loaded.setProgram(program, StartMode.ON_PULSE);
			loaded.restore(runner.getState());
			assertEquals(runner.currentStep(), loaded.currentStep());
			runner = loaded;
		}
		assertEquals(List.of(2, 5, 0), route.arrivals);
		assertEquals(3, route.tries);
		assertEquals(3, runner.currentStep());
	}

	@Test
	void savedStateOfAnotherProgramIsIgnored() {
		runner.setProgram(List.of(step(StepType.WAIT, 10), step(StepType.WAIT, 10)), StartMode.ALWAYS);
		ticks(15);
		SequenceRunner.State state = runner.getState();
		runner.setProgram(List.of(step(StepType.WAIT, 10)), StartMode.ON_PULSE);
		runner.restore(state);
		assertEquals(-1, runner.currentStep());
	}

	@Test
	void waitingTimesScrollAndRead() {
		assertEquals(1, StepType.WAIT.scrollStep(19, true, false));
		assertEquals(20, StepType.WAIT.scrollStep(20, true, false));
		assertEquals(1, StepType.WAIT.scrollStep(20, false, false));
		assertEquals("5s", StepType.WAIT.formatValue(100));
		assertEquals("7t", StepType.WAIT.formatValue(7));
		assertEquals(12000, StepType.WAIT.clamp(99999));
		assertEquals(0, StepType.GO_TO.clamp(99));
	}
}
