package dev.freeform.gametest;

import java.util.function.Consumer;

import com.simibubi.create.AllItems;

import dev.freeform.api.NodeSettings;
import dev.freeform.api.RunMode;
import dev.freeform.api.TurnMode;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.drive.PlaceMode;
import dev.freeform.registry.FreeformBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;

/**
 * A build has to come apart from any state, with nothing lost and nothing overwritten. And Honey Glue has to hold like
 * Super Glue; those tests only do something beside Create Simulated.
 */
final class TakeApartTests {
	private static final BlockPos FROM = new BlockPos(3, 4, 7);
	private static final BlockPos TO = new BlockPos(12, 7, 9);

	private TakeApartTests() {}

	private static TestRoute route(FreeformTestHelper helper, RunMode mode, PlaceMode place) {
		return new TestRoute(helper, 64, FROM, TO).build(mode, place)
			.start();
	}

	private static void turn(TestRoute route, Axis axis, int degrees) {
		Consumer<NodeSettings> settings = target -> target.turn(axis, degrees, TurnMode.ON_THE_WAY);
		TestModule.under(route, 1, settings);
	}

	private static void halfway(TestRoute route) {
		route.helper.assertTrue(route.where(route.movingBuild()).x > 7, "not halfway yet");
	}

	private static Player player(TestRoute route) {
		return route.helper.makeMockPlayer(GameType.SURVIVAL);
	}

	/** All of it stands as blocks, no matter where. */
	private static void assertBlocks(TestRoute route) {
		route.helper.assertTrue(route.build() == null, "still a moving build: " + route.describe());
		route.assertNothingLost();
		route.helper.assertTrue(route.helper.getLevel()
			.getEntitiesOfClass(ItemEntity.class, route.helper.getBounds()
				.inflate(1), item -> TestRoute.isOurs(Block.byItem(item.getItem()
					.getItem())
					.defaultBlockState()))
			.isEmpty(), "a block of it lies on the floor");
	}

	private static void breakRoute(TestRoute route) {
		for (int i = 1; i < route.nodes.size(); i++)
			route.helper.destroyBlock(route.nodes.get(i));
	}

	private static String key(Component text) {
		return text != null && text.getContents() instanceof TranslatableContents contents ? contents.getKey() : "none";
	}

	/** The first click waits for the next point, the second doesn't. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 600)
	static void secondClickOnTheDriveDoesNotWait(FreeformTestHelper helper) {
		TestRoute route = route(helper, RunMode.CONTINUOUS, PlaceMode.NEVER);
		turn(route, Axis.X, 70);
		Player player = player(route);
		helper.startSequence()
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> route.drive()
				.toggle(player))
			.thenIdle(3)
			.thenExecute(() -> route.movingBuild())
			.thenExecute(() -> route.drive()
				.toggle(player))
			.thenExecute(() -> assertBlocks(route))
			.thenIdle(60)
			.thenExecute(() -> assertBlocks(route))
			.thenSucceed();
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 600)
	static void clickWithoutRotation(FreeformTestHelper helper) {
		TestRoute route = route(helper, RunMode.CONTINUOUS, PlaceMode.WHEN_IDLE);
		helper.startSequence()
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> route.setSpeed(0))
			.thenIdle(30)
			.thenExecute(() -> {
				helper.assertValueEqual(key(route.movingBuild()
					.whyNotHere()), "freeform.place_problem.between", "reason");
				route.drive()
					.toggle(player(route));
				assertBlocks(route);
			})
			.thenSucceed();
	}

	/** It rests where something is in the way. The stone has to stay, and the build ends up next to it. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 900)
	static void clickWhereSomethingIsInTheWay(FreeformTestHelper helper) {
		TestRoute route = route(helper, RunMode.ON_CALL, PlaceMode.WHEN_IDLE);
		BlockPos inTheWay = TO.above(2)
			.east();
		helper.setBlock(inTheWay, Blocks.OBSIDIAN);
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> helper.assertValueEqual(route.movingBuild()
				.currentNode(), 1, "node"))
			.thenIdle(60)
			.thenExecute(() -> {
				helper.assertValueEqual(key(route.movingBuild()
					.whyNotHere()), "freeform.place_problem.in_the_way", "reason");
				helper.assertTrue(route.drive()
					.placeProblem() != null, "the goggles say nothing");
				route.drive()
					.toggle(player(route));
				assertBlocks(route);
				helper.assertBlockPresent(Blocks.OBSIDIAN, inTheWay);
				helper.assertTrue(route.drive()
					.placeProblem() == null, "the goggles still complain");
			})
			.thenSucceed();
	}

	/** Buried in rock there is no room at all. It has to stay whole, and come out once there is. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 900)
	static void noRoomAnywhere(FreeformTestHelper helper) {
		BlockPos from = new BlockPos(22, 14, 22);
		BlockPos to = new BlockPos(26, 14, 22);
		TestRoute route = new TestRoute(helper, 32, from, to).build(RunMode.CONTINUOUS, PlaceMode.NEVER)
			.start();
		BlockPos corner = new BlockPos(11, 3, 9);
		BlockPos otherCorner = new BlockPos(38, 28, 35);
		boolean[] rock = new boolean[1];
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(route.where(route.movingBuild()).x > 23.5, "not on its way"))
			.thenExecute(() -> {
				route.setSpeed(0);
				for (BlockPos pos : BlockPos.betweenClosed(corner, otherCorner))
					if (helper.getBlockState(pos)
						.isAir())
						helper.setBlock(pos.immutable(), Blocks.STONE);
			})
			.thenIdle(10)
			.thenExecute(() -> {
				route.drive()
					.toggle(player(route));
				route.movingBuild();
				route.assertNothingLost();
				for (BlockPos pos : BlockPos.betweenClosed(corner, otherCorner)) {
					rock[0] |= helper.getBlockState(pos)
						.is(Blocks.STONE);
					if (helper.getBlockState(pos)
						.is(Blocks.STONE))
						helper.setBlock(pos.immutable(), Blocks.AIR);
				}
				helper.assertTrue(rock[0], "there was no rock");
				route.drive()
					.toggle(player(route));
				assertBlocks(route);
			})
			.thenSucceed();
	}

	/** Without a drive or a route there is only the build itself to click. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 600)
	static void wrenchOnTheBuild(FreeformTestHelper helper) {
		TestRoute route = route(helper, RunMode.CONTINUOUS, PlaceMode.NEVER);
		turn(route, Axis.Z, 40);
		Player player = player(route);
		helper.startSequence()
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> {
				helper.destroyBlock(route.drivePos());
				breakRoute(route);
			})
			.thenIdle(10)
			.thenExecute(() -> {
				FreeformContraptionEntity build = route.movingBuild();
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AllItems.WRENCH.get()));
				build.handlePlayerInteraction(player, BlockPos.ZERO, Direction.UP, InteractionHand.MAIN_HAND);
				route.movingBuild();
				player.setShiftKeyDown(true);
				helper.assertTrue(build.handlePlayerInteraction(player, BlockPos.ZERO, Direction.UP,
					InteractionHand.MAIN_HAND), "the wrench did nothing");
				assertBlocks(route);
			})
			.thenSucceed();
	}

	/** Nobody clicks anything: it waits a while for a new drive, then comes apart by itself. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 900)
	static void withoutADriveItDoesNotFloatForever(FreeformTestHelper helper) {
		TestRoute route = route(helper, RunMode.CONTINUOUS, PlaceMode.NEVER);
		turn(route, Axis.Y, 70);
		helper.startSequence()
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> helper.destroyBlock(route.drivePos()))
			.thenIdle(150)
			.thenExecute(() -> {
				route.movingBuild();
				route.assertNothingLost();
			})
			.thenIdle(170)
			.thenExecute(() -> assertBlocks(route))
			.thenSucceed();
	}

	/** The drive still turns, but there is nothing left to go to. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 900)
	static void withoutWaypointsItBecomesBlocks(FreeformTestHelper helper) {
		TestRoute route = route(helper, RunMode.CONTINUOUS, PlaceMode.NEVER);
		helper.startSequence()
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> breakRoute(route))
			.thenIdle(300)
			.thenExecute(() -> route.assertPlaced(1))
			.thenIdle(100)
			.thenExecute(() -> route.assertPlaced(1))
			.thenSucceed();
	}

	/** The same without rotation, so it hangs between two points and is tilted too. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 900)
	static void withoutWaypointsAndRotationItBecomesBlocks(FreeformTestHelper helper) {
		TestRoute route = route(helper, RunMode.CONTINUOUS, PlaceMode.WHEN_IDLE);
		turn(route, Axis.X, 45);
		helper.startSequence()
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> {
				route.setSpeed(0);
				breakRoute(route);
			})
			.thenIdle(350)
			.thenExecute(() -> assertBlocks(route))
			.thenSucceed();
	}

	/** A build that was left floating by version 0.1.0, which saved less about it. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 900)
	static void floatingBuildFromAnOlderVersion(FreeformTestHelper helper) {
		TestRoute route = route(helper, RunMode.CONTINUOUS, PlaceMode.NEVER);
		turn(route, Axis.Y, 45);
		helper.startSequence()
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> {
				helper.destroyBlock(route.drivePos());
				breakRoute(route);
				helper.saveAndReload(route.movingBuild(), saved -> {
					saved.getCompound("Contraption")
						.remove("HoneyGlue");
					CompoundTag brain = saved.getCompound("State")
						.getCompound("Brain");
					helper.assertTrue(brain.contains("Lost"), "the test looks in the wrong place");
					brain.remove("Lost");
				});
			})
			.thenIdle(5)
			.thenExecute(() -> route.movingBuild())
			.thenIdle(320)
			.thenExecute(() -> assertBlocks(route))
			.thenSucceed();
	}

	// Honey Glue

	private static TestRoute honeyRoute(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, FROM, TO);
		route.honey = true;
		return route.build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
	}

	/** One glue for each pair of blocks, around the same blocks as before. */
	private static void assertHoneyAt(TestRoute route, BlockPos pivot, BlockPos stairs, BlockPos barrel, BlockPos top) {
		FreeformTestHelper helper = route.helper;
		var glues = helper.honeyGlues();
		helper.assertValueEqual(glues.size(), 3, "pieces of honey glue");
		BlockPos middle = new BlockPos(top.getX() / 2, top.getY() / 2, top.getZ() / 2);
		for (AABB box : new AABB[] { AABB.encapsulatingFullBlocks(pivot, pivot.offset(top)),
			AABB.encapsulatingFullBlocks(pivot.offset(middle), pivot.offset(stairs)),
			AABB.encapsulatingFullBlocks(pivot.offset(middle), pivot.offset(barrel)) })
			helper.assertTrue(glues.stream()
				.anyMatch(glue -> glue.getCenter()
					.distanceTo(box.getCenter()) < .01 && Math.abs(glue.getSize() - box.getSize()) < .01),
				"no honey glue around " + box + ", only " + glues);
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 900)
	static void honeyGlueHoldsAndStays(FreeformTestHelper helper) {
		if (!FreeformTestHelper.hasHoneyGlue()) {
			helper.assertTrue(!ModList.get()
				.isLoaded("simulated"), "Simulated is here, but its glue has another name");
			helper.succeed();
			return;
		}
		TestRoute route = honeyRoute(helper);
		turn(route, Axis.X, 90);
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> {
				helper.assertValueEqual(helper.honeyGlues()
					.size(), 0, "pieces of honey glue left behind");
				helper.saveAndReload(route.movingBuild());
			})
			// up becomes south, north becomes up
			.thenWaitUntil(() -> route.assertPlaced(1, pos -> new BlockPos(pos.getX(), -pos.getZ(), pos.getY())))
			.thenExecute(() -> assertHoneyAt(route, route.pivot(1), new BlockPos(0, 1, 1), new BlockPos(1, 0, 1),
				new BlockPos(0, 0, 2)))
			// The same glue has to hold for the way back.
			.thenExecute(() -> route.handle()
				.call(0))
			.thenIdle(20)
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenExecute(() -> assertHoneyAt(route, route.pivot(0), new BlockPos(0, 1, -1), new BlockPos(1, 1, 0),
				new BlockPos(0, 2, 0)))
			.thenSucceed();
	}

	/** The glue may be dragged over the drive too, which stays. And it takes a build that is far bigger than one glue. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 900)
	static void honeyGlueOverTheDrive(FreeformTestHelper helper) {
		if (!FreeformTestHelper.hasHoneyGlue()) {
			helper.assertTrue(!ModList.get()
				.isLoaded("simulated"), "Simulated is here, but its glue has another name");
			helper.succeed();
			return;
		}
		TestRoute route = new TestRoute(helper, 64, FROM, TO);
		route.honey = true;
		route.build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE);
		helper.honeyGlue(route.drivePos(), route.pivot(0)
			.above(2));
		route.start();
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenIdle(20)
			.thenWaitUntil(() -> route.assertPlaced(1))
			.thenExecute(() -> helper.assertBlockPresent(FreeformBlocks.ROUTE_DRIVE.get(), route.drivePos()))
			.thenSucceed();
	}
}
