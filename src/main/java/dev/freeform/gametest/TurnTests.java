package dev.freeform.gametest;

import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import com.simibubi.create.content.contraptions.ContraptionCollider;

import dev.freeform.api.NodeSettings;
import dev.freeform.api.RunMode;
import dev.freeform.api.TurnMode;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.drive.PlaceMode;
import dev.freeform.core.math.Quat;
import dev.freeform.core.math.V3;
import dev.freeform.registry.FreeformBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Turning on the way and on the spot, and becoming blocks again afterwards. */
final class TurnTests {
	private static final BlockPos FROM = new BlockPos(4, 6, 4);
	private static final BlockPos TO = new BlockPos(11, 7, 11);

	private TurnTests() {}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 1000)
	static void quarterLeft(FreeformTestHelper helper) {
		turnAndBack(helper, Axis.Y, 90, TurnMode.ON_THE_WAY);
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 1000)
	static void quarterRight(FreeformTestHelper helper) {
		turnAndBack(helper, Axis.Y, -90, TurnMode.ON_THE_SPOT);
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 1000)
	static void halfTurn(FreeformTestHelper helper) {
		turnAndBack(helper, Axis.Y, 180, TurnMode.ON_THE_WAY);
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 1000)
	static void tiltAboutX(FreeformTestHelper helper) {
		turnAndBack(helper, Axis.X, 90, TurnMode.ON_THE_SPOT);
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 1000)
	static void tiltAboutXTheOtherWay(FreeformTestHelper helper) {
		turnAndBack(helper, Axis.X, -90, TurnMode.ON_THE_WAY);
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 1000)
	static void tiltAboutZ(FreeformTestHelper helper) {
		turnAndBack(helper, Axis.Z, 90, TurnMode.ON_THE_WAY);
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 1000)
	static void tiltAboutZTheOtherWay(FreeformTestHelper helper) {
		turnAndBack(helper, Axis.Z, -90, TurnMode.ON_THE_SPOT);
	}

	private static void turnAndBack(FreeformTestHelper helper, Axis axis, float degrees, TurnMode mode) {
		TestRoute route = new TestRoute(helper, 32, FROM, TO).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		TestModule.under(route, 1, settings -> settings.turn(axis, degrees, mode));
		watchTurning(route, axis == Axis.Y);
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> route.assertPlaced(1, turned(axis, degrees)))
			.thenExecute(() -> route.handle()
				.call(0))
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenExecute(() -> helper.assertBlockState(route.pivot(0)
				.above()
				.north(), state -> state.equals(
					Blocks.OAK_STAIRS.defaultBlockState()
						.setValue(StairBlock.FACING, Direction.WEST)),
				() -> "The stairs don't look as before"))
			.thenSucceed();
	}

	private static UnaryOperator<BlockPos> turned(Axis axis, float degrees) {
		Quat turn = Quat.about(axis.ordinal(), degrees);
		return pos -> {
			V3 to = turn.rotate(new V3(pos.getX(), pos.getY(), pos.getZ()));
			return new BlockPos((int) Math.round(to.x()), (int) Math.round(to.y()), (int) Math.round(to.z()));
		};
	}

	/** Blocks can't stand like this, so it has to stay a moving build, whole, and come home straight. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1000)
	static void staysInTheAirAtOddAngles(FreeformTestHelper helper) {
		neverPlaced(helper, settings -> settings.turn(Axis.Y, 45, TurnMode.ON_THE_WAY));
	}

	/** Two quarter turns about different axes: whole quarters, but Create can't write them down as blocks. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1000)
	static void staysInTheAirAfterTwoAxes(FreeformTestHelper helper) {
		neverPlaced(helper, settings -> {
			settings.turn(Axis.X, 90, TurnMode.ON_THE_WAY);
			settings.turn(Axis.Y, 90, TurnMode.ON_THE_SPOT);
		});
	}

	private static void neverPlaced(FreeformTestHelper helper, Consumer<NodeSettings> turns) {
		TestRoute route = new TestRoute(helper, 32, FROM, TO).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		TestModule end = TestModule.under(route, 1, turns);
		watchTurning(route, false);
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> helper.assertTrue(end.arrived == 1, "not there yet: " + route.describe()))
			.thenIdle(80)
			.thenExecute(() -> {
				route.movingBuild();
				route.assertNothingLost();
				route.handle()
					.call(0);
			})
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenSucceed();
	}

	/** Upside down, the build hangs into its own waypoint. Neither of the two may be eaten. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1000)
	static void upsideDownSparesTheWaypoint(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 32, FROM, TO).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		TestModule end = TestModule.under(route, 1, settings -> settings.turn(Axis.X, 180, TurnMode.ON_THE_WAY));
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> helper.assertTrue(end.arrived == 1, "not there yet: " + route.describe()))
			.thenIdle(60)
			.thenExecute(() -> {
				helper.assertBlockPresent(FreeformBlocks.WAYPOINT.get(), route.nodes.get(1));
				route.assertNothingLost();
			})
			.thenSucceed();
	}

	/** Each tick: collision, position and box describe the same turn, or riders fall through. */
	private static void watchTurning(TestRoute route, boolean flat) {
		FreeformTestHelper helper = route.helper;
		Vec3[] points = { new Vec3(.5, .5, .5), new Vec3(1.5, 1.2, .3), new Vec3(-.7, 2.9, -.6) };
		helper.onEachTick(() -> {
			for (FreeformContraptionEntity build : route.builds()) {
				for (Vec3 point : points) {
					Vec3 world = build.toGlobalVector(point, 1);
					Vec3 local = ContraptionCollider.worldToLocalPos(world, build);
					helper.assertTrue(local.distanceTo(point) < 0.01, "collision sees %s at %s".formatted(point, local));
					Vec3 undone = build.toLocalVector(world, 1);
					helper.assertTrue(undone.distanceTo(point) < 0.001, "turning back gives %s for %s".formatted(undone, point));
				}
				AABB box = build.getBoundingBox()
					.inflate(1e-4);
				for (BlockPos pos : build.getContraption()
					.getBlocks()
					.keySet())
					helper.assertTrue(box.contains(build.toGlobalVector(Vec3.atCenterOf(pos), 1)),
						"the block at " + pos + " sticks out of the box");
				if (flat)
					helper.assertFalse(build.getRotationState()
						.hasVerticalRotation(), "a flat turn counts as a slope");
			}
		});
	}
}
