package dev.freeform.core.math;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import dev.freeform.core.math.Motion.Listener;
import dev.freeform.core.math.Motion.Order;
import dev.freeform.core.math.NodeSpec.Turn;

class MotionTest {
	private static class Log implements Listener {
		final List<String> events = new ArrayList<>();

		@Override
		public void passed(int node) {
			events.add("passed " + node);
		}

		@Override
		public void arrived(int node) {
			events.add("arrived " + node);
		}
	}

	private static NodeSpec node(double x, double y, double z, List<Turn> way, List<Turn> spot, float radius) {
		return new NodeSpec(new V3(x, y, z), way, spot, 0, 1, NodeSpec.DEFAULT_SMOOTH, radius, null, false);
	}

	private static Order order(int direction, int... halts) {
		return new Order(0.25, 1, 9, 90, direction, 15, k -> {
			for (int h : halts)
				if (h == k)
					return true;
			return false;
		});
	}

	private static void same(V3 a, V3 b) {
		assertEquals(0, a.distance(b), 1e-6, a + " and " + b);
	}

	/** Runs until it rests and checks that no tick jumps. */
	private static int run(Motion motion, Order order, Log log, double maxMove, double maxTurn) {
		int ticks = 0;
		Pose before = motion.pose();
		do {
			motion.step(order, 1, log);
			Pose now = motion.pose();
			assertTrue(before.pos().distance(now.pos()) <= maxMove + 1e-6, "jumped " + before.pos().distance(now.pos()));
			assertTrue(before.turn().angleTo(now.turn()) <= maxTurn + 1e-3, "spun " + before.turn().angleTo(now.turn()));
			before = now;
			ticks++;
			assertTrue(ticks < 20000, "never arrives");
		} while (!motion.isResting());
		return ticks;
	}

	@Test
	void diagonalDownThenLeftAsOneMotion() {
		Route route = new Route(List.of(NodeSpec.plain(0, 40, 0), node(30, 10, 0, List.of(), List.of(), 3),
			NodeSpec.plain(30, 10, -20)), false);
		Motion motion = new Motion(route, 0);
		Log log = new Log();
		run(motion, order(1, 2), log, 0.25, 0);
		same(new V3(30, 10, -20), motion.pose().pos());
		assertEquals(List.of("passed 1", "arrived 2"), log.events);
		log.events.clear();
		run(motion, order(-1, 0), log, 0.25, 0);
		same(new V3(0, 40, 0), motion.pose().pos());
		assertEquals(List.of("passed 1", "arrived 0"), log.events);
	}

	@Test
	void roundedCornerIsShorterAndMissesTheCorner() {
		NodeSpec a = NodeSpec.plain(0, 0, 0);
		NodeSpec c = NodeSpec.plain(20, 0, 20);
		Route sharp = new Route(List.of(a, NodeSpec.plain(20, 0, 0), c), false);
		Route round = new Route(List.of(a, node(20, 0, 0, List.of(), List.of(), 6), c), false);
		double sharpLength = sharp.segments().stream().mapToDouble(Route.Segment::length).sum();
		double roundLength = round.segments().stream().mapToDouble(Route.Segment::length).sum();
		assertEquals(40, sharpLength, 1e-9);
		assertTrue(roundLength < 38.5 && roundLength > 28);
		same(round.segments().get(0).curve().at(1000), round.segments().get(1).curve().at(0));
	}

	@Test
	void turnsOnTheWayAndOnTheSpot() {
		Route route = new Route(List.of(NodeSpec.plain(0, 0, 0),
			node(16, 0, 0, List.of(new Turn(1, 90)), List.of(new Turn(0, -180)), 5), NodeSpec.plain(16, 16, 0)), false);
		assertEquals(3, route.segments().size());
		Motion motion = new Motion(route, 0);
		run(motion, order(1, 1), new Log(), 0.25, 9);
		same(new V3(16, 0, 0), motion.pose().pos());
		Quat expected = Quat.about(0, -180).mul(Quat.about(1, 90));
		assertTrue(motion.pose().turn().near(expected));
		run(motion, order(1, 2), new Log(), 0.25, 9);
		same(new V3(16, 16, 0), motion.pose().pos());
		run(motion, order(-1, 0), new Log(), 0.25, 9);
		same(V3.ZERO, motion.pose().pos());
		assertTrue(motion.pose().turn().near(Quat.IDENTITY), "going back undoes every turn");
	}

	/** A quick leg into a very soft one: braking starts early enough, so the speed never drops all at once. */
	@Test
	void brakesInTimeForASofterLeg() {
		Route route = new Route(List.of(NodeSpec.plain(0, 0, 0),
			new NodeSpec(new V3(40, 0, 0), List.of(), List.of(), 0, 1, 80, 0, null, false), NodeSpec.plain(46, 0, 0)), false);
		for (int direction : new int[] { 1, -1 }) {
			Motion motion = new Motion(route, direction > 0 ? 0 : 2);
			double before = 0;
			do {
				motion.step(order(direction, direction > 0 ? 2 : 0), 1, new Log());
				double drop = before - Math.abs(motion.velocity());
				assertTrue(drop < 0.06, "speed drops by " + drop);
				before = Math.abs(motion.velocity());
			} while (!motion.isResting());
		}
	}

	@Test
	void haltingOnTheWayBackKeepsTheTurn() {
		Route route = new Route(List.of(NodeSpec.plain(0, 0, 0), NodeSpec.plain(8, 0, 0),
			node(16, 0, 0, List.of(new Turn(1, 90)), List.of(), 0)), false);
		Motion motion = new Motion(route, 0);
		run(motion, order(1, 2), new Log(), 0.25, 9);
		assertTrue(motion.pose().turn().near(Quat.about(1, 90)));
		run(motion, order(-1, 1), new Log(), 0.25, 9);
		same(new V3(8, 0, 0), motion.pose().pos());
		assertTrue(motion.pose().turn().near(Quat.IDENTITY));
		run(motion, order(-1, 0), new Log(), 0.25, 9);
		same(V3.ZERO, motion.pose().pos());
		assertTrue(motion.pose().turn().near(Quat.IDENTITY));
	}

	@Test
	void loopKeepsWhatEachLapTurns() {
		List<NodeSpec> square = List.of(node(0, 0, 0, List.of(new Turn(1, 90)), List.of(), 0), NodeSpec.plain(8, 0, 0),
			NodeSpec.plain(8, 0, 8), NodeSpec.plain(0, 0, 8));
		Motion motion = new Motion(new Route(square, true), 0);
		Log log = new Log();
		run(motion, order(1, 0), log, 0.25, 9);
		assertEquals("arrived 0", log.events.get(3));
		assertTrue(motion.pose().turn().near(Quat.about(1, 90)));
		run(motion, order(1, 0), new Log(), 0.25, 9);
		assertTrue(motion.pose().turn().near(Quat.about(1, 180)));
		for (int lap = 0; lap < 3; lap++)
			run(motion, order(-1, 0), new Log(), 0.25, 9);
		assertTrue(motion.pose().turn().near(Quat.about(1, -90)));
		same(V3.ZERO, motion.pose().pos());
	}

	@Test
	void turnsRoundInTheMiddleOfALeg() {
		Motion motion = new Motion(new Route(List.of(NodeSpec.plain(0, 0, 0), NodeSpec.plain(0, 50, 0)), false), 0);
		for (int i = 0; i < 60; i++)
			motion.step(order(1, 1), 1, new Log());
		assertFalse(motion.isResting());
		Log log = new Log();
		run(motion, order(-1, 0), log, 0.25, 0);
		assertEquals(List.of("arrived 0"), log.events);
		same(V3.ZERO, motion.pose().pos());
	}

	@Test
	void stopsSoftlyWhenTheDriveStops() {
		Motion motion = new Motion(new Route(List.of(NodeSpec.plain(0, 0, 0), NodeSpec.plain(0, 50, 0)), false), 0);
		for (int i = 0; i < 60; i++)
			motion.step(order(1, 1), 1, new Log());
		for (int i = 0; i < 40; i++)
			motion.step(new Order(0, 1, 0, 90, 1, 15, k -> k == 1), 1, new Log());
		assertEquals(0, motion.velocity());
		run(motion, order(1, 1), new Log(), 0.25, 0);
		same(new V3(0, 50, 0), motion.pose().pos());
	}

	@Test
	void restoredMotionContinuesTheSame() {
		Route route = new Route(List.of(NodeSpec.plain(0, 0, 0), node(9, 4, 2, List.of(new Turn(2, 45)), List.of(), 2),
			NodeSpec.plain(20, -4, 9)), false);
		Motion a = new Motion(route, 0);
		for (int i = 0; i < 37; i++)
			a.step(order(1, 2), 1, new Log());
		Motion b = new Motion(route, a.segment(), a.offset(), a.velocity(), a.isResting(), a.node(), a.base());
		run(a, order(1, 2), new Log(), 0.25, 9);
		run(b, order(1, 2), new Log(), 0.25, 9);
		same(a.pose().pos(), b.pose().pos());
		assertTrue(a.pose().turn().near(b.pose().turn()));
	}

	@Test
	void eulerAnglesDescribeTheSameRotation() {
		Random random = new Random(5);
		for (int i = 0; i < 3000; i++) {
			Quat q = i < 27 ? Quat.fromEulerXYZ(i % 3 * 90, i / 3 % 3 * 90, i / 9 * 90)
				: Quat.fromEulerXYZ(random.nextInt(720) - 360, random.nextInt(720) - 360, random.nextInt(720) - 360);
			float[] e = q.toEulerXYZ();
			assertTrue(Quat.fromEulerXYZ(e[0], e[1], e[2]).angleTo(q) < 0.1, "case " + i);
		}
		for (int yaw = -350; yaw < 360; yaw += 5) {
			float[] e = Quat.about(1, yaw).toEulerXYZ();
			assertEquals(0, e[0]);
			assertEquals(0, e[2]);
		}
	}

	@Test
	void axesTurnTheWayCreateTurns() {
		same(new V3(0, 0, -1), Quat.about(1, 90).rotate(new V3(1, 0, 0)));
		same(new V3(0, 0, 1), Quat.about(0, 90).rotate(new V3(0, 1, 0)));
		same(new V3(0, 1, 0), Quat.about(2, 90).rotate(new V3(1, 0, 0)));
	}

	@Test
	void onlyQuarterTurnsAboutOneAxisCanBecomeBlocks() {
		assertEquals(GridTurn.NONE, GridTurn.exact(Quat.IDENTITY));
		GridTurn turn = GridTurn.exact(Quat.about(0, -90));
		assertNotNull(turn);
		assertEquals(0, turn.axis());
		assertEquals(3, turn.quarters());
		assertNull(GridTurn.exact(Quat.about(1, 45)));
		assertNull(GridTurn.exact(Quat.about(1, 90).mul(Quat.about(0, 90))));
	}

	/** Random routes: always arrives, never jumps, and comes home as it left. */
	@Test
	void randomRoutesComeHome() {
		Random random = new Random(11);
		for (int run = 0; run < 150; run++) {
			List<NodeSpec> nodes = new ArrayList<>();
			int size = 2 + random.nextInt(6);
			for (int i = 0; i < size; i++) {
				List<Turn> way = random.nextInt(3) == 0
					? List.of(new Turn(random.nextInt(3), random.nextInt(25) * 15 - 180)) : List.of();
				List<Turn> spot = random.nextInt(4) == 0
					? List.of(new Turn(random.nextInt(3), random.nextInt(25) * 15 - 180), new Turn(1, 90)) : List.of();
				nodes.add(node(i * 12 + random.nextInt(5), random.nextInt(20), random.nextInt(20), way, spot,
					random.nextInt(8)));
			}
			Motion motion = new Motion(new Route(nodes, false), 0);
			run(motion, order(1, size - 1), new Log(), 0.25, 60);
			same(nodes.get(size - 1).pos(), motion.pose().pos());
			run(motion, order(-1, 0), new Log(), 0.25, 60);
			same(nodes.get(0).pos(), motion.pose().pos());
			assertTrue(motion.pose().turn().near(Quat.IDENTITY));
		}
	}
}
