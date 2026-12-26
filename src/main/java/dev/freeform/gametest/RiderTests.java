package dev.freeform.gametest;

import java.util.function.Consumer;

import dev.freeform.api.NodeSettings;
import dev.freeform.api.RunMode;
import dev.freeform.api.TurnMode;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.drive.PlaceMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Things that ride along. Animals and items only: a standing player is moved by that player's own game, which a test
 * server doesn't have.
 */
final class RiderTests {
	/** Top of the platform, from the pivot. */
	private static final double FLOOR = 2;

	private RiderTests() {}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void standsWhileItGoesSideways(FreeformTestHelper helper) {
		standing(helper, 64, new BlockPos(4, 4, 7), new BlockPos(11, 4, 7), settings -> {});
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void standsWhileItGoesUp(FreeformTestHelper helper) {
		standing(helper, 64, new BlockPos(7, 3, 7), new BlockPos(7, 10, 8), settings -> {});
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void standsWhileItGoesUpFast(FreeformTestHelper helper) {
		standing(helper, 256, new BlockPos(7, 3, 7), new BlockPos(7, 10, 8), settings -> {});
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void standsWhileItGoesDown(FreeformTestHelper helper) {
		standing(helper, 64, new BlockPos(7, 10, 8), new BlockPos(7, 3, 7), settings -> {});
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void standsOnASlantWithAQuarterTurn(FreeformTestHelper helper) {
		standing(helper, 64, new BlockPos(4, 4, 4), new BlockPos(11, 8, 11),
			settings -> settings.turn(Axis.Y, 90, TurnMode.ON_THE_WAY));
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void standsOnATiltedFloor(FreeformTestHelper helper) {
		standing(helper, 32, new BlockPos(4, 5, 7), new BlockPos(11, 5, 7),
			settings -> settings.turn(Axis.Z, 15, TurnMode.ON_THE_WAY));
	}

	private static void standing(FreeformTestHelper helper, int rpm, BlockPos from, BlockPos to,
		Consumer<NodeSettings> settings) {
		TestRoute route = new TestRoute(helper, rpm, from, to).build(RunMode.ON_CALL, PlaceMode.NEVER)
			.withPlatform(2)
			.start();
		TestModule end = TestModule.under(route, 1, settings);
		Vec3 cowAt = new Vec3(-.6, FLOOR, 1.5);
		Vec3 itemAt = new Vec3(1.5, FLOOR, 1.5);
		Vec3 pivot = Vec3.atLowerCornerOf(route.pivot(0));
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, pivot.add(cowAt));
		ItemEntity item = helper.create.spawnItem(route.pivot(0), new ItemStack(Items.EMERALD));
		item.setPos(helper.absoluteVec(pivot.add(itemAt)));
		item.setDeltaMovement(Vec3.ZERO);
		item.setUnlimitedLifetime();
		helper.startSequence()
			.thenIdle(20)
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> helper.assertTrue(end.arrived == 1, "not there yet: " + route.describe()))
			.thenIdle(10)
			.thenExecute(() -> {
				FreeformContraptionEntity build = route.movingBuild();
				onBoard(helper, build, cow, cowAt, "cow");
				onBoard(helper, build, item, itemAt, "item");
			})
			.thenSucceed();
	}

	private static void onBoard(FreeformTestHelper helper, FreeformContraptionEntity build, Entity rider, Vec3 start,
		String what) {
		helper.assertTrue(rider.isAlive(), "the " + what + " is gone");
		Vec3 now = build.toLocalVector(rider.position(), 1);
		helper.assertTrue(now.distanceTo(start) < 1,
			"the %s started at %s on the build and is now at %s".formatted(what, start, now));
	}

	/** In a seat, over a slant and a quarter turn, and still seated once the build is blocks again. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void keepsItsSeat(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, new BlockPos(4, 4, 4), new BlockPos(11, 8, 11))
			.build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE);
		BlockPos seat = route.pivot(0)
			.above()
			.west();
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, seat.above());
		helper.placeSeatWith(seat, cow);
		helper.glue(route.pivot(0)
			.above(), seat);
		route.start();
		TestModule.under(route, 1, settings -> settings.turn(Axis.Y, 90, TurnMode.ON_THE_WAY));
		// West of the casing, a quarter turn to the left later: south of it.
		BlockPos after = route.pivot(1)
			.above()
			.south();
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> helper.assertTrue(cow.getVehicle() == route.movingBuild(), "the cow is not on board"))
			.thenWaitUntil(() -> helper.assertTrue(route.build() == null, "still moving: " + route.describe()))
			.thenExecute(() -> {
				helper.assertTrue(cow.isPassenger(), "the cow lost its seat");
				Vec3 off = cow.position()
					.subtract(Vec3.atBottomCenterOf(helper.absolutePos(after)));
				helper.assertTrue(off.length() < 1.2, "the cow is " + off + " away from its seat");
			})
			.thenSucceed();
	}
}
