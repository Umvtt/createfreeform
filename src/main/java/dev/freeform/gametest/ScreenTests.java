package dev.freeform.gametest;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;

import dev.freeform.Freeform;
import dev.freeform.api.RouteHandle;
import dev.freeform.api.RunMode;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.controls.FreeformControls;
import dev.freeform.content.controls.button.CallButtonBlock;
import dev.freeform.content.controls.panel.StopPanelBlock;
import dev.freeform.content.controls.sequencer.RouteSequencerBlock;
import dev.freeform.content.drive.PlaceMode;
import dev.freeform.content.drive.RouteDriveBlock;
import dev.freeform.content.drive.SecondScrollOption;
import dev.freeform.content.module.RouteModuleBlock;
import dev.freeform.content.waypoint.LinkedNode;
import dev.freeform.registry.FreeformBlocks;
import dev.freeform.registry.FreeformTabs;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * A whole route with every block on it. The player walks up to things, looks at them through goggles and opens every
 * screen the way people do: with a click. Runs only with FREEFORM_CLIENT_TEST=screens (client.yml).
 */
@EventBusSubscriber(modid = FreeformGameTests.NAMESPACE, value = Dist.CLIENT)
final class ScreenTests {
	private static final boolean WANTED = "screens".equals(System.getenv("FREEFORM_CLIENT_TEST"));

	private static final BlockPos DRIVE = new BlockPos(0, -58, 0);
	private static final BlockPos CORNER = new BlockPos(10, -58, 0);
	private static final BlockPos END = new BlockPos(10, -54, 12);
	private static final BlockPos WALL = new BlockPos(4, -59, -4);
	/** On the build, from the carriage. */
	private static final BlockPos PANEL = new BlockPos(1, 2, 1);
	private static final BlockPos BUTTON = new BlockPos(-1, 2, 1);

	private enum Use {
		NONE, CLICK, SNEAK_CLICK, HOLD
	}

	/**
	 * One thing to do.
	 *
	 * @param stand  where to go first, null to stay
	 * @param aim    what to look at, asked every tick
	 * @param screen simple name of the screen that has to open, null for none
	 * @param before something else to do first
	 */
	private record Act(String name, @Nullable Vec3 stand, Function<Minecraft, Vec3> aim, Use use, @Nullable String screen,
		@Nullable Consumer<Minecraft> before) {}

	private static final List<Act> ACTS = List.of(
		new Act("route", new Vec3(4, -55, -9), mc -> new Vec3(6, -57.5, 3), Use.NONE, null, null),
		new Act("routeFromAbove", new Vec3(-3, -50, -5), mc -> new Vec3(6, -57.5, 5), Use.NONE, null, null),
		new Act("goggles", new Vec3(.5, -60, -2.5), mc -> center(DRIVE), Use.NONE, null, null),
		new Act("driveModeBoard", null, mc -> box(mc, DRIVE, ScrollValueBehaviour.TYPE), Use.HOLD, "ValueSettingsScreen",
			null),
		new Act("drivePlaceBoard", null, mc -> box(mc, DRIVE, SecondScrollOption.TYPE), Use.HOLD, "ValueSettingsScreen",
			null),
		new Act("gogglesOnWaypoint", new Vec3(8.5, -60, -2.5), mc -> center(CORNER), Use.NONE, null, null),
		new Act("turnBoard", new Vec3(10.5, -60, -2), mc -> box(mc, CORNER.below(), ScrollValueBehaviour.TYPE), Use.HOLD,
			"ValueSettingsScreen", null),
		new Act("sequencer", new Vec3(-3.5, -60, .5), mc -> center(DRIVE.west()), Use.CLICK, "RouteSequencerScreen", null),
		new Act("stopName", new Vec3(2.5, -60, -2), mc -> center(DRIVE.east()), Use.CLICK, "StopNameScreen", null),
		new Act("callButton", new Vec3(4.5, -60, -7), mc -> Vec3.atLowerCornerOf(WALL)
			.add(.5, .5, -.1), Use.NONE, null, null),
		new Act("panelStanding", new Vec3(.5, -54.9, -1.2), mc -> center(DRIVE.above()
			.offset(PANEL)), Use.SNEAK_CLICK, "StopPanelScreen", null),
		new Act("ride", null, mc -> center(DRIVE.above()
			.offset(PANEL)), Use.NONE, null, ScreenTests::depart),
		new Act("panelOnTheWay", null, ScreenTests::panelOnBoard, Use.SNEAK_CLICK, "StopPanelScreen", null),
		new Act("rideOn", null, ScreenTests::panelOnBoard, Use.NONE, null, null),
		new Act("wrenchOnTheBuild", null, ScreenTests::panelOnBoard, Use.SNEAK_CLICK, null, ScreenTests::takeWrench),
		new Act("takenApart", null, ScreenTests::panelOnBoard, Use.NONE, null, ScreenTests::checkTakenApart),
		new Act("creativeTab", null, ScreenTests::panelOnBoard, Use.NONE, "CreativeModeInventoryScreen",
			ScreenTests::openTab));

	private static final int PRESS = 30;
	private static final int LOOK = 60;
	private static final int NEXT = 70;

	private static int act = -2;
	private static int ticks;
	private static volatile String problem;
	private static boolean wrench;

	private ScreenTests() {}

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		if (!WANTED || act >= ACTS.size())
			return;
		Minecraft mc = Minecraft.getInstance();
		ticks++;
		try {
			if (act == -2)
				waitForTitle(mc);
			else if (act == -1)
				waitForWorld(mc);
			else
				play(mc, ACTS.get(act));
		} catch (RuntimeException e) {
			Freeform.LOGGER.error("Screen test", e);
			problem = e.toString();
			if (act >= 0 && ticks < LOOK)
				ticks = LOOK - 1;
		}
		if (act < 0 && ticks > 2400) {
			TestResultFile.result("start", "no world after " + ticks + " ticks, screen " + mc.screen);
			end(mc);
		}
	}

	private static void waitForTitle(Minecraft mc) {
		if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null || ticks < 40)
			return;
		TestResultFile.begin(ACTS.size());
		ClientTests.openWorld(mc);
		act = -1;
	}

	private static void waitForWorld(Minecraft mc) {
		if (mc.level == null || mc.player == null || mc.screen != null)
			return;
		onServer(mc, ScreenTests::placeRoute);
		act = 0;
		// Time to draw the new blocks
		ticks = -60;
	}

	private static void play(Minecraft mc, Act now) {
		if (ticks < 1)
			return;
		if (ticks == 1) {
			if (now.stand() != null)
				onServer(mc, (level, player) -> {
					// A pane to stand on, where there is no ground.
					BlockPos below = BlockPos.containing(now.stand())
						.below();
					if (level.getBlockState(below)
						.isAir())
						level.setBlockAndUpdate(below, Blocks.GLASS.defaultBlockState());
					player.teleportTo(level, now.stand().x, now.stand().y, now.stand().z, 0, 0);
				});
			if (now.before() != null)
				now.before()
					.accept(mc);
		}
		if (mc.screen == null && ticks > 5)
			lookAt(mc, now.aim()
				.apply(mc));
		if (ticks == PRESS - 10)
			mc.options.keyShift.setDown(now.use() == Use.SNEAK_CLICK);
		if (ticks == PRESS && now.use() != Use.NONE) {
			mc.options.keyUse.setDown(now.use() == Use.HOLD);
			KeyMapping.click(mc.options.keyUse.getKey());
		}
		if (ticks == LOOK) {
			mc.options.keyUse.setDown(false);
			mc.options.keyShift.setDown(false);
			ClientTests.picture(mc, "%02d-%s".formatted(act, now.name()));
			String screen = mc.screen == null ? null : mc.screen.getClass()
				.getSimpleName();
			if (problem == null && (now.screen() == null ? screen != null : !now.screen()
				.equals(screen)))
				problem = "expected " + (now.screen() == null ? "no screen" : now.screen()) + ", got "
					+ (screen == null ? "none" : screen) + "; looking at " + (mc.hitResult == null ? "nothing"
						: mc.hitResult.getType() + " " + mc.hitResult.getLocation()) + " from " + mc.player.getEyePosition();
			TestResultFile.result("ScreenTests." + now.name(), problem);
			problem = null;
		}
		if (ticks == LOOK + 2 && mc.screen != null)
			mc.screen.onClose();
		if (ticks == LOOK + 4 && mc.screen != null)
			mc.setScreen(null);
		if (ticks >= NEXT) {
			act++;
			ticks = 0;
			if (act == ACTS.size())
				end(mc);
		}
	}

	private static void end(Minecraft mc) {
		TestResultFile.end();
		act = ACTS.size();
		mc.stop();
	}

	private static void onServer(Minecraft mc, ClientTests.ServerWork work) {
		ClientTests.onServer(mc, work, error -> problem = error);
	}

	// looking

	private static void lookAt(Minecraft mc, Vec3 target) {
		Vec3 to = target.subtract(mc.player.getEyePosition());
		mc.player.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
		mc.player.setXRot((float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
	}

	private static Vec3 center(BlockPos pos) {
		return Vec3.atCenterOf(pos);
	}

	/** The scroll box on the north side of a block. */
	private static Vec3 box(Minecraft mc, BlockPos pos, BehaviourType<ScrollValueBehaviour> type) {
		ScrollValueBehaviour behaviour = BlockEntityBehaviour.get(mc.level, pos, type);
		if (behaviour == null)
			throw new IllegalStateException("No scroll box at " + pos);
		BlockState state = mc.level.getBlockState(pos);
		ValueBoxTransform slot = behaviour.getSlotPositioning();
		if (slot instanceof ValueBoxTransform.Sided sided)
			sided.fromSide(Direction.NORTH);
		return Vec3.atLowerCornerOf(pos)
			.add(slot.getLocalOffset(mc.level, pos, state));
	}

	private static Vec3 panelOnBoard(Minecraft mc) {
		// Once the build is taken apart, there is nothing to follow.
		if (wrench && builds(mc).isEmpty())
			return mc.player.getEyePosition()
				.add(mc.player.getViewVector(1));
		return build(mc).toGlobalVector(Vec3.atCenterOf(PANEL), 1);
	}

	private static List<FreeformContraptionEntity> builds(Minecraft mc) {
		return mc.level.getEntitiesOfClass(FreeformContraptionEntity.class, new AABB(center(DRIVE), center(END)).inflate(10));
	}

	private static FreeformContraptionEntity build(Minecraft mc) {
		List<FreeformContraptionEntity> found = builds(mc);
		if (found.isEmpty())
			throw new IllegalStateException("No moving build");
		return found.get(0);
	}

	// doing

	private static void takeWrench(Minecraft mc) {
		build(mc);
		wrench = true;
		onServer(mc, (level, player) -> player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack()));
	}

	/** The whole floor has to be there again, and the player still stands on it. */
	private static void checkTakenApart(Minecraft mc) {
		if (!builds(mc).isEmpty())
			throw new IllegalStateException("The wrench did not take the build apart");
		onServer(mc, (level, player) -> {
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			int floor = 0;
			for (BlockPos pos : BlockPos.betweenClosed(DRIVE.offset(-10, -2, -10), END.offset(10, 10, 10)))
				if (AllBlocks.ANDESITE_CASING.has(level.getBlockState(pos)))
					floor++;
			if (floor != 25)
				problem = floor + " of 25 blocks of the floor are there";
			else if (!AllBlocks.ANDESITE_CASING.has(level.getBlockState(player.getOnPos())))
				problem = "the player is not on the floor any more, but at " + player.position();
		});
	}

	private static void depart(Minecraft mc) {
		onServer(mc, (level, player) -> {
			RouteHandle route = RouteHandle.ofNode(level, DRIVE);
			if (route == null || !route.call(2))
				problem = "the call is refused";
		});
	}

	private static void openTab(Minecraft mc) {
		onServer(mc, (level, player) -> player.setGameMode(GameType.CREATIVE));
		mc.gameMode.setLocalMode(GameType.CREATIVE);
		CreativeModeInventoryScreen screen =
			new CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), false);
		mc.setScreen(screen);
		try {
			Method select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
			select.setAccessible(true);
			select.invoke(screen, FreeformTabs.MAIN.get());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void module(ServerLevel level, BlockState state, BlockPos node, Direction side) {
		level.setBlockAndUpdate(node.relative(side), state.setValue(RouteModuleBlock.FACING, side));
	}

	private static void placeRoute(ServerLevel level, ServerPlayer player) {
		player.setItemSlot(EquipmentSlot.HEAD, AllItems.GOGGLES.asStack());
		level.setBlockAndUpdate(DRIVE, FreeformBlocks.ROUTE_DRIVE.getDefaultState()
			.setValue(RouteDriveBlock.FACING, Direction.UP));
		level.setBlockAndUpdate(CORNER, FreeformBlocks.WAYPOINT.getDefaultState());
		level.setBlockAndUpdate(END, FreeformBlocks.WAYPOINT.getDefaultState());
		LinkedNode.link(level, DRIVE, CORNER);
		LinkedNode.link(level, CORNER, END);
		BlockEntityBehaviour.get(level, DRIVE, ScrollValueBehaviour.TYPE)
			.setValue(RunMode.ON_CALL.ordinal());
		BlockEntityBehaviour.get(level, DRIVE, SecondScrollOption.TYPE)
			.setValue(PlaceMode.WHEN_IDLE.ordinal());

		module(level, FreeformControls.STOP_MODULE.getDefaultState(), DRIVE, Direction.EAST);
		module(level, FreeformControls.TURN_MODULE.getDefaultState(), CORNER, Direction.DOWN);
		module(level, FreeformControls.CURVE_MODULE.getDefaultState(), CORNER, Direction.NORTH);
		module(level, FreeformControls.SPEED_MODULE.getDefaultState(), CORNER, Direction.EAST);
		module(level, FreeformControls.STOP_MODULE.getDefaultState(), END, Direction.EAST);
		module(level, FreeformControls.WAIT_MODULE.getDefaultState(), END, Direction.SOUTH);
		module(level, FreeformControls.SIGNAL_MODULE.getDefaultState(), END, Direction.WEST);
		level.setBlockAndUpdate(DRIVE.west(), FreeformControls.ROUTE_SEQUENCER.getDefaultState()
			.setValue(RouteSequencerBlock.FACING, Direction.WEST));

		level.setBlockAndUpdate(WALL.below(), Blocks.STONE_BRICKS.defaultBlockState());
		level.setBlockAndUpdate(WALL, Blocks.STONE_BRICKS.defaultBlockState());
		level.setBlockAndUpdate(WALL.north(), FreeformControls.CALL_BUTTON.getDefaultState()
			.setValue(CallButtonBlock.FACE, AttachFace.WALL)
			.setValue(CallButtonBlock.FACING, Direction.NORTH));

		BlockPos carriage = DRIVE.above();
		level.setBlockAndUpdate(carriage, FreeformBlocks.CARRIAGE.getDefaultState());
		List<BlockPos> floor = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(carriage.offset(-2, 1, -2), carriage.offset(2, 1, 2)))
			floor.add(pos.immutable());
		for (BlockPos pos : floor)
			level.setBlockAndUpdate(pos, AllBlocks.ANDESITE_CASING.getDefaultState());
		level.setBlockAndUpdate(carriage.offset(PANEL), FreeformControls.STOP_PANEL.getDefaultState()
			.setValue(StopPanelBlock.FACING, Direction.NORTH));
		level.setBlockAndUpdate(carriage.offset(BUTTON), FreeformControls.CALL_BUTTON.getDefaultState()
			.setValue(CallButtonBlock.FACE, AttachFace.FLOOR));
		level.addFreshEntity(new SuperGlueEntity(level,
			SuperGlueEntity.span(carriage.offset(-2, 1, -2), carriage.offset(2, 2, 2))));
		level.setBlockAndUpdate(DRIVE.below(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
			.setValue(CreativeMotorBlock.FACING, Direction.UP));
		BlockEntityBehaviour.get(level, DRIVE.below(), ScrollValueBehaviour.TYPE)
			.setValue(24);
	}
}
