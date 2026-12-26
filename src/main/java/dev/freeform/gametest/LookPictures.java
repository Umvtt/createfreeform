package dev.freeform.gametest;

import java.util.List;
import java.util.function.Consumer;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;

import dev.freeform.Freeform;
import dev.freeform.client.controls.RouteSequencerScreen;
import dev.freeform.client.controls.StopNameScreen;
import dev.freeform.client.controls.StopPanelScreen;
import dev.freeform.content.controls.FreeformControls;
import dev.freeform.content.controls.button.CallButtonBlock;
import dev.freeform.content.controls.panel.StopPanelBlockEntity;
import dev.freeform.content.controls.sequencer.RouteSequencerBlock;
import dev.freeform.content.controls.sequencer.RouteSequencerBlockEntity;
import dev.freeform.content.controls.sequencer.SequenceStep;
import dev.freeform.content.controls.sequencer.StartMode;
import dev.freeform.content.controls.sequencer.StepType;
import dev.freeform.content.module.RouteModuleBlock;
import dev.freeform.content.module.StopModuleBlock;
import dev.freeform.content.module.StopModuleBlockEntity;
import dev.freeform.content.waypoint.LinkedNode;
import dev.freeform.registry.FreeformBlocks;
import net.createmod.catnip.gui.ScreenOpener;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Close pictures of every block, item and screen in the real game. Runs only with FREEFORM_LOOKS=1 (looks.yml). */
@EventBusSubscriber(modid = FreeformGameTests.NAMESPACE, value = Dist.CLIENT)
final class LookPictures {
	private static final boolean WANTED = "1".equals(System.getenv("FREEFORM_LOOKS"));
	private static final int GROUND = -60;
	private static final int WAIT = 60;
	private static final long NOON = 6000, NIGHT = 18000;

	/** @param work runs on the player's side when the camera has arrived */
	private record Shot(String name, Vec3 eye, Vec3 target, long time, Consumer<Minecraft> work) {}

	private static final Consumer<Minecraft> NOTHING = mc -> {};

	private static final List<Shot> SHOTS = List.of(
		shot("movers", 6, 3.8, -6.5, 5, .5, .5, NOON),
		shot("drive", 2.6, 2.2, -2.6, .5, .6, .5, NOON),
		shot("movers-below", 9, .3, -3.5, 5.5, 2, .5, NOON),
		shot("modules", 48, 3.4, -4.5, 48, .6, .5, NOON),
		new Shot("modules-lit", at(48, 3.4, -4.5), at(48, .6, .5), NIGHT, LookPictures::light),
		shot("attached", 97, 5, -5, 99.5, 2.4, .5, NOON),
		shot("attached-below", 104.5, .4, -5.5, 100.5, 2.6, .5, NOON),
		shot("controls", 144.5, 2.8, -7, 144.5, 1.2, .5, NOON),
		shot("controls-side", 139, 3.5, -5.5, 144.5, 1, .5, NOON),
		new Shot("controls-lit", at(145, 2.5, -5.5), at(145, 1.4, .5), NIGHT, LookPictures::light),
		shot("route", 196, 8, -11, 204, 2.6, 3, NOON),
		shot("ride-1", 196.5, 5.6, -5.5, 203.8, 3, 2.5, NOON),
		shot("ride-2", 196.5, 5.6, -5.5, 203.8, 3, 2.5, NOON),
		shot("ride-3", 212, 7.5, -4, 206, 3.6, 3, NOON),
		shot("ride-4", 212, 7.5, -4, 206, 3.6, 3, NOON),
		shot("ride-5", 196.5, 5.6, -5.5, 203.8, 3, 2.5, NOON),
		shot("ride-6", 196.5, 5.6, -5.5, 203.8, 3, 2.5, NOON),
		shot("ride-7", 196.5, 5.6, -5.5, 203.8, 3, 2.5, NOON),
		shot("ride-8", 196.5, 5.6, -5.5, 203.8, 3, 2.5, NOON),
		shot("lift", 293, 6, -10, 300, 5, -1, NOON),
		shot("lift-later", 293, 6, -10, 300, 5, -1, NOON),
		shot("lift-close", 297, 3.4, -3, 300, 2.5, 0, NOON),
		shot("route-close", 197, 5.2, -4, 201, 2, .5, NOON),
		shot("route-night", 196, 8, -11, 204, 2.6, 3, NIGHT),
		new Shot("items", at(200, 12, -9), at(204, 3, 3), NOON, mc -> mc.setScreen(new InventoryScreen(mc.player))),
		new Shot("hand", at(200, 1.62, -9), at(204, 1.5, 3), NOON, mc -> mc.options.hideGui = false),
		new Shot("screen-sequencer", at(200, 12, -9), at(204, 3, 3), NOON, mc -> {
			if (mc.level.getBlockEntity(block(200, 1, -1)) instanceof RouteSequencerBlockEntity be)
				ScreenOpener.open(new RouteSequencerScreen(be));
		}),
		new Shot("screen-stop", at(200, 12, -9), at(204, 3, 3), NOON, mc -> {
			if (mc.level.getBlockEntity(block(199, 1, 0)) instanceof StopModuleBlockEntity be)
				ScreenOpener.open(new StopNameScreen(be));
		}),
		new Shot("screen-panel", at(200, 5, -9), at(204, 3, 3), NOON, mc -> {
			if (mc.level.getBlockEntity(block(202, 0, -2)) instanceof StopPanelBlockEntity be)
				StopPanelScreen.open(be.getSelection(), -1, be.getBlockPos());
		}));

	private static int stage;
	private static int ticks;
	private static int shot;

	private LookPictures() {}

	private static Vec3 at(double x, double y, double z) {
		return new Vec3(x, GROUND + y, z);
	}

	private static BlockPos block(int x, int y, int z) {
		return new BlockPos(x, GROUND + y, z);
	}

	private static Shot shot(String name, double x, double y, double z, double tx, double ty, double tz, long time) {
		return new Shot(name, at(x, y, z), at(tx, ty, tz), time, NOTHING);
	}

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		if (!WANTED || stage > 2)
			return;
		Minecraft mc = Minecraft.getInstance();
		ticks++;
		if (stage == 0) {
			if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null || ticks < 40)
				return;
			LevelSettings settings = new LevelSettings("freeform-looks", GameType.SPECTATOR, false, Difficulty.PEACEFUL, true,
				new GameRules(), WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows()
				.createFreshLevel("freeform-looks", settings, new WorldOptions(1, false, false),
					registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
						.getHolderOrThrow(WorldPresets.FLAT)
						.value()
						.createWorldDimensions(),
					mc.screen);
			next();
		} else if (stage == 1) {
			if (mc.level == null || mc.player == null || mc.screen != null || ticks < 60)
				return;
			mc.options.hideGui = true;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov()
				.set(40);
			onServer(mc, (level, player) -> level.getGameRules()
				.getRule(GameRules.RULE_DAYLIGHT)
				.set(false, level.getServer()));
			next();
		} else
			takePictures(mc);
	}

	private static void next() {
		stage++;
		ticks = 0;
	}

	private static void takePictures(Minecraft mc) {
		Shot now = SHOTS.get(shot);
		if (ticks == 1) {
			mc.setScreen(null);
			mc.options.hideGui = true;
			onServer(mc, (level, player) -> aim(level, player, now));
		}
		// The land has to be there before blocks are put on it.
		if (ticks == 20)
			onServer(mc, (level, player) -> place(level, player, now.name()));
		if (ticks == WAIT)
			now.work()
				.accept(mc);
		if (ticks < WAIT + 30)
			return;
		Screenshot.grab(mc.gameDirectory, "%02d-%s.png".formatted(shot + 1, now.name()), mc.getMainRenderTarget(),
			message -> {});
		ticks = 0;
		if (++shot == SHOTS.size()) {
			next();
			mc.stop();
		}
	}

	private static void aim(ServerLevel level, ServerPlayer player, Shot shot) {
		boolean spectator = !shot.name()
			.equals("items")
			&& !shot.name()
				.equals("hand");
		player.setGameMode(spectator ? GameType.SPECTATOR : GameType.SURVIVAL);
		Vec3 look = shot.target()
			.subtract(shot.eye());
		float yaw = (float) Math.toDegrees(Mth.atan2(-look.x, look.z));
		float pitch = (float) Math.toDegrees(-Mth.atan2(look.y, look.horizontalDistance()));
		player.teleportTo(level, shot.eye().x, shot.eye().y - 1.62, shot.eye().z, yaw, pitch);
		level.setDayTime(shot.time());
	}

	private interface ServerWork {
		void run(ServerLevel level, ServerPlayer player);
	}

	private static void onServer(Minecraft mc, ServerWork work) {
		mc.getSingleplayerServer()
			.execute(() -> {
				ServerPlayer player = mc.getSingleplayerServer()
					.getPlayerList()
					.getPlayers()
					.get(0);
				try {
					work.run(player.serverLevel(), player);
				} catch (RuntimeException e) {
					Freeform.LOGGER.error("Looks", e);
				}
			});
	}

	private static void place(ServerLevel level, ServerPlayer player, String scene) {
		switch (scene) {
			case "movers" -> movers(level);
			case "modules" -> modules(level);
			case "attached" -> attached(level);
			case "controls" -> controls(level);
			case "route" -> route(level, player);
			case "lift" -> lift(level);
			case "items" -> {
				for (var entry : Freeform.REGISTRATE.getAll(Registries.ITEM))
					player.getInventory()
						.add(new ItemStack(entry.get()));
				player.getInventory()
					.add(AllBlocks.GEARBOX.asStack());
				player.getInventory()
					.add(AllBlocks.SEQUENCED_GEARSHIFT.asStack());
				player.getInventory()
					.add(AllBlocks.MECHANICAL_BEARING.asStack());
				// under the mouse, to see its text
				player.getInventory()
					.setItem(13, FreeformBlocks.ROUTE_DRIVE.asStack());
			}
			case "hand" -> {
				player.setItemInHand(InteractionHand.MAIN_HAND, FreeformBlocks.WAYPOINT.asStack());
				player.setItemInHand(InteractionHand.OFF_HAND, FreeformControls.CALL_BUTTON.asStack());
			}
			default -> {}
		}
	}

	private static void set(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlockAndUpdate(pos, state);
	}

	private static void movers(ServerLevel level) {
		List<BlockState> row = List.of(FreeformBlocks.ROUTE_DRIVE.getDefaultState()
			.setValue(BlockStateProperties.FACING, Direction.UP), AllBlocks.GEARBOX.getDefaultState(),
			FreeformBlocks.WAYPOINT.getDefaultState(), AllBlocks.MECHANICAL_BEARING.getDefaultState()
				.setValue(BlockStateProperties.FACING, Direction.UP),
			FreeformBlocks.CARRIAGE.getDefaultState(), AllBlocks.PORTABLE_STORAGE_INTERFACE.getDefaultState());
		for (int i = 0; i < row.size(); i++)
			set(level, block(i * 2, 0, 0), row.get(i));
	}

	private static void modules(ServerLevel level) {
		List<BlockState> row = List.of(FreeformControls.TURN_MODULE.getDefaultState(),
			FreeformControls.WAIT_MODULE.getDefaultState(), FreeformControls.SPEED_MODULE.getDefaultState(),
			FreeformControls.CURVE_MODULE.getDefaultState(), FreeformControls.STOP_MODULE.getDefaultState()
				.setValue(StopModuleBlock.ACTIVE, true),
			FreeformControls.SIGNAL_MODULE.getDefaultState()
				.setValue(RouteModuleBlock.POWERED, true));
		for (int i = 0; i < row.size(); i++)
			set(level, block(45 + i, 0, 0), row.get(i)
				.setValue(RouteModuleBlock.FACING, Direction.UP));
		set(level, block(45, 0, 2), AllBlocks.ROTATION_SPEED_CONTROLLER.getDefaultState());
		set(level, block(47, 0, 2), AllBlocks.THRESHOLD_SWITCH.getDefaultState());
		set(level, block(49, 0, 2), AllBlocks.SEQUENCED_GEARSHIFT.getDefaultState());
	}

	private static void attached(ServerLevel level) {
		List<BlockState> first = List.of(FreeformControls.TURN_MODULE.getDefaultState(),
			FreeformControls.SPEED_MODULE.getDefaultState(), FreeformControls.WAIT_MODULE.getDefaultState(),
			FreeformControls.CURVE_MODULE.getDefaultState(), FreeformControls.SIGNAL_MODULE.getDefaultState());
		Direction[] sides = { Direction.DOWN, Direction.NORTH, Direction.WEST, Direction.EAST, Direction.SOUTH };
		for (int n = 0; n < 2; n++) {
			BlockPos node = block(98 + n * 4, 2, 0);
			set(level, node, FreeformBlocks.WAYPOINT.getDefaultState());
			for (int i = 0; i < sides.length; i++)
				set(level, node.relative(sides[i]), first.get((i + n * 2) % first.size())
					.setValue(RouteModuleBlock.FACING, sides[i]));
		}
	}

	private static void controls(ServerLevel level) {
		for (int x = 141; x < 149; x++)
			for (int y = 0; y < 3; y++)
				set(level, block(x, y, 1), AllBlocks.ANDESITE_CASING.getDefaultState());
		BlockState button = FreeformControls.CALL_BUTTON.getDefaultState()
			.setValue(CallButtonBlock.FACE, AttachFace.WALL)
			.setValue(CallButtonBlock.FACING, Direction.NORTH);
		set(level, block(142, 2, 0), button);
		set(level, block(144, 2, 0), button.setValue(CallButtonBlock.LIT, true));
		set(level, block(146, 2, 0), button.setValue(CallButtonBlock.POWERED, true));
		set(level, block(142, 0, 0), FreeformControls.STOP_PANEL.getDefaultState());
		set(level, block(143, 0, 0), AllBlocks.CONTRAPTION_CONTROLS.getDefaultState());
		set(level, block(145, 0, 0), FreeformControls.ROUTE_SEQUENCER.getDefaultState()
			.setValue(RouteSequencerBlock.FACING, Direction.NORTH));
		set(level, block(146, 0, 0), AllBlocks.SEQUENCED_GEARSHIFT.getDefaultState());
		set(level, block(147, 0, 0), FreeformControls.ROUTE_SEQUENCER.getDefaultState()
			.setValue(RouteSequencerBlock.FACING, Direction.NORTH)
			.setValue(RouteSequencerBlock.POWERED, true));
	}

	/** A drive, a corner with a curve, a slope and a stop at the end, with a small platform on its way. */
	private static void route(ServerLevel level, ServerPlayer player) {
		BlockPos drive = block(200, 1, 0), corner = block(207, 1, 0), end = block(207, 4, 8);
		set(level, drive, FreeformBlocks.ROUTE_DRIVE.getDefaultState()
			.setValue(BlockStateProperties.FACING, Direction.UP));
		set(level, corner, FreeformBlocks.WAYPOINT.getDefaultState());
		set(level, end, FreeformBlocks.WAYPOINT.getDefaultState());
		LinkedNode.link(level, drive, corner);
		LinkedNode.link(level, corner, end);
		module(level, corner, Direction.EAST, FreeformControls.CURVE_MODULE.getDefaultState());
		module(level, end, Direction.SOUTH, FreeformControls.STOP_MODULE.getDefaultState());
		module(level, end, Direction.EAST, FreeformControls.WAIT_MODULE.getDefaultState());
		module(level, drive, Direction.WEST, FreeformControls.STOP_MODULE.getDefaultState());
		module(level, end, Direction.WEST, FreeformControls.TURN_MODULE.getDefaultState());
		BlockEntityBehaviour.get(level, end.west(), ScrollValueBehaviour.TYPE)
			.setValueSettings(player, new ValueSettings(1, 25), false);
		for (int y = 0; y < 4; y++)
			set(level, end.atY(GROUND + y), AllBlocks.METAL_GIRDER.getDefaultState());
		set(level, corner.below(), AllBlocks.METAL_GIRDER.getDefaultState());
		name(level, drive.west(), "Top");
		name(level, end.south(), "Reactor");
		BlockPos sequencer = drive.north();
		set(level, sequencer, FreeformControls.ROUTE_SEQUENCER.getDefaultState()
			.setValue(RouteSequencerBlock.FACING, Direction.NORTH));
		BlockPos carriage = drive.above();
		set(level, carriage, FreeformBlocks.CARRIAGE.getDefaultState());
		for (BlockPos pos : BlockPos.betweenClosed(carriage.offset(-1, 1, -1), carriage.offset(1, 1, 1)))
			set(level, pos.immutable(), AllBlocks.ANDESITE_CASING.getDefaultState());
		set(level, carriage.offset(-1, 2, -1), FreeformControls.STOP_PANEL.getDefaultState());
		set(level, carriage.offset(1, 2, 1), AllBlocks.BRASS_CASING.getDefaultState());
		level.addFreshEntity(new SuperGlueEntity(level,
			SuperGlueEntity.span(carriage.offset(-1, 1, -1), carriage.offset(1, 2, 1))));
		set(level, block(202, 0, -2), FreeformControls.STOP_PANEL.getDefaultState());
		set(level, drive.below(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
			.setValue(CreativeMotorBlock.FACING, Direction.UP));
		if (BlockEntityBehaviour.get(level, drive.below(), ScrollValueBehaviour.TYPE) != null)
			BlockEntityBehaviour.get(level, drive.below(), ScrollValueBehaviour.TYPE)
				.setValue(32);
		if (level.getBlockEntity(sequencer) instanceof RouteSequencerBlockEntity be)
			be.setProgram(List.of(new SequenceStep(StepType.GO_TO, 0, "Reactor", end.subtract(sequencer)),
				new SequenceStep(StepType.WAIT, 20, "", null), new SequenceStep(StepType.GO_TO, 0, "Top", drive.subtract(sequencer)),
				new SequenceStep(StepType.WAIT, 20, "", null), SequenceStep.of(StepType.REPEAT)), StartMode.ALWAYS);
	}

	/** Straight up: the drive and the waypoint face north, so the rail passes beside the carriage. */
	private static void lift(ServerLevel level) {
		BlockPos drive = block(300, 2, 0), top = block(300, 9, 0);
		BlockState north = FreeformBlocks.ROUTE_DRIVE.getDefaultState()
			.setValue(BlockStateProperties.FACING, Direction.NORTH);
		set(level, drive, north);
		set(level, top, FreeformBlocks.WAYPOINT.getDefaultState()
			.setValue(BlockStateProperties.FACING, Direction.NORTH));
		LinkedNode.link(level, drive, top);
		module(level, top, Direction.WEST, FreeformControls.SPEED_MODULE.getDefaultState());
		module(level, top, Direction.EAST, FreeformControls.SIGNAL_MODULE.getDefaultState());
		BlockPos carriage = drive.north();
		set(level, carriage, FreeformBlocks.CARRIAGE.getDefaultState()
			.setValue(BlockStateProperties.FACING, Direction.NORTH));
		for (BlockPos pos : BlockPos.betweenClosed(carriage.offset(-1, 0, -3), carriage.offset(1, 0, -1)))
			set(level, pos.immutable(), AllBlocks.ANDESITE_CASING.getDefaultState());
		set(level, carriage.offset(1, 1, -1), FreeformControls.STOP_PANEL.getDefaultState());
		level.addFreshEntity(new SuperGlueEntity(level,
			SuperGlueEntity.span(carriage.offset(-1, 0, -3), carriage.offset(1, 1, -1))));
		set(level, drive.south(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
			.setValue(CreativeMotorBlock.FACING, Direction.NORTH));
		BlockEntityBehaviour.get(level, drive.south(), ScrollValueBehaviour.TYPE)
			.setValue(32);
	}

	/** Lights everything up on the player's side only, because the blocks would put themselves out again. */
	private static void light(Minecraft mc) {
		for (BlockPos pos : BlockPos.betweenClosed(mc.player.blockPosition()
			.offset(-9, -4, -2),
			mc.player.blockPosition()
				.offset(9, 3, 9))) {
			BlockState state = mc.level.getBlockState(pos);
			BlockState lit = state;
			if (state.getBlock() instanceof StopModuleBlock)
				lit = state.setValue(StopModuleBlock.ACTIVE, true);
			else if (state.getBlock() instanceof CallButtonBlock)
				lit = state.setValue(CallButtonBlock.LIT, true);
			else if (state.is(FreeformControls.SIGNAL_MODULE.get()) || state.is(FreeformControls.ROUTE_SEQUENCER.get()))
				lit = state.setValue(BlockStateProperties.POWERED, true);
			if (lit != state)
				mc.level.setBlock(pos.immutable(), lit, 3);
		}
	}

	private static void module(ServerLevel level, BlockPos node, Direction side, BlockState state) {
		set(level, node.relative(side), state.setValue(RouteModuleBlock.FACING, side));
	}

	private static void name(ServerLevel level, BlockPos pos, String name) {
		if (level.getBlockEntity(pos) instanceof StopModuleBlockEntity be)
			be.setName(name);
	}
}
