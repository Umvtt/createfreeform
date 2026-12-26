package dev.freeform.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;

import dev.freeform.Freeform;
import dev.freeform.api.RouteHandle;
import dev.freeform.api.RoutePhase;
import dev.freeform.api.RunMode;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.controls.FreeformControls;
import dev.freeform.content.drive.PlaceMode;
import dev.freeform.content.drive.RouteDriveBlock;
import dev.freeform.content.drive.SecondScrollOption;
import dev.freeform.content.module.RouteModuleBlock;
import dev.freeform.content.waypoint.LinkedNode;
import dev.freeform.registry.FreeformBlocks;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Starts the real game with a real player, who stands on moving builds. Create moves a standing player in that player's
 * own game, so the test server can't see it. Runs only with FREEFORM_CLIENT_TEST=rides (client.yml); pictures go to the
 * screenshots folder.
 */
@EventBusSubscriber(modid = FreeformGameTests.NAMESPACE, value = Dist.CLIENT)
final class ClientTests {
	private static final boolean WANTED = "rides".equals(System.getenv("FREEFORM_CLIENT_TEST"));
	private static final int GROUND = -60;
	/** Where the player stands, from the corner of the carriage's block. */
	private static final Vec3 SPOT = new Vec3(-1, 2, 1.5);
	private static final int TIMEOUT = 1200;

	/**
	 * @param turnSide side of the last waypoint for the turn module, null for none
	 * @param row      row of the module's box: 0 on the way, 2 on the spot
	 */
	private record Ride(String name, int rpm, BlockPos from, BlockPos to, @Nullable Direction turnSide, int row,
		int degrees) {}

	private static final List<Ride> RIDES = List.of(
		new Ride("sideways", 64, at(0, 3, 0), at(20, 3, 0), null, 0, 0),
		new Ride("sidewaysFast", 256, at(0, 3, 20), at(30, 3, 20), null, 0, 0),
		new Ride("up", 64, at(0, 3, 40), at(1, 18, 40), null, 0, 0),
		new Ride("upFast", 256, at(0, 3, 60), at(1, 33, 60), null, 0, 0),
		new Ride("down", 64, at(0, 18, 80), at(1, 3, 80), null, 0, 0),
		new Ride("downFast", 256, at(0, 33, 100), at(1, 3, 100), null, 0, 0),
		new Ride("slantWithQuarterTurn", 64, at(0, 3, 120), at(16, 12, 130), Direction.DOWN, 0, 90),
		new Ride("halfTurnOnTheSpot", 64, at(0, 3, 140), at(4, 3, 140), Direction.DOWN, 2, 180),
		new Ride("tilted15", 64, at(0, 4, 160), at(16, 4, 160), Direction.EAST, 0, 15));

	private enum Step {
		TITLE, LOADING, PLACE, RIDE, CHECK, SHOW, DONE
	}

	private static Step step = Step.TITLE;
	private static int ticks;
	private static int ride;
	private static volatile String problem;
	private static double worst;
	private static Vec3 stoodAt;

	private ClientTests() {}

	private static BlockPos at(int x, int y, int z) {
		return new BlockPos(x, GROUND + y, z);
	}

	private static void go(Step next) {
		step = next;
		ticks = 0;
	}

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		if (!WANTED || step == Step.DONE)
			return;
		Minecraft mc = Minecraft.getInstance();
		ticks++;
		try {
			tick(mc);
		} catch (RuntimeException e) {
			Freeform.LOGGER.error("Client test", e);
			problem = e.toString();
		}
		if (problem == null && ticks > TIMEOUT)
			problem = "nothing happened for " + TIMEOUT + " ticks in step " + step + ", " + describe(mc);
		if (problem != null)
			finishRide(mc);
	}

	private static void tick(Minecraft mc) {
		switch (step) {
			case TITLE -> {
				if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null || ticks < 40)
					return;
				TestResultFile.begin(RIDES.size());
				picture(mc, "title");
				openWorld(mc);
				go(Step.LOADING);
			}
			case LOADING -> {
				if (mc.level == null || mc.player == null || mc.screen != null || ticks < 60)
					return;
				mc.options.hideGui = true;
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				go(Step.PLACE);
			}
			case PLACE -> {
				if (ticks == 1)
					onServer(mc, ClientTests::placeRide);
				if (ticks == 40)
					onServer(mc, ClientTests::standOnIt);
				if (ticks > 60 && mc.player.onGround()) {
					stoodAt = mc.player.position()
						.subtract(Vec3.atLowerCornerOf(ride().from()
							.above()));
					onServer(mc, (level, player) -> {
						RouteHandle handle = RouteHandle.ofNode(level, ride().from());
						if (handle == null || !handle.call(1))
							problem = "the call is refused";
					});
					worst = 0;
					go(Step.RIDE);
				}
			}
			case RIDE -> {
				FreeformContraptionEntity build = build(mc);
				if (build == null)
					return;
				worst = Math.max(worst, build.toLocalVector(mc.player.position(), 1)
					.distanceTo(stoodAt));
				if (build.phase() == RoutePhase.MOVING && Math.floorMod(ticks, 25) == 0 && ticks <= 75)
					picture(mc, ride().name() + "-" + ticks / 25);
				if (build.currentNode() == 1 && build.phase() == RoutePhase.RESTING)
					go(Step.CHECK);
			}
			case CHECK -> {
				if (ticks < 20)
					return;
				check(mc);
			}
			case SHOW -> show(mc);
			default -> {}
		}
	}

	private static void check(Minecraft mc) {
		picture(mc, ride().name() + "-end");
		FreeformContraptionEntity build = build(mc);
		if (build == null) {
			problem = "the build is gone";
			return;
		}
		Vec3 local = build.toLocalVector(mc.player.position(), 1);
		TestResultFile.note("%s: the player stood at %s on the build and ended at %s; %.2f blocks away at most".formatted(
			ride().name(), round(stoodAt), round(local), worst));
		int id = build.getId();
		Vec3 shown = build.position();
		if (local.distanceTo(stoodAt) > 1)
			problem = "the player slid from " + round(stoodAt) + " to " + round(local);
		else
			onServer(mc, (level, player) -> {
				var real = level.getEntity(id);
				if (real == null || real.position()
					.distanceTo(shown) > .01)
					TestResultFile.note(ride().name() + ": player's picture and server differ, " + shown + " and "
						+ (real == null ? "nothing" : real.position()));
			});
		finishRide(mc);
	}

	private static void finishRide(Minecraft mc) {
		if (step == Step.TITLE || step == Step.LOADING) {
			TestResultFile.result("start", problem);
			ride = RIDES.size();
		} else if (step == Step.SHOW) {
			Freeform.LOGGER.warn("Client test, pictures: {}", problem);
		} else {
			if (problem != null)
				picture(mc, ride().name() + "-failed");
			TestResultFile.result("ClientTests." + ride().name(), problem);
			ride++;
		}
		problem = null;
		if (ride < RIDES.size())
			go(Step.PLACE);
		else if (step == Step.TITLE || step == Step.LOADING || step == Step.SHOW)
			end(mc);
		else
			go(Step.SHOW);
	}

	private static void end(Minecraft mc) {
		TestResultFile.end();
		go(Step.DONE);
		mc.stop();
	}

	/** Every block of ours in a row, with some of Create's behind them. No check, only pictures. */
	private static void show(Minecraft mc) {
		int shot = ticks / 40;
		if (ticks == 1) {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			onServer(mc, ClientTests::placeShow);
		}
		if (shot >= 1 && shot <= 4 && ticks % 40 == 0)
			onServer(mc, (level, player) -> player.teleportTo(level, -200 + (shot - 1) * 7 + 3, GROUND, -203.5, 0, 15));
		if (shot >= 1 && shot <= 4 && ticks % 40 == 30)
			picture(mc, "show-" + shot);
		if (shot > 4)
			end(mc);
	}

	private static void placeShow(ServerLevel level, ServerPlayer player) {
		player.teleportTo(level, -197, GROUND, -203.5, 0, 15);
		int i = 0;
		for (var entry : Freeform.REGISTRATE.getAll(Registries.BLOCK)) {
			BlockPos pos = new BlockPos(-200 + i * 2, GROUND, -200);
			level.setBlockAndUpdate(pos.south(), Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(pos, entry.get()
				.defaultBlockState());
			i++;
		}
		var creates = List.of(AllBlocks.ANDESITE_CASING, AllBlocks.BRASS_CASING, AllBlocks.GEARBOX,
			AllBlocks.MECHANICAL_BEARING, AllBlocks.SEQUENCED_GEARSHIFT, AllBlocks.THRESHOLD_SWITCH);
		for (int k = 0; k < i; k++)
			level.setBlockAndUpdate(new BlockPos(-200 + k * 2, GROUND + 1, -199), creates.get(k % creates.size())
				.getDefaultState());
	}

	/** A new flat world. */
	static void openWorld(Minecraft mc) {
		LevelSettings settings = new LevelSettings("freeform-test", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true,
			new GameRules(), WorldDataConfiguration.DEFAULT);
		mc.createWorldOpenFlows()
			.createFreshLevel("freeform-test", settings, new WorldOptions(1, false, false),
				registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
					.getHolderOrThrow(WorldPresets.FLAT)
					.value()
					.createWorldDimensions(),
				mc.screen);
	}

	private static Ride ride() {
		return RIDES.get(ride);
	}

	@Nullable
	private static FreeformContraptionEntity build(Minecraft mc) {
		AABB area = new AABB(Vec3.atLowerCornerOf(ride().from()), Vec3.atLowerCornerOf(ride().to())).inflate(9);
		List<FreeformContraptionEntity> found = mc.level.getEntitiesOfClass(FreeformContraptionEntity.class, area);
		return found.isEmpty() ? null : found.get(0);
	}

	private static String describe(Minecraft mc) {
		if (mc.level == null || step == Step.TITLE)
			return "screen " + mc.screen;
		FreeformContraptionEntity build = build(mc);
		return "screen " + mc.screen + ", player at " + mc.player.position() + ", "
			+ (build == null ? "no build" : build.phase() + " at " + build.position());
	}

	private static String round(Vec3 vec) {
		return "(%.1f, %.1f, %.1f)".formatted(vec.x, vec.y, vec.z);
	}

	static void picture(Minecraft mc, String name) {
		Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), message -> {});
	}

	// on the server's side

	interface ServerWork {
		void run(ServerLevel level, ServerPlayer player);
	}

	private static void onServer(Minecraft mc, ServerWork work) {
		onServer(mc, work, error -> problem = error);
	}

	static void onServer(Minecraft mc, ServerWork work, Consumer<String> failed) {
		mc.getSingleplayerServer()
			.execute(() -> {
				ServerPlayer player = mc.getSingleplayerServer()
					.getPlayerList()
					.getPlayers()
					.get(0);
				try {
					work.run(player.serverLevel(), player);
				} catch (RuntimeException e) {
					Freeform.LOGGER.error("Client test, server side", e);
					failed.accept(e.toString());
				}
			});
	}

	private static void placeRide(ServerLevel level, ServerPlayer player) {
		Ride ride = ride();
		// Watch from close by, so the land is loaded.
		player.teleportTo(level, ride.from()
			.getX() + .5, ride.from()
				.getY() + 6, ride.from()
					.getZ() - 6,
			0, 30);
		level.setBlockAndUpdate(ride.from()
			.offset(0, 5, -7), Blocks.GLASS.defaultBlockState());
		level.setBlockAndUpdate(ride.from(), FreeformBlocks.ROUTE_DRIVE.getDefaultState()
			.setValue(RouteDriveBlock.FACING, Direction.UP));
		level.setBlockAndUpdate(ride.to(), FreeformBlocks.WAYPOINT.getDefaultState());
		LinkedNode.link(level, ride.from(), ride.to());
		BlockEntityBehaviour.get(level, ride.from(), ScrollValueBehaviour.TYPE)
			.setValue(RunMode.ON_CALL.ordinal());
		BlockEntityBehaviour.get(level, ride.from(), SecondScrollOption.TYPE)
			.setValue(PlaceMode.NEVER.ordinal());
		if (ride.turnSide() != null) {
			BlockPos module = ride.to()
				.relative(ride.turnSide());
			level.setBlockAndUpdate(module, FreeformControls.TURN_MODULE.getDefaultState()
				.setValue(RouteModuleBlock.FACING, ride.turnSide()));
			BlockEntityBehaviour.get(level, module, ScrollValueBehaviour.TYPE)
				.setValueSettings(player, new ValueSettings(ride.row(), ride.degrees()), false);
		}
		BlockPos carriage = ride.from()
			.above();
		level.setBlockAndUpdate(carriage, FreeformBlocks.CARRIAGE.getDefaultState());
		List<BlockPos> floor = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(carriage.offset(-3, 1, -3), carriage.offset(3, 1, 3)))
			floor.add(pos.immutable());
		for (BlockPos pos : floor)
			level.setBlockAndUpdate(pos, AllBlocks.ANDESITE_CASING.getDefaultState());
		level.setBlockAndUpdate(carriage.offset(3, 2, 3), Blocks.BARREL.defaultBlockState());
		level.addFreshEntity(new SuperGlueEntity(level,
			SuperGlueEntity.span(carriage.offset(-3, 1, -3), carriage.offset(3, 2, 3))));
		level.setBlockAndUpdate(ride.from()
			.below(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
				.setValue(CreativeMotorBlock.FACING, Direction.UP));
		BlockEntityBehaviour.get(level, ride.from()
			.below(), ScrollValueBehaviour.TYPE)
			.setValue(ride.rpm());
	}

	private static void standOnIt(ServerLevel level, ServerPlayer player) {
		Vec3 spot = Vec3.atLowerCornerOf(ride().from()
			.above())
			.add(SPOT);
		player.teleportTo(level, spot.x, spot.y + .1, spot.z, -60, 20);
	}
}
