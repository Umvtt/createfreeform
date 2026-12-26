package dev.freeform.gametest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;

import dev.freeform.api.RouteHandle;
import dev.freeform.api.RunMode;
import dev.freeform.content.carriage.CarriageBlock;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.drive.RouteDriveBlock;
import dev.freeform.content.drive.RouteDriveBlockEntity;
import dev.freeform.content.waypoint.LinkedNode;
import dev.freeform.content.waypoint.WaypointBlock;
import dev.freeform.registry.FreeformBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The core on a real server: one build that goes diagonally down and then sideways, and comes back. */
final class CoreMotionTests {
	static final BlockPos DRIVE = new BlockPos(6, 24, 6);
	static final BlockPos CORNER = new BlockPos(26, 5, 6);
	static final BlockPos END = new BlockPos(26, 5, 28);

	private CoreMotionTests() {}

	static void buildLift(FreeformTestHelper helper, RunMode mode, int rpm) {
		helper.setBlock(DRIVE, FreeformBlocks.ROUTE_DRIVE.getDefaultState()
			.setValue(RouteDriveBlock.FACING, Direction.UP));
		for (BlockPos pos : new BlockPos[] { CORNER, END })
			helper.setBlock(pos, FreeformBlocks.WAYPOINT.getDefaultState()
				.setValue(WaypointBlock.FACING, Direction.UP));
		link(helper, DRIVE, CORNER);
		link(helper, CORNER, END);
		helper.create.getBehavior(DRIVE, ScrollValueBehaviour.TYPE)
			.setValue(mode.ordinal());

		BlockPos carriage = DRIVE.above();
		helper.setBlock(carriage, FreeformBlocks.CARRIAGE.getDefaultState()
			.setValue(CarriageBlock.FACING, Direction.UP));
		helper.fill(carriage.offset(-1, 1, -1), carriage.offset(1, 1, 1), AllBlocks.ANDESITE_CASING.getDefaultState());
		helper.setBlock(carriage.offset(1, 2, 1), Blocks.BARREL);
		helper.insert(carriage.offset(1, 2, 1), new ItemStack(Items.IRON_INGOT, 40));
		helper.glue(carriage.offset(-1, 1, -1), carriage.offset(1, 2, 1));
		helper.placeMotor(DRIVE.below(), Direction.UP, rpm);
	}

	static void link(FreeformTestHelper helper, BlockPos from, BlockPos to) {
		Component problem = LinkedNode.link(helper.getLevel(), helper.absolutePos(from), helper.absolutePos(to));
		helper.assertTrue(problem == null, "Can't link: " + (problem == null ? "" : problem.getString()));
	}

	static RouteHandle route(FreeformTestHelper helper) {
		RouteHandle route = RouteHandle.ofNode(helper.getLevel(), helper.absolutePos(END));
		if (route == null)
			throw new IllegalStateException("The last waypoint doesn't know its drive");
		return route;
	}

	static FreeformContraptionEntity build(FreeformTestHelper helper) {
		AbstractContraptionEntity entity = helper.onlyContraptionNear(new BlockPos(20, 15, 16), 30);
		helper.assertTrue(entity instanceof FreeformContraptionEntity, "Not our build: " + entity);
		return (FreeformContraptionEntity) entity;
	}

	static void assertPlacedAt(FreeformTestHelper helper, BlockPos node) {
		BlockPos carriage = node.above();
		helper.assertTrue(helper.contraptionsNear(new BlockPos(20, 15, 16), 30)
			.isEmpty(), "Still moving");
		helper.assertBlockPresent(FreeformBlocks.CARRIAGE.get(), carriage);
		helper.assertBlockPresent(AllBlocks.ANDESITE_CASING.get(), carriage.offset(-1, 1, -1));
		helper.assertBlockPresent(Blocks.BARREL, carriage.offset(1, 2, 1));
		helper.assertValueEqual(helper.create.getTotalItems(carriage.offset(1, 2, 1)), 40L, "items in the barrel");
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void diagonalThenSidewaysAndBack(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> {
				assertPlacedAt(helper, DRIVE);
				helper.assertTrue(route(helper).call(2), "The call was not taken");
			})
			.thenWaitUntil(() -> build(helper))
			.thenIdle(40)
			.thenExecute(() -> {
				FreeformContraptionEntity build = build(helper);
				Vec3 at = helper.relativeVec(build.position());
				double down = 25 - at.y;
				double along = at.x - 6;
				helper.assertTrue(down > 1 && Math.abs(along / 20 - down / 19) < 0.01, "Not on the diagonal: " + at);
				helper.assertValueEqual(FreeformTestHelper.itemCount(build), 40, "items on the way");
			})
			.thenWaitUntil(() -> assertPlacedAt(helper, END))
			.thenExecute(() -> helper.assertBlockPresent(Blocks.AIR, DRIVE.above()))
			.thenExecute(() -> route(helper).call(0))
			.thenIdle(20)
			.thenWaitUntil(() -> assertPlacedAt(helper, DRIVE))
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1200)
	static void survivesReloadOnTheWay(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		helper.startSequence()
			.thenIdle(10)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> build(helper))
			.thenIdle(50)
			.thenExecute(() -> {
				FreeformContraptionEntity before = build(helper);
				Vec3 at = before.position();
				FreeformContraptionEntity after = helper.saveAndReload(before);
				helper.assertNear(after.position(), at, 0.001, "The build after loading");
			})
			.thenWaitUntil(() -> assertPlacedAt(helper, END))
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1200)
	static void waitsWhenSomethingIsInTheWay(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 256);
		BlockPos obstacle = END.above().offset(-1, 1, -1);
		helper.setBlock(obstacle, Blocks.STONE);
		helper.startSequence()
			.thenIdle(10)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> build(helper))
			.thenWaitUntil(() -> helper.assertValueEqual(build(helper).currentNode(), 2, "node"))
			.thenIdle(80)
			.thenExecute(() -> {
				build(helper);
				helper.assertBlockPresent(Blocks.STONE, obstacle);
				helper.setBlock(obstacle, Blocks.AIR);
			})
			.thenWaitUntil(() -> assertPlacedAt(helper, END))
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1200)
	static void keepsTheBuildWhenTheDriveBreaks(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		helper.startSequence()
			.thenIdle(10)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> build(helper))
			.thenIdle(45)
			.thenExecute(() -> helper.destroyBlock(DRIVE))
			.thenIdle(100)
			.thenExecute(() -> {
				FreeformContraptionEntity build = build(helper);
				helper.assertTrue(build.isAlive(), "The build is gone");
				helper.assertValueEqual(FreeformTestHelper.itemCount(build), 40, "items");
				Vec3 at = build.position();
				helper.assertTrue(helper.relativeVec(at).y < 24, "It never moved");
			})
			// A new drive in the same place takes it over, and it goes on.
			.thenExecute(() -> helper.setBlock(DRIVE, FreeformBlocks.ROUTE_DRIVE.getDefaultState()
				.setValue(RouteDriveBlock.FACING, Direction.UP)))
			.thenWaitUntil(() -> helper.assertValueEqual(build(helper).currentNode(), 2, "node"))
			// It has joined the old route, so it goes back and forth like any drive.
			.thenExecute(() -> helper.assertTrue(!((RouteDriveBlockEntity) helper.getBlockEntity(DRIVE)).hasNoRoute(),
				"no waypoint is linked to it"))
			.thenWaitUntil(() -> helper.assertValueEqual(build(helper).currentNode(), 0, "node"))
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 900)
	static void keepsGoingEndToEnd(FreeformTestHelper helper) {
		buildLift(helper, RunMode.CONTINUOUS, 256);
		int[] visits = new int[1];
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertValueEqual(build(helper).currentNode(), 2, "node"))
			.thenWaitUntil(() -> helper.assertValueEqual(build(helper).currentNode(), 0, "node"))
			.thenExecute(() -> visits[0]++)
			.thenWaitUntil(() -> helper.assertValueEqual(build(helper).currentNode(), 2, "node"))
			.thenExecute(() -> helper.setMotorSpeed(DRIVE.below(), 0))
			.thenIdle(60)
			.thenExecute(() -> helper.assertValueEqual(build(helper).targetNode() >= -1, true, "stopped softly"))
			.thenSucceed();
	}

	/** Mobs are carried by the server, so this shows that the floor takes its load along. Players are another matter. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 1200)
	static void carriesWhatStandsOnIt(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 64);
		LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, DRIVE.above(3).west());
		helper.startSequence()
			.thenIdle(20)
			.thenExecute(() -> route(helper).call(1))
			.thenWaitUntil(() -> build(helper))
			.thenIdle(120)
			.thenExecute(() -> {
				FreeformContraptionEntity build = build(helper);
				Vec3 local = build.toLocalVector(cow.position(), 1);
				helper.assertTrue(local.y > 1.7 && local.y < 2.6 && Math.abs(local.x) < 2 && Math.abs(local.z) < 2,
					"The cow is at " + local + " of the build");
			})
			.thenSucceed();
	}
}
