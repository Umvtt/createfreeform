package dev.freeform.gametest;

import dev.freeform.api.RoutePhase;
import dev.freeform.api.RunMode;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.drive.PlaceMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.world.phys.Vec3;

/** Straight and slanted trips, changes of direction, calls. */
final class MovementTests {
	private MovementTests() {}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void east(FreeformTestHelper helper) {
		thereAndBack(helper, new BlockPos(3, 4, 7), new BlockPos(12, 4, 7));
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void west(FreeformTestHelper helper) {
		thereAndBack(helper, new BlockPos(12, 4, 7), new BlockPos(3, 4, 7));
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void south(FreeformTestHelper helper) {
		thereAndBack(helper, new BlockPos(7, 4, 3), new BlockPos(7, 4, 12));
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void north(FreeformTestHelper helper) {
		thereAndBack(helper, new BlockPos(7, 4, 12), new BlockPos(7, 4, 3));
	}

	/** The upper waypoint is beside the shaft of the build, so the drive's own column stays free. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void up(FreeformTestHelper helper) {
		thereAndBack(helper, new BlockPos(7, 3, 7), new BlockPos(7, 11, 8));
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void down(FreeformTestHelper helper) {
		thereAndBack(helper, new BlockPos(7, 11, 8), new BlockPos(7, 3, 7));
	}

	/** A slant with a different length on all three axes. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1000)
	static void slantOnAllThreeAxes(FreeformTestHelper helper) {
		thereAndBack(helper, new BlockPos(3, 3, 12), new BlockPos(12, 10, 4));
	}

	private static void thereAndBack(FreeformTestHelper helper, BlockPos from, BlockPos to) {
		TestRoute route = new TestRoute(helper, 64, from, to).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		route.watchStraightLine();
		helper.startSequence()
			.thenIdle(10)
			.thenExecute(() -> {
				route.assertPlaced(0);
				helper.assertTrue(route.handle()
					.call(1), "the call is refused");
			})
			.thenWaitUntil(() -> helper.assertValueEqual(route.movingBuild()
				.phase(), RoutePhase.MOVING, "phase"))
			.thenIdle(20)
			.thenExecute(route::assertNothingLost)
			.thenWaitUntil(() -> route.assertPlaced(1))
			.thenExecute(() -> route.handle()
				.call(0))
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenSucceed();
	}

	/** Slant down, then sideways: the trip a straight lift can't make. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 2400)
	static void slantThenSidewaysWithoutStopping(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 128, new BlockPos(6, 26, 8), new BlockPos(38, 6, 8), new BlockPos(38, 6, 40))
			.build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		route.watchStraightLine();
		TestModule corner = TestModule.under(route, 1, settings -> {});
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(2))
			.thenWaitUntil(() -> route.assertPlaced(2))
			.thenExecute(() -> {
				helper.assertValueEqual(corner.arrived, 1, "times it passed the corner");
				route.handle()
					.call(0);
			})
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenExecute(() -> helper.assertValueEqual(corner.departed, 2, "times it left the corner"))
			.thenSucceed();
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void turnsBackWhenTheMotorReverses(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 32, new BlockPos(3, 4, 7), new BlockPos(12, 4, 7))
			.build(RunMode.CONTINUOUS, PlaceMode.AT_THE_DRIVE)
			.start();
		route.watchStraightLine();
		double[] reached = new double[1];
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(route.where(route.movingBuild()).x > 6, "not far enough yet"))
			.thenExecute(() -> route.setSpeed(-32))
			.thenIdle(20)
			.thenExecute(() -> {
				reached[0] = route.where(route.movingBuild()).x;
				route.assertNothingLost();
			})
			.thenIdle(20)
			.thenExecute(() -> helper.assertTrue(route.where(route.movingBuild()).x < reached[0] - .5,
				"does not go back, from " + reached[0] + " to " + route.where(route.movingBuild()).x))
			.thenSucceed();
	}

	/** No rotation: it waits in the air and loses nothing. Rotation again: it finishes the trip. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 900)
	static void waitsWhenTheMotorStops(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, new BlockPos(3, 4, 7), new BlockPos(12, 4, 7))
			.build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		double[] at = new double[1];
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> helper.assertTrue(route.where(route.movingBuild()).x > 6, "not far enough yet"))
			.thenExecute(() -> helper.destroyBlock(route.drivePos()
				.below()))
			.thenIdle(30)
			.thenExecute(() -> at[0] = route.where(route.movingBuild()).x)
			.thenIdle(30)
			.thenExecute(() -> {
				helper.assertValueEqual(route.where(route.movingBuild()).x, at[0], "place while the motor is gone");
				route.assertNothingLost();
				helper.placeMotor(route.drivePos()
					.below(), Direction.UP, 64);
			})
			.thenWaitUntil(() -> route.assertPlaced(1))
			.thenSucceed();
	}

	/** Two people call from both ends at once: both are served, one after the other, with one build. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1200)
	static void twoCallsAtOnce(FreeformTestHelper helper) {
		TestRoute route =
			new TestRoute(helper, 64, new BlockPos(3, 4, 7), new BlockPos(8, 4, 7), new BlockPos(13, 4, 7))
				.build(RunMode.ON_CALL, PlaceMode.NEVER)
				.start();
		TestModule middle = TestModule.under(route, 1, settings -> settings.stop("middle"));
		TestModule end = TestModule.under(route, 2, settings -> settings.stop("end"));
		helper.startSequence()
			.thenExecute(() -> {
				helper.assertTrue(route.handle()
					.call("end"), "first call refused");
				helper.assertTrue(route.handle()
					.call("middle"), "second call refused");
				helper.assertFalse(route.handle()
					.call("middle"), "the same call counts twice");
			})
			.thenWaitUntil(() -> helper.assertTrue(middle.arrived > 0 && end.arrived > 0,
				"middle " + middle.arrived + ", end " + end.arrived))
			.thenWaitUntil(() -> helper.assertTrue(route.handle()
				.pendingCalls()
				.isEmpty(), "calls left: " + route.handle()
					.pendingCalls()))
			.thenExecute(route::assertNothingLost)
			.thenSucceed();
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 1200)
	static void closedLoopKeepsGoing(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 128, new BlockPos(4, 4, 4), new BlockPos(11, 4, 4),
			new BlockPos(11, 8, 11), new BlockPos(4, 6, 11)).build(RunMode.CONTINUOUS, PlaceMode.NEVER);
		route.link(3, 0);
		TestModule opposite = TestModule.under(route, 2, settings -> {});
		route.start();
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(opposite.arrived >= 3, opposite.arrived + " laps"))
			.thenExecute(route::assertNothingLost)
			.thenSucceed();
	}

	/** Holding a stop back, as a signal or a closed door would. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 900)
	static void aModuleHoldsItBack(FreeformTestHelper helper) {
		TestRoute route =
			new TestRoute(helper, 64, new BlockPos(3, 4, 7), new BlockPos(8, 4, 7), new BlockPos(13, 4, 7))
				.build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
				.start();
		TestModule gate = TestModule.under(route, 1, settings -> {});
		gate.hold = true;
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(2))
			.thenWaitUntil(() -> helper.assertTrue(gate.arrived == 1, "not at the gate yet"))
			.thenIdle(60)
			.thenExecute(() -> {
				FreeformContraptionEntity build = route.movingBuild();
				helper.assertNear(build.position(), Vec3.atLowerCornerOf(helper.absolutePos(route.pivot(1))), 1e-6,
					"held build");
				gate.hold = false;
			})
			.thenWaitUntil(() -> route.assertPlaced(2))
			.thenSucceed();
	}
}
