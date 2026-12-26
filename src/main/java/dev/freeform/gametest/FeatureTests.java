package dev.freeform.gametest;

import static dev.freeform.gametest.CoreMotionTests.CORNER;
import static dev.freeform.gametest.CoreMotionTests.DRIVE;
import static dev.freeform.gametest.CoreMotionTests.END;
import static dev.freeform.gametest.CoreMotionTests.assertPlacedAt;
import static dev.freeform.gametest.CoreMotionTests.build;
import static dev.freeform.gametest.CoreMotionTests.buildLift;
import static dev.freeform.gametest.CoreMotionTests.link;
import static dev.freeform.gametest.CoreMotionTests.route;

import java.util.List;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.tterrag.registrate.util.entry.BlockEntry;

import dev.freeform.api.RouteHandle;
import dev.freeform.api.RoutePhase;
import dev.freeform.api.RouteStop;
import dev.freeform.api.RunMode;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.controls.FreeformControls;
import dev.freeform.content.controls.button.CallButtonBlock;
import dev.freeform.content.controls.panel.StopPanelBlock;
import dev.freeform.content.controls.panel.StopPanelCommandPacket;
import dev.freeform.content.controls.sequencer.RouteSequencerBlock;
import dev.freeform.content.controls.sequencer.RouteSequencerBlockEntity;
import dev.freeform.content.controls.sequencer.SequenceStep;
import dev.freeform.content.controls.sequencer.StartMode;
import dev.freeform.content.controls.sequencer.StepType;
import dev.freeform.content.module.RouteModuleBlock;
import dev.freeform.content.module.SignalMode;
import dev.freeform.content.module.StopModuleBlockEntity;
import dev.freeform.content.drive.RouteDriveBlockEntity;
import dev.freeform.content.waypoint.LinkedNode;
import dev.freeform.registry.FreeformBlocks;
import dev.freeform.registry.FreeformTabs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

/** Turns, stops and everything that steers, on the lift of {@link CoreMotionTests}. */
final class FeatureTests {
	private FeatureTests() {}

	/** Returns where the module stands. */
	private static BlockPos module(FreeformTestHelper helper, BlockEntry<?> block, BlockPos node, Direction side) {
		BlockPos pos = node.relative(side);
		helper.setBlock(pos, block.getDefaultState()
			.setValue(RouteModuleBlock.FACING, side));
		return pos;
	}

	private static void setTurn(FreeformTestHelper helper, BlockPos module, int row, int degrees) {
		helper.create.getBehavior(module, ScrollValueBehaviour.TYPE)
			.setValueSettings(helper.makeMockPlayer(GameType.CREATIVE),
				new ValueSettings(row, degrees), false);
	}

	private static void nameStop(FreeformTestHelper helper, BlockPos node, Direction side, String name) {
		BlockPos pos = module(helper, FreeformControls.STOP_MODULE, node, side);
		((StopModuleBlockEntity) helper.getBlockEntity(pos)).setName(name);
	}

	/** The lift's build at a node, after it was turned: the barrel and one corner of the floor moved around the carriage. */
	private static void assertTurnedAt(FreeformTestHelper helper, BlockPos node, BlockPos barrel, BlockPos floorCorner) {
		BlockPos carriage = node.above();
		helper.assertTrue(helper.contraptionsNear(new BlockPos(20, 15, 16), 30)
			.isEmpty(), "Still moving");
		helper.assertBlockPresent(FreeformBlocks.CARRIAGE.get(), carriage);
		helper.assertBlockPresent(Blocks.BARREL, carriage.offset(barrel));
		helper.assertBlockPresent(AllBlocks.ANDESITE_CASING.get(), carriage.offset(floorCorner));
		helper.assertValueEqual(helper.create.getTotalItems(carriage.offset(barrel)), 40L, "items in the barrel");
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void turnsOnTheWayAndBack(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		setTurn(helper, module(helper, FreeformControls.TURN_MODULE, CORNER, Direction.DOWN), 0, 90);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> route(helper).call(2))
			// clockwise seen from below
			.thenWaitUntil(() -> assertTurnedAt(helper, END, new BlockPos(1, 2, -1), new BlockPos(-1, 1, 1)))
			.thenExecute(() -> route(helper).call(0))
			.thenIdle(20)
			.thenWaitUntil(() -> assertPlacedAt(helper, DRIVE))
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void tiltsOnTheSpotAndBack(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		setTurn(helper, module(helper, FreeformControls.TURN_MODULE, CORNER, Direction.EAST), 2, 90);
		boolean[] turning = new boolean[1];
		helper.onEachTick(() -> turning[0] |= route(helper).phase() == RoutePhase.TURNING);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> assertTurnedAt(helper, END, new BlockPos(1, 1, -2), new BlockPos(-1, -1, -1)))
			.thenExecute(() -> helper.assertTrue(turning[0], "It never turned on the spot"))
			.thenExecute(() -> route(helper).call(0))
			.thenIdle(20)
			.thenWaitUntil(() -> assertPlacedAt(helper, DRIVE))
			.thenSucceed();
	}

	/** At 45 degrees it can't be blocks. It has to stay as it is and still take calls. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void staysWholeAtAnOddAngle(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		setTurn(helper, module(helper, FreeformControls.TURN_MODULE, CORNER, Direction.DOWN), 0, 45);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> helper.assertValueEqual(build(helper).currentNode(), 2, "node"))
			.thenIdle(100)
			.thenExecute(() -> {
				helper.assertValueEqual(build(helper).phase(), RoutePhase.RESTING, "phase");
				helper.assertValueEqual(FreeformTestHelper.itemCount(build(helper)), 40, "items");
				route(helper).call(0);
			})
			.thenIdle(20)
			.thenWaitUntil(() -> assertPlacedAt(helper, DRIVE))
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void curveCutsTheCorner(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		helper.create.getBehavior(module(helper, FreeformControls.CURVE_MODULE, CORNER, Direction.DOWN),
			ScrollValueBehaviour.TYPE)
			.setValue(5);
		Vec3 corner = Vec3.atCenterOf(helper.absolutePos(CORNER.above()));
		double[] nearest = { Double.MAX_VALUE };
		helper.onEachTick(() -> helper.contraptionsNear(new BlockPos(20, 15, 16), 30)
			.forEach(build -> nearest[0] = Math.min(nearest[0], build.position()
				.add(0, 0.5, 0)
				.distanceTo(corner))));
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> assertPlacedAt(helper, END))
			.thenExecute(() -> helper.assertTrue(nearest[0] > 0.5 && nearest[0] < 5, "Distance to the corner: " + nearest[0]))
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void buttonCallsTheBuild(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		nameStop(helper, DRIVE, Direction.EAST, "Top");
		nameStop(helper, END, Direction.EAST, "Bottom");
		BlockPos button = END.offset(5, 1, 0);
		helper.setBlock(button.below(), Blocks.STONE);
		helper.setBlock(button, FreeformControls.CALL_BUTTON.getDefaultState()
			.setValue(CallButtonBlock.FACE, AttachFace.FLOOR));
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> {
				helper.assertValueEqual(route(helper).stops()
					.stream()
					.map(RouteStop::name)
					.toList(), List.of("Top", "Bottom"), "stops");
				helper.useBlock(button);
				helper.assertBlockProperty(button, CallButtonBlock.LIT, true);
			})
			.thenWaitUntil(() -> assertPlacedAt(helper, END))
			.thenWaitUntil(() -> helper.assertBlockProperty(button, CallButtonBlock.LIT, false))
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 3200)
	static void sequencerRunsBackAndForth(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 256);
		nameStop(helper, DRIVE, Direction.EAST, "Top");
		nameStop(helper, END, Direction.EAST, "Bottom");
		BlockPos sequencer = DRIVE.west();
		helper.setBlock(sequencer, FreeformControls.ROUTE_SEQUENCER.getDefaultState()
			.setValue(RouteSequencerBlock.FACING, Direction.WEST));
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> {
				List<RouteStop> stops = route(helper).stops();
				BlockPos at = helper.absolutePos(sequencer);
				((RouteSequencerBlockEntity) helper.getBlockEntity(sequencer)).setProgram(
					List.of(SequenceStep.goTo(stops.get(1), at), SequenceStep.of(StepType.WAIT)
						.withValue(20), SequenceStep.goTo(stops.get(0), at), SequenceStep.of(StepType.END)),
					StartMode.ALWAYS);
			})
			.thenWaitUntil(() -> helper.assertValueEqual(route(helper).currentNode(), 2, "node"))
			.thenWaitUntil(() -> helper.assertValueEqual(route(helper).currentNode(), 0, "node"))
			.thenWaitUntil(() -> helper.assertValueEqual(route(helper).currentNode(), 2, "node"))
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void signalModulesHoldAndTell(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		BlockPos hold = module(helper, FreeformControls.SIGNAL_MODULE, CORNER, Direction.EAST);
		helper.create.getBehavior(hold, ScrollValueBehaviour.TYPE)
			.setValue(SignalMode.HOLD_UNTIL_POWERED.ordinal());
		BlockPos tell = module(helper, FreeformControls.SIGNAL_MODULE, END, Direction.EAST);
		BlockPos lamp = tell.east();
		helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> helper.assertValueEqual(build(helper).currentNode(), 1, "node"))
			.thenIdle(100)
			.thenExecute(() -> {
				helper.assertValueEqual(build(helper).currentNode(), 1, "node while held");
				Vec3 at = helper.relativeVec(build(helper).position());
				helper.assertTrue(Math.abs(at.z - 6.5) < 0.6, "It left while held: " + at);
				helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
				helper.setBlock(hold.east(), Blocks.REDSTONE_BLOCK);
			})
			.thenWaitUntil(() -> assertPlacedAt(helper, END))
			.thenExecute(() -> helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, true))
			.thenExecute(() -> route(helper).call(0))
			.thenIdle(20)
			.thenWaitUntil(() -> assertPlacedAt(helper, DRIVE))
			.thenExecute(() -> helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false))
			.thenSucceed();
	}

	/** A panel on the moving build, pressed by someone who rides along. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void panelOnBoardPicksTheStop(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 64);
		nameStop(helper, DRIVE, Direction.EAST, "Top");
		nameStop(helper, END, Direction.EAST, "Bottom");
		BlockPos onBoard = new BlockPos(1, 2, -1);
		helper.setBlock(DRIVE.above()
			.offset(onBoard), FreeformControls.STOP_PANEL.getDefaultState()
				.setValue(StopPanelBlock.FACING, Direction.NORTH));
		ServerPlayer[] rider = new ServerPlayer[1];
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> build(helper))
			.thenIdle(30)
			.thenExecute(() -> {
				FreeformContraptionEntity build = build(helper);
				rider[0] = helper.addServerPlayer(DRIVE.above(3));
				new StopPanelCommandPacket(build.getId(), onBoard, 0).handle(rider[0]);
				List<Integer> calls = RouteHandle.ofEntity(build)
					.pendingCalls();
				helper.removePlayer(rider[0]);
				helper.assertTrue(calls.contains(0), "The panel's call is missing: " + calls);
			})
			.thenWaitUntil(() -> helper.assertValueEqual(route(helper).currentNode(), 2, "node"))
			.thenWaitUntil(() -> assertPlacedAt(helper, DRIVE))
			.thenExecute(() -> helper.assertBlockPresent(FreeformControls.STOP_PANEL.get(), DRIVE.above()
				.offset(onBoard)))
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void loopNeverTurnsBack(FreeformTestHelper helper) {
		buildLift(helper, RunMode.CONTINUOUS, 256);
		link(helper, END, DRIVE);
		int[] last = { 0 };
		int[] rounds = new int[1];
		helper.onEachTick(() -> {
			if (helper.contraptionsNear(new BlockPos(20, 15, 16), 30)
				.isEmpty())
				return;
			int node = build(helper).currentNode();
			if (node == last[0])
				return;
			helper.assertValueEqual(node, (last[0] + 1) % 3, "node after " + last[0]);
			last[0] = node;
			if (node == 0)
				rounds[0]++;
		});
		helper.succeedWhen(() -> helper.assertTrue(rounds[0] >= 2, "Only " + rounds[0] + " rounds"));
	}

	/** Create itself can crash the server when an entity's centre lies exactly on a block's centre (its issue 10218). */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 1200)
	static void thingsExactlyInTheMiddleOfABlock(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> build(helper))
			.thenIdle(40)
			.thenExecute(() -> route(helper).setHalted(true))
			.thenIdle(20)
			.thenExecute(() -> {
				FreeformContraptionEntity build = build(helper);
				for (BlockPos block : new BlockPos[] { new BlockPos(0, 1, 0), new BlockPos(1, 1, 1), new BlockPos(0, 2, 0),
					new BlockPos(-1, 1, 0) }) {
					Vec3 centre = build.toGlobalVector(Vec3.atCenterOf(block), 1);
					for (Vec3 motion : new Vec3[] { Vec3.ZERO, new Vec3(0, -0.2, 0), new Vec3(0.1, 0, 0) }) {
						ItemEntity item = new ItemEntity(helper.getLevel(), 0, 0, 0, new ItemStack(Items.STICK));
						item.setNoGravity(true);
						item.setPos(centre.subtract(0, item.getBbHeight() / 2, 0));
						item.setDeltaMovement(motion);
						item.setNeverPickUp();
						helper.getLevel()
							.addFreshEntity(item);
					}
				}
			})
			.thenIdle(40)
			.thenExecute(() -> route(helper).setHalted(false))
			.thenWaitUntil(() -> assertPlacedAt(helper, END))
			.thenSucceed();
	}

	/** A build with a turn behind it halts on the way back, at a node before that turn. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void haltsOnTheWayBackWithoutAJump(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		setTurn(helper, module(helper, FreeformControls.TURN_MODULE, END, Direction.DOWN), 0, 90);
		module(helper, FreeformControls.WAIT_MODULE, CORNER, Direction.EAST);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> assertTurnedAt(helper, END, new BlockPos(1, 2, -1), new BlockPos(-1, 1, 1)))
			.thenExecute(() -> route(helper).call(0))
			.thenIdle(20)
			.thenWaitUntil(() -> assertPlacedAt(helper, DRIVE))
			.thenSucceed();
	}

	/** The first waypoint goes while the build is at the far end. The rest of the route joins up and still works. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void routeGetsShorterWhileItIsAway(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> assertPlacedAt(helper, END))
			.thenExecute(() -> helper.destroyBlock(CORNER))
			.thenIdle(2)
			.thenExecute(() -> {
				helper.assertValueEqual(route(helper).nodeCount(), 2, "points");
				helper.assertValueEqual(route(helper).currentNode(), 1, "node");
				helper.assertTrue(route(helper).call(0), "The call was not taken");
			})
			.thenIdle(20)
			.thenWaitUntil(() -> assertPlacedAt(helper, DRIVE))
			.thenSucceed();
	}

	/** Asked to become blocks where there is no room: it stays whole, and still takes calls. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void askedToPlaceWhereItDoesNotFit(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		BlockPos obstacle = END.above()
			.offset(-1, 1, -1);
		helper.setBlock(obstacle, Blocks.LIGHT);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> route(helper).call(2))
			.thenWaitUntil(() -> helper.assertValueEqual(build(helper).currentNode(), 2, "node"))
			.thenExecute(() -> ((RouteDriveBlockEntity) helper.getBlockEntity(DRIVE))
				.toggle(helper.makeMockPlayer(GameType.CREATIVE)))
			.thenIdle(60)
			.thenExecute(() -> {
				helper.assertBlockPresent(Blocks.LIGHT, obstacle);
				helper.assertValueEqual(FreeformTestHelper.itemCount(build(helper)), 40, "items");
				route(helper).call(0);
			})
			// It still wants to become blocks, and here it can. After that it goes home on a new call.
			.thenWaitUntil(() -> assertPlacedAt(helper, CORNER))
			.thenIdle(40)
			.thenExecute(() -> {
				assertPlacedAt(helper, CORNER);
				helper.assertTrue(route(helper).call(0), "The call was not taken");
			})
			.thenIdle(20)
			.thenWaitUntil(() -> assertPlacedAt(helper, DRIVE))
			.thenSucceed();
	}

	/** An item that is listed twice stops the game when someone opens the creative inventory. */
	@GameTest(template = "empty_16x16x16")
	static void creativeTabsCanBeBuilt(FreeformTestHelper helper) {
		CreativeModeTabs.tryRebuildTabContents(helper.getLevel()
			.enabledFeatures(), true, helper.getLevel()
				.registryAccess());
		helper.assertValueEqual(FreeformTabs.MAIN.get()
			.getDisplayItems()
			.size(), 12, "items in our tab");
		helper.succeed();
	}

	/** A route may only be closed at its own drive, or it would take another route's build. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 200)
	static void doesNotLinkToAnotherDrive(FreeformTestHelper helper) {
		buildLift(helper, RunMode.ON_CALL, 128);
		BlockPos other = new BlockPos(20, 20, 20);
		helper.setBlock(other, FreeformBlocks.ROUTE_DRIVE.getDefaultState());
		helper.assertTrue(
			LinkedNode.link(helper.getLevel(), helper.absolutePos(END), helper.absolutePos(other)) != null,
			"It was linked to another drive");
		helper.assertTrue(
			LinkedNode.link(helper.getLevel(), helper.absolutePos(END), helper.absolutePos(DRIVE)) == null,
			"It can't be closed at its own drive");
		helper.succeed();
	}

	/** One pulse is one trip to the next stop, also if someone changes the route while the build waits on the way. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void changedRouteDoesNotEndATrip(FreeformTestHelper helper) {
		buildLift(helper, RunMode.STEP, 128);
		nameStop(helper, DRIVE, Direction.EAST, "Top");
		nameStop(helper, END, Direction.EAST, "Bottom");
		module(helper, FreeformControls.WAIT_MODULE, CORNER, Direction.EAST);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> helper.setBlock(DRIVE.north(), Blocks.REDSTONE_BLOCK))
			.thenWaitUntil(() -> helper.assertValueEqual(build(helper).currentNode(), 1, "node"))
			.thenExecute(() -> module(helper, FreeformControls.SPEED_MODULE, DRIVE, Direction.SOUTH))
			.thenWaitUntil(() -> assertPlacedAt(helper, END))
			.thenSucceed();
	}

	/** A build that runs by itself only passes a middle point. Whoever called it there must not wait for ever. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 1600)
	static void passingAnswersACall(FreeformTestHelper helper) {
		buildLift(helper, RunMode.CONTINUOUS, 128);
		helper.startSequence()
			.thenWaitUntil(() -> build(helper))
			.thenExecute(() -> {
				helper.assertTrue(route(helper).call(1), "The call was not taken");
				helper.assertValueEqual(route(helper).pendingCalls(), List.of(1), "calls");
			})
			.thenWaitUntil(() -> helper.assertValueEqual(build(helper).currentNode(), 1, "node"))
			.thenExecute(() -> helper.assertValueEqual(route(helper).pendingCalls(), List.of(), "calls after it went by"))
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1200)
	static void workaroundDriveBack(FreeformTestHelper helper) {
		buildLift(helper, RunMode.CONTINUOUS, 64);
		
		helper.startSequence()
			.thenWaitUntil(() -> build(helper))
			.thenIdle(90)
			.thenExecute(() -> {
				
				helper.destroyBlock(CORNER);
				helper.destroyBlock(END);
				helper.destroyBlock(DRIVE);
			})
			.thenIdle(100)
			.thenExecute(() -> {
				build(helper);
				helper.setBlock(DRIVE, FreeformBlocks.ROUTE_DRIVE.getDefaultState().setValue(dev.freeform.content.drive.RouteDriveBlock.FACING, Direction.UP));
			})
			.thenIdle(10)
			.thenExecute(() -> ((RouteDriveBlockEntity) helper.getBlockEntity(DRIVE))
				.toggle(helper.makeMockPlayer(GameType.CREATIVE)))
			.thenIdle(600)
			.thenExecute(() -> {
				var left = helper.contraptionsNear(new BlockPos(20, 15, 16), 30);
				helper.assertTrue(left.isEmpty(), "still a moving build: " + left.stream().map(b -> helper.relativeVec(b.position()) + " "
					+ ((FreeformContraptionEntity) b).phase() + " " + ((FreeformContraptionEntity) b).currentNode()).toList());
			})
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1200)
	static void workaroundDriveKept(FreeformTestHelper helper) {
		buildLift(helper, RunMode.CONTINUOUS, 64);
		
		helper.startSequence()
			.thenWaitUntil(() -> build(helper))
			.thenIdle(90)
			.thenExecute(() -> {
				
				helper.destroyBlock(CORNER);
				helper.destroyBlock(END);
				
			})
			.thenIdle(100)
			.thenExecute(() -> {
				build(helper);
				
			})
			.thenIdle(10)
			.thenExecute(() -> ((RouteDriveBlockEntity) helper.getBlockEntity(DRIVE))
				.toggle(helper.makeMockPlayer(GameType.CREATIVE)))
			.thenIdle(600)
			.thenExecute(() -> {
				var left = helper.contraptionsNear(new BlockPos(20, 15, 16), 30);
				helper.assertTrue(left.isEmpty(), "still a moving build: " + left.stream().map(b -> helper.relativeVec(b.position()) + " "
					+ ((FreeformContraptionEntity) b).phase() + " " + ((FreeformContraptionEntity) b).currentNode()).toList());
			})
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1200)
	static void workaroundTurned90(FreeformTestHelper helper) {
		buildLift(helper, RunMode.CONTINUOUS, 64);
		setTurn(helper, module(helper, FreeformControls.TURN_MODULE, CORNER, Direction.DOWN), 0, 90);
		helper.startSequence()
			.thenWaitUntil(() -> build(helper))
			.thenIdle(90)
			.thenExecute(() -> {
				helper.destroyBlock(CORNER.below());
				helper.destroyBlock(CORNER);
				helper.destroyBlock(END);
				helper.destroyBlock(DRIVE);
			})
			.thenIdle(100)
			.thenExecute(() -> {
				build(helper);
				helper.setBlock(DRIVE, FreeformBlocks.ROUTE_DRIVE.getDefaultState().setValue(dev.freeform.content.drive.RouteDriveBlock.FACING, Direction.UP));
			})
			.thenIdle(10)
			.thenExecute(() -> ((RouteDriveBlockEntity) helper.getBlockEntity(DRIVE))
				.toggle(helper.makeMockPlayer(GameType.CREATIVE)))
			.thenIdle(600)
			.thenExecute(() -> {
				var left = helper.contraptionsNear(new BlockPos(20, 15, 16), 30);
				helper.assertTrue(left.isEmpty(), "still a moving build: " + left.stream().map(b -> helper.relativeVec(b.position()) + " "
					+ ((FreeformContraptionEntity) b).phase() + " " + ((FreeformContraptionEntity) b).currentNode()).toList());
			})
			.thenSucceed();
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 1200)
	static void workaroundTilted45(FreeformTestHelper helper) {
		buildLift(helper, RunMode.CONTINUOUS, 64);
		setTurn(helper, module(helper, FreeformControls.TURN_MODULE, CORNER, Direction.DOWN), 0, 45);
		helper.startSequence()
			.thenWaitUntil(() -> build(helper))
			.thenIdle(90)
			.thenExecute(() -> {
				helper.destroyBlock(CORNER.below());
				helper.destroyBlock(CORNER);
				helper.destroyBlock(END);
				helper.destroyBlock(DRIVE);
			})
			.thenIdle(100)
			.thenExecute(() -> {
				build(helper);
				helper.setBlock(DRIVE, FreeformBlocks.ROUTE_DRIVE.getDefaultState().setValue(dev.freeform.content.drive.RouteDriveBlock.FACING, Direction.UP));
			})
			.thenIdle(10)
			.thenExecute(() -> ((RouteDriveBlockEntity) helper.getBlockEntity(DRIVE))
				.toggle(helper.makeMockPlayer(GameType.CREATIVE)))
			.thenIdle(600)
			.thenExecute(() -> {
				var left = helper.contraptionsNear(new BlockPos(20, 15, 16), 30);
				helper.assertTrue(left.isEmpty(), "still a moving build: " + left.stream().map(b -> helper.relativeVec(b.position()) + " "
					+ ((FreeformContraptionEntity) b).phase() + " " + ((FreeformContraptionEntity) b).currentNode()).toList());
			})
			.thenSucceed();
	}
}
