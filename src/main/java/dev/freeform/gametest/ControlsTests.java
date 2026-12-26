package dev.freeform.gametest;

import java.util.List;

import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.tterrag.registrate.util.entry.BlockEntry;

import dev.freeform.api.RouteStop;
import dev.freeform.api.RunMode;
import dev.freeform.content.controls.FreeformControls;
import dev.freeform.content.controls.button.CallButtonBlock;
import dev.freeform.content.controls.button.CallButtonMode;
import dev.freeform.content.controls.panel.StopPanelBlockEntity;
import dev.freeform.content.controls.sequencer.RouteSequencerBlock;
import dev.freeform.content.controls.sequencer.RouteSequencerBlockEntity;
import dev.freeform.content.controls.sequencer.SequenceStep;
import dev.freeform.content.controls.sequencer.StartMode;
import dev.freeform.content.controls.sequencer.StepType;
import dev.freeform.content.drive.PlaceMode;
import dev.freeform.content.module.RouteModuleBlock;
import dev.freeform.content.module.SpeedScrollBehaviour;
import dev.freeform.content.module.StopModuleBlock;
import dev.freeform.content.module.StopModuleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

/** Mistakes that were made once in the modules, buttons, panels and sequencers, and the speed module's smoothness. */
final class ControlsTests {
	private static final BlockPos A = new BlockPos(3, 4, 7);
	private static final BlockPos B = new BlockPos(8, 4, 7);
	private static final BlockPos C = new BlockPos(12, 4, 7);

	private ControlsTests() {}

	/** Returns where the module stands. */
	private static BlockPos module(FreeformTestHelper helper, BlockEntry<?> block, BlockPos node, Direction side) {
		BlockPos pos = node.relative(side);
		helper.setBlock(pos, block.getDefaultState()
			.setValue(RouteModuleBlock.FACING, side));
		return pos;
	}

	private static BlockPos button(FreeformTestHelper helper, BlockPos pos, CallButtonMode mode) {
		helper.setBlock(pos, FreeformControls.CALL_BUTTON.getDefaultState()
			.setValue(CallButtonBlock.FACE, AttachFace.FLOOR));
		helper.create.getBehavior(pos, ScrollValueBehaviour.TYPE)
			.setValue(mode.ordinal());
		return pos;
	}

	private static BlockPos sequencer(FreeformTestHelper helper) {
		BlockPos pos = A.west();
		helper.setBlock(pos, FreeformControls.ROUTE_SEQUENCER.getDefaultState()
			.setValue(RouteSequencerBlock.FACING, Direction.WEST));
		return pos;
	}

	private static AABB box(FreeformTestHelper helper, BlockPos from, BlockPos to) {
		return AABB.encapsulatingFullBlocks(helper.absolutePos(from), helper.absolutePos(to));
	}

	/** Copies blocks the way a structure block or a schematic does. {@code to} is where {@code from} ends up. */
	private static void copy(FreeformTestHelper helper, BlockPos from, BlockPos size, BlockPos to, Mirror mirror) {
		ServerLevel level = helper.getLevel();
		StructureTemplate template = new StructureTemplate();
		template.fillFromWorld(level, helper.absolutePos(from), size, false, null);
		BlockPos at = helper.absolutePos(to);
		StructurePlaceSettings settings = new StructurePlaceSettings().setMirror(mirror);
		template.placeInWorld(level, at, at, settings, level.getRandom(), Block.UPDATE_ALL);
		if (mirror == Mirror.NONE)
			return;
		// What Create's schematics do after placing.
		StructureTransform transform = new StructureTransform(BlockPos.ZERO, Axis.Y, Rotation.NONE, mirror);
		for (BlockPos offset : BlockPos.betweenClosed(BlockPos.ZERO, size.offset(-1, -1, -1))) {
			BlockEntity be = level.getBlockEntity(at.offset(StructureTemplate.calculateRelativePosition(settings, offset)));
			if (be != null)
				transform.apply(be);
		}
	}

	/** A copied panel kept the place of the route it was copied from, and steered that one. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 1500)
	static void copiedPanelSteersTheRouteBesideIt(FreeformTestHelper helper) {
		TestRoute original = new TestRoute(helper, 64, A, C).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE);
		original.area = box(helper, new BlockPos(0, 1, 0), new BlockPos(20, 20, 20));
		original.start();
		BlockPos panel = A.south(3);
		helper.setBlock(panel, FreeformControls.STOP_PANEL.getDefaultState());

		BlockPos start = new BlockPos(26, 4, 28);
		TestRoute other = new TestRoute(helper, 64, start, start.east(9));
		other.area = box(helper, new BlockPos(22, 1, 22), new BlockPos(40, 20, 36));
		BlockPos copy = start.south(3);
		helper.startSequence()
			.thenIdle(50)
			.thenExecute(() -> {
				helper.assertTrue(((StopPanelBlockEntity) helper.getBlockEntity(panel)).getRoute() != null,
					"The first panel has no route");
				copy(helper, panel, new BlockPos(1, 1, 1), copy, Mirror.NONE);
			})
			.thenIdle(50)
			.thenExecute(() -> {
				helper.assertTrue(((StopPanelBlockEntity) helper.getBlockEntity(copy)).getRoute() == null,
					"The copy knows a route that is far away");
				other.build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
					.start();
			})
			.thenIdle(90)
			.thenExecute(() -> {
				var route = ((StopPanelBlockEntity) helper.getBlockEntity(copy)).getRoute();
				helper.assertTrue(route != null, "The copy didn't find the route beside it");
				helper.assertTrue(route.call(1), "The call was not taken");
			})
			.thenWaitUntil(() -> other.assertPlaced(1))
			.thenExecute(() -> original.assertPlaced(0))
			.thenSucceed();
	}

	/** "Go to 2" was kept as a name. When stop 2 was switched off, stop 3 became the new 2 and the build went there. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1500)
	static void sequencerWaitsForAStopThatIsSwitchedOff(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B, C).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		for (BlockPos node : List.of(A, B, C))
			module(helper, FreeformControls.STOP_MODULE, node, Direction.SOUTH);
		BlockPos sequencer = sequencer(helper);
		BlockPos signal = B.south(2);
		SequenceStep[] step = new SequenceStep[1];
		helper.startSequence()
			.thenIdle(40)
			.thenExecute(() -> {
				List<RouteStop> stops = route.handle()
					.stops();
				helper.assertValueEqual(stops.stream()
					.map(RouteStop::name)
					.toList(), List.of("1", "2", "3"), "stops");
				step[0] = SequenceStep.goTo(stops.get(1), stops, helper.absolutePos(sequencer));
				helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
			})
			.thenIdle(40)
			.thenExecute(() -> {
				helper.assertValueEqual(route.handle()
					.stops()
					.stream()
					.map(RouteStop::node)
					.toList(), List.of(0, 2), "stops while one is off");
				((RouteSequencerBlockEntity) helper.getBlockEntity(sequencer)).setProgram(List.of(step[0]), StartMode.ALWAYS);
			})
			.thenIdle(60)
			.thenExecute(() -> {
				route.assertPlaced(0);
				helper.setBlock(signal, Blocks.AIR);
			})
			.thenWaitUntil(() -> route.assertPlaced(1))
			.thenSucceed();
	}

	/** A button that rides along kept its distance to a stop, so after one trip it pointed at nothing. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1500)
	static void buttonOnTheBuildStillWorksAfterATrip(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B, C).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		module(helper, FreeformControls.STOP_MODULE, C, Direction.SOUTH);
		// It takes the nearest stop. So far that is the far end.
		BlockPos top = route.pivot(0)
			.above(2);
		button(helper, top.above(), CallButtonMode.NEXT_STOP);
		helper.glue(top, top.above());
		helper.startSequence()
			.thenIdle(10)
			.thenExecute(() -> module(helper, FreeformControls.STOP_MODULE, A, Direction.SOUTH))
			.thenIdle(30)
			.thenExecute(() -> route.handle()
				.call(2))
			.thenWaitUntil(() -> route.assertPlaced(2))
			.thenIdle(10)
			.thenExecute(() -> {
				BlockPos aboard = route.pivot(2)
					.above(3);
				helper.assertBlockPresent(FreeformControls.CALL_BUTTON.get(), aboard);
				helper.useBlock(aboard);
			})
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenSucceed();
	}

	/**
	 * Without its drive a resting build becomes blocks, and the modules still see it. When someone takes it away, no route
	 * is left to tell them, and they stayed on.
	 */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 900)
	static void modulesGoOffWithoutADrive(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B).build(RunMode.ON_CALL, PlaceMode.NEVER)
			.start();
		BlockPos stop = module(helper, FreeformControls.STOP_MODULE, B, Direction.SOUTH);
		BlockPos signal = module(helper, FreeformControls.SIGNAL_MODULE, B, Direction.NORTH);
		BlockPos lamp = signal.north();
		helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> {
				helper.assertBlockProperty(stop, StopModuleBlock.ACTIVE, true);
				helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, true);
			})
			.thenExecute(() -> helper.destroyBlock(A))
			.thenWaitUntil(() -> route.assertPlaced(1))
			.thenIdle(50)
			.thenExecute(() -> {
				helper.assertBlockProperty(stop, StopModuleBlock.ACTIVE, true);
				helper.destroyBlock(route.pivot(1));
			})
			.thenWaitUntil(() -> {
				helper.assertBlockProperty(stop, StopModuleBlock.ACTIVE, false);
				helper.assertBlockProperty(signal, RouteModuleBlock.POWERED, false);
				helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
			})
			.thenSucceed();
	}

	/** "Go to 1, repeat" while the build stands at 1 told every player about a new step on every tick. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 400)
	static void sequencerWithNothingToDoStaysQuiet(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		module(helper, FreeformControls.STOP_MODULE, A, Direction.SOUTH);
		module(helper, FreeformControls.STOP_MODULE, B, Direction.SOUTH);
		BlockPos at = sequencer(helper);
		boolean[] watching = new boolean[1];
		int[] seen = { 0, 0 };
		helper.onEachTick(() -> {
			int step = ((RouteSequencerBlockEntity) helper.getBlockEntity(at)).getCurrentStep();
			if (watching[0] && step != seen[0])
				seen[1]++;
			seen[0] = step;
		});
		helper.startSequence()
			.thenIdle(40)
			.thenExecute(() -> {
				List<RouteStop> stops = route.handle()
					.stops();
				((RouteSequencerBlockEntity) helper.getBlockEntity(at)).setProgram(
					List.of(SequenceStep.goTo(stops.get(0), stops, helper.absolutePos(at)), SequenceStep.of(StepType.REPEAT)
						.withValue(0)),
					StartMode.ALWAYS);
			})
			.thenIdle(20)
			.thenExecute(() -> watching[0] = true)
			.thenIdle(60)
			.thenExecute(() -> {
				helper.assertTrue(seen[0] > 0, "The program doesn't run");
				helper.assertValueEqual(seen[1], 0, "changes of the step");
			})
			.thenSucceed();
	}

	/** A mirrored copy of a route has to turn its build the other way, or it ends up looking the wrong way. */
	@GameTest(template = "empty_48x32x48", timeoutTicks = 1500)
	static void mirroredRouteTurnsTheOtherWay(FreeformTestHelper helper) {
		TestRoute original = new TestRoute(helper, 64, A, C).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE);
		original.area = box(helper, new BlockPos(0, 1, 0), new BlockPos(20, 20, 20));
		module(helper, FreeformControls.TURN_MODULE, C, Direction.DOWN);

		// Mirrored north to south: z counts the other way.
		BlockPos corner = new BlockPos(1, 2, 4);
		BlockPos to = new BlockPos(1, 2, 32);
		BlockPos start = to.offset(A.getX() - corner.getX(), A.getY() - corner.getY(), corner.getZ() - A.getZ());
		TestRoute mirrored = new TestRoute(helper, 64, start, start.east(9));
		mirrored.area = box(helper, new BlockPos(0, 1, 22), new BlockPos(20, 20, 38));
		helper.startSequence()
			.thenIdle(10)
			.thenExecute(() -> {
				copy(helper, corner, new BlockPos(14, 8, 7), to, Mirror.LEFT_RIGHT);
				BlockPos casing = mirrored.pivot(0)
					.above();
				helper.glue(casing.below(), casing.above());
				helper.glue(casing, casing.south());
				helper.glue(casing, casing.east());
				original.start();
				mirrored.start();
			})
			.thenIdle(40)
			.thenExecute(() -> {
				helper.assertTrue(original.handle()
					.call(1), "The first route doesn't take the call");
				helper.assertTrue(mirrored.handle()
					.call(1), "The mirrored route doesn't take the call");
			})
			// clockwise seen from below
			.thenWaitUntil(() -> original.assertPlaced(1, pos -> new BlockPos(pos.getZ(), pos.getY(), -pos.getX())))
			.thenWaitUntil(() -> mirrored.assertPlaced(1, pos -> new BlockPos(pos.getZ(), pos.getY(), pos.getX())))
			.thenSucceed();
	}

	/** Names in saved data can be longer than the screen allows, for example from an edited schematic. */
	@GameTest(template = "floor_16x16x16")
	static void savedStopNamesAreCleaned(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE);
		StopModuleBlockEntity stop =
			(StopModuleBlockEntity) helper.getBlockEntity(module(helper, FreeformControls.STOP_MODULE, A, Direction.SOUTH));
		HolderLookup.Provider registries = helper.getLevel()
			.registryAccess();
		CompoundTag saved = stop.saveWithoutMetadata(registries);
		saved.putString("StopName", "\u00a7k\n" + "x".repeat(5000));
		stop.loadWithComponents(saved, registries);
		String name = stop.getName();
		helper.assertTrue(name.length() == StopModuleBlockEntity.MAX_NAME_LENGTH && !name.contains("\u00a7")
			&& !name.contains("\n"), "The name is " + name.length() + " long: " + name);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> helper.assertValueEqual(route.handle()
				.stops()
				.getFirst()
				.name(), name, "name on the route"))
			.thenSucceed();
	}

	/** In the other modes a call would wait for ever. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 400)
	static void buttonRefusesWhileTheBuildGoesItsOwnWay(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B).build(RunMode.CONTINUOUS, PlaceMode.NEVER)
			.start();
		helper.setBlock(B.offset(0, 0, 4), Blocks.STONE);
		BlockPos button = button(helper, B.offset(0, 1, 4), CallButtonMode.CALL_HERE);
		helper.startSequence()
			.thenIdle(40)
			.thenExecute(() -> {
				helper.useBlock(button);
				helper.assertValueEqual(route.handle()
					.pendingCalls(), List.of(), "calls");
				helper.assertBlockProperty(button, CallButtonBlock.LIT, false);
			})
			.thenSucceed();
	}

	/** Its waypoint is gone: the next press takes the nearest one that is left. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1500)
	static void buttonFindsAnotherPoint(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B, C).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		helper.setBlock(B.offset(0, 0, 4), Blocks.STONE);
		BlockPos button = button(helper, B.offset(0, 1, 4), CallButtonMode.CALL_HERE);
		helper.startSequence()
			.thenIdle(30)
			.thenExecute(() -> helper.destroyBlock(B))
			.thenIdle(40)
			.thenExecute(() -> {
				helper.useBlock(button);
				helper.assertBlockProperty(button, CallButtonBlock.LIT, true);
			})
			.thenWaitUntil(() -> route.assertPlaced(2))
			.thenWaitUntil(() -> helper.assertBlockProperty(button, CallButtonBlock.LIT, false))
			.thenSucceed();
	}

	/** A lever on the waypoint itself is not meant for the modules around it. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 400)
	static void leverOnTheWaypointLeavesItsModulesOn(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, B).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
		helper.setBlock(B.north(), Blocks.LEVER.defaultBlockState()
			.setValue(LeverBlock.FACE, AttachFace.WALL)
			.setValue(LeverBlock.FACING, Direction.NORTH)
			.setValue(LeverBlock.POWERED, true));
		BlockPos stop = module(helper, FreeformControls.STOP_MODULE, B, Direction.SOUTH);
		helper.getLevel()
			.updateNeighborsAt(helper.absolutePos(B), Blocks.LEVER);
		helper.startSequence()
			.thenIdle(40)
			.thenExecute(() -> {
				helper.assertBlockProperty(stop, RouteModuleBlock.POWERED, false);
				helper.assertValueEqual(route.handle()
					.stops()
					.size(), 1, "stops");
			})
			.thenSucceed();
	}

	/** The same leg at the same speed: at once at full speed, then with five seconds to get there. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1500)
	static void smoothnessChangesTheRide(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 64, A, C).build(RunMode.ON_CALL, PlaceMode.NEVER)
			.start();
		SpeedScrollBehaviour speed = (SpeedScrollBehaviour) helper.create
			.getBehavior(module(helper, FreeformControls.SPEED_MODULE, A, Direction.SOUTH), ScrollValueBehaviour.TYPE);
		Player player = helper.makeMockPlayer(GameType.CREATIVE);
		long[] ticks = new long[2];
		helper.startSequence()
			.thenExecute(() -> {
				speed.setValueSettings(player, new ValueSettings(0, 10), false);
				speed.setValueSettings(player, new ValueSettings(1, 0), false);
			})
			.thenIdle(40)
			.thenExecute(() -> {
				ticks[0] = helper.getTick();
				route.handle()
					.call(1);
			})
			.thenWaitUntil(() -> route.assertAt(1))
			.thenExecute(() -> {
				ticks[0] = helper.getTick() - ticks[0];
				speed.setValueSettings(player, new ValueSettings(1, 20), false);
			})
			.thenIdle(40)
			// Back on the same leg.
			.thenExecute(() -> {
				ticks[1] = helper.getTick();
				route.handle()
					.call(0);
			})
			.thenWaitUntil(() -> route.assertAt(0))
			.thenExecute(() -> {
				ticks[1] = helper.getTick() - ticks[1];
				// 9 blocks at 1/8 block per tick are 72 ticks. With 100 ticks to full speed it never gets there: 170.
				helper.assertTrue(ticks[0] > 65 && ticks[0] < 95, "hard: " + ticks[0] + " ticks");
				helper.assertTrue(ticks[1] > 140 && ticks[1] < 220, "soft: " + ticks[1] + " ticks");
			})
			.thenSucceed();
	}

	/** The clipboard's own way keeps one row, and this box has two that both count. */
	@GameTest(template = "floor_16x16x16")
	static void clipboardCopiesSpeedAndSmoothness(FreeformTestHelper helper) {
		new TestRoute(helper, 64, A, B).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE);
		SpeedScrollBehaviour from = (SpeedScrollBehaviour) helper.create
			.getBehavior(module(helper, FreeformControls.SPEED_MODULE, A, Direction.SOUTH), ScrollValueBehaviour.TYPE);
		SpeedScrollBehaviour to = (SpeedScrollBehaviour) helper.create
			.getBehavior(module(helper, FreeformControls.SPEED_MODULE, B, Direction.SOUTH), ScrollValueBehaviour.TYPE);
		Player player = helper.makeMockPlayer(GameType.CREATIVE);
		from.setValueSettings(player, new ValueSettings(0, 25), false);
		from.setValueSettings(player, new ValueSettings(1, 8), false);
		HolderLookup.Provider registries = helper.getLevel()
			.registryAccess();
		CompoundTag copied = new CompoundTag();
		helper.assertTrue(from.writeToClipboard(registries, copied, Direction.SOUTH), "It can't be copied");
		helper.assertTrue(to.readFromClipboard(registries, copied, player, Direction.SOUTH, false), "It can't be pasted");
		helper.assertValueEqual(to.getValue(), 25, "speed");
		helper.assertValueEqual(to.smoothTicks(), 40, "ticks to full speed");
		helper.succeed();
	}
}
