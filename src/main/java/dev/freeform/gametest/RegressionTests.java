package dev.freeform.gametest;

import dev.freeform.api.RoutePhase;
import dev.freeform.api.RunMode;
import dev.freeform.api.TurnMode;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.controls.FreeformControls;
import dev.freeform.content.drive.PlaceMode;
import dev.freeform.content.drive.RouteDriveBlock;
import dev.freeform.content.module.RouteModuleBlock;
import dev.freeform.content.waypoint.LinkedNode;
import dev.freeform.registry.FreeformBlocks;
import dev.freeform.registry.FreeformTabs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Mistakes that were made once. */
final class RegressionTests {
	private static final BlockPos A = new BlockPos(3, 4, 7);
	private static final BlockPos B = new BlockPos(8, 4, 7);
	private static final BlockPos C = new BlockPos(12, 4, 7);

	private RegressionTests() {}

	/** Filling the tab crashed the game: every item was in it twice. */
	@GameTest(template = "empty_16x16x16")
	static void creativeTabOpens(FreeformTestHelper helper) {
		FreeformTabs.MAIN.get()
			.buildContents(new ItemDisplayParameters(helper.getLevel()
				.enabledFeatures(), true, helper.getLevel()
					.registryAccess()));
		helper.assertTrue(FreeformTabs.MAIN.get()
			.getDisplayItems()
			.size() > 5, "the tab is empty");
		helper.succeed();
	}

	/** On the way back past a stop, the build jumped by the turn of the whole route. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1500)
	static void comesHomeStraightPastAStop(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B, C).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		TestModule middle = TestModule.under(route, 1, settings -> settings.waitTicks(5));
		TestModule.under(route, 2, settings -> settings.turn(Axis.Y, 90, TurnMode.ON_THE_WAY));
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(2))
			.thenWaitUntil(() -> helper.assertTrue(route.build() == null && route.handle()
				.currentNode() == 2, "not at the end"))
			.thenExecute(() -> route.handle()
				.call(0))
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenExecute(() -> helper.assertValueEqual(middle.arrived, 2, "halts in the middle"))
			.thenSucceed();
	}

	/** Breaking the waypoint next to the drive left the lift deaf to every call. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1500)
	static void stillAnswersWithoutItsFirstWaypoint(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B, C).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> {
				helper.assertValueEqual(route.handle()
					.nodeCount(), 3, "points on the route");
				helper.destroyBlock(B);
			})
			.thenIdle(40)
			.thenExecute(() -> {
				helper.assertValueEqual(route.handle()
					.nodeCount(), 2, "points on the route after breaking one");
				helper.assertTrue(route.handle()
					.call(1), "the call is refused");
			})
			.thenWaitUntil(() -> route.assertPlaced(2))
			.thenExecute(() -> helper.assertTrue(route.handle()
				.call(0), "the call home is refused"))
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenSucceed();
	}

	/** Setting it down where there was no room stopped the route for good. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1500)
	static void goesOnAfterAFailedSetDown(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B, C).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		BlockPos inTheWay = B.above(2)
			.east();
		helper.setBlock(inTheWay, Blocks.STONE);
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(2))
			.thenWaitUntil(() -> helper.assertTrue(route.where(route.movingBuild()).x > 4, "not on its way"))
			.thenExecute(() -> route.drive()
				.toggle(helper.makeMockPlayer(GameType.SURVIVAL)))
			.thenIdle(120)
			.thenExecute(() -> {
				route.assertNothingLost();
				helper.setBlock(inTheWay, Blocks.AIR);
				if (route.build() != null)
					route.drive()
						.toggle(helper.makeMockPlayer(GameType.SURVIVAL));
			})
			.thenIdle(120)
			.thenExecute(() -> {
				if (route.build() == null)
					route.drive()
						.toggle(helper.makeMockPlayer(GameType.SURVIVAL));
				route.handle()
					.call(0);
			})
			.thenWaitUntil(() -> helper.assertTrue(route.handle()
				.currentNode() == 0, "stuck, " + route.handle()
					.phase() + " at " + route.handle()
						.currentNode()))
			.thenSucceed();
	}

	/** A signal module powered the drive it was stuck to, and power means pause. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 600)
	static void signalOnTheDriveDoesNotStopIt(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, C).build(RunMode.CONTINUOUS, PlaceMode.NEVER);
		helper.setBlock(A.west(), FreeformControls.SIGNAL_MODULE.getDefaultState()
			.setValue(RouteModuleBlock.FACING, Direction.WEST));
		TestModule end = TestModule.under(route, 1, settings -> {});
		route.start();
		helper.succeedWhen(() -> helper.assertTrue(end.arrived >= 2, "arrived " + end.arrived + " times, " + route.handle()
			.phase()));
	}

	/** One route could swallow the drive of another. */
	@GameTest(template = "floor_16x16x16")
	static void cantEndAtAnotherDrive(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE);
		helper.setBlock(C, FreeformBlocks.ROUTE_DRIVE.getDefaultState()
			.setValue(RouteDriveBlock.FACING, Direction.UP));
		helper.assertTrue(LinkedNode.checkLink(route.node(1), (LinkedNode) helper.getBlockEntity(C)) != null,
			"the last waypoint of one route may link to the drive of another");
		helper.succeed();
	}

	/** A light block counts as room, but can't be broken: the barrel dropped without what was in it. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 600)
	static void lightBlockInTheWay(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		helper.setBlock(B.above(2)
			.east(), Blocks.LIGHT);
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenIdle(140)
			.thenExecute(route::assertNothingLost)
			.thenSucceed();
	}

	/** A lever switched while the build was out of sight never reached it. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void hearsAboutTheLeverLater(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, C).build(RunMode.CONTINUOUS, PlaceMode.NEVER);
		TestModule end = TestModule.under(route, 1, settings -> {});
		BlockPos power = A.west();
		CompoundTag saved = new CompoundTag();
		int[] before = new int[1];
		route.start();
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(end.arrived == 1, "not there yet: " + route.describe()))
			.thenExecute(() -> helper.setBlock(power, Blocks.REDSTONE_BLOCK))
			.thenIdle(150)
			.thenExecute(() -> {
				before[0] = end.arrived;
				FreeformContraptionEntity build = route.movingBuild();
				build.save(saved);
				build.setRemoved(RemovalReason.UNLOADED_TO_CHUNK);
			})
			.thenIdle(5)
			.thenExecute(() -> {
				helper.assertValueEqual(route.handle()
					.phase(), RoutePhase.AWAY, "what the drive says while it is gone");
				helper.setBlock(power, Blocks.AIR);
			})
			.thenIdle(5)
			.thenExecute(() -> helper.getLevel()
				.addFreshEntity(EntityType.loadEntityRecursive(saved, helper.getLevel(), build -> build)))
			.thenWaitUntil(() -> helper.assertTrue(end.arrived > before[0], "still paused: " + route.describe()))
			.thenSucceed();
	}

	/** Signals stayed on after the build was mined. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 400)
	static void knowsThatItsBuildWasMined(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		helper.startSequence()
			.thenIdle(20)
			.thenExecute(() -> {
				helper.assertValueEqual(route.handle()
					.phase(), RoutePhase.PLACED, "phase before");
				helper.destroyBlock(route.pivot(0));
			})
			.thenIdle(30)
			.thenExecute(() -> helper.assertValueEqual(route.handle()
				.phase(), RoutePhase.NO_ROUTE, "phase without a carriage"))
			.thenSucceed();
	}
}
