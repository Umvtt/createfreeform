package dev.freeform.gametest;

import java.lang.reflect.Method;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;

import dev.freeform.api.RoutePhase;
import dev.freeform.api.RunMode;
import dev.freeform.content.controls.FreeformControls;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.drive.PlaceMode;
import dev.freeform.content.module.RouteModuleBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A real server restart, in two runs of the test server on the same world folder. The variable FREEFORM_RESTART_PHASE
 * picks the run: 1 builds a route and saves while the build moves and turns, 2 finds it again. Without it, neither runs.
 * The route stands far from the test, at a fixed place, because a passed test clears its own area.
 */
final class RestartTests {
	private static final BlockPos START = new BlockPos(8, 100, 8);
	private static final BlockPos END = new BlockPos(26, 112, 20);

	private RestartTests() {}

	static int phase() {
		String value = System.getenv("FREEFORM_RESTART_PHASE");
		return value == null || value.isBlank() ? 0 : Integer.parseInt(value.strip());
	}

	static boolean belongsToPhase(Method method) {
		return method.getDeclaringClass() != RestartTests.class || method.getName()
			.startsWith("phase" + phase());
	}

	private static TestRoute route(FreeformTestHelper helper, int rpm) {
		TestRoute route = new TestRoute(helper, rpm, relative(helper, START), relative(helper, END));
		route.area = new AABB(Vec3.atLowerCornerOf(START), Vec3.atLowerCornerOf(END)).inflate(8);
		return route;
	}

	/** The helper's own relativePos looks the wrong way. */
	private static BlockPos relative(FreeformTestHelper helper, BlockPos pos) {
		return pos.subtract(helper.absolutePos(BlockPos.ZERO));
	}

	private static void keepLoaded(FreeformTestHelper helper) {
		helper.keepLoaded(helper.getLevel(), START.offset(-32, 0, -32), END.offset(32, 0, 32));
	}

	private static String describe(TestRoute route) {
		var problem = route.drive()
			.getLastAssemblyException();
		return "drive " + route.handle()
			.phase() + ", speed " + route.drive()
				.getSpeed()
			+ ", calls " + route.handle()
				.pendingCalls()
			+ ", builds " + route.builds()
				.stream()
				.map(build -> build.phase() + " at " + build.position())
				.toList()
			+ ", problem " + (problem == null ? "none" : problem.component.getString());
	}

	@GameTest(template = "empty_16x16x16", timeoutTicks = 1500)
	static void phase1SaveWhileItMoves(FreeformTestHelper helper) {
		ServerLevel level = helper.getLevel();
		keepLoaded(helper);
		TestRoute route = route(helper, 16);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTicking(level, START))
			.thenWaitUntil(() -> helper.assertTicking(level, END.offset(16, 0, 16)))
			.thenExecute(() -> {
				route.build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE);
				BlockPos module = route.nodes.get(1)
					.below();
				helper.setBlock(module, FreeformControls.TURN_MODULE.getDefaultState()
					.setValue(RouteModuleBlock.FACING, Direction.DOWN));
				helper.create.getBehavior(module, ScrollValueBehaviour.TYPE)
					.setValueSettings(helper.makeMockPlayer(GameType.CREATIVE), new ValueSettings(0, 90), false);
				route.start();
				helper.assertTrue(route.handle()
					.call(1), "the call is refused");
			})
			.thenWaitUntil(() -> helper.assertTrue(level.getEntitiesOfClass(FreeformContraptionEntity.class, route.area)
				.stream()
				.anyMatch(build -> build.getX() > START.getX() + 6), "not far enough yet: " + describe(route)))
			.thenExecute(() -> {
				route.assertNothingLost();
				level.getServer()
					.saveEverything(true, true, true);
			})
			.thenSucceed();
	}

	@GameTest(template = "empty_16x16x16", timeoutTicks = 4000)
	static void phase2FindItAgain(FreeformTestHelper helper) {
		ServerLevel level = helper.getLevel();
		keepLoaded(helper);
		TestRoute route = route(helper, 16);
		route.expectWholeBuild();
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTicking(level, START))
			.thenWaitUntil(() -> helper.assertTicking(level, END.offset(16, 0, 16)))
			.thenWaitUntil(() -> {
				FreeformContraptionEntity build = route.movingBuild();
				helper.assertValueEqual(build.phase(), RoutePhase.MOVING, "phase after the restart");
			})
			.thenExecute(() -> {
				FreeformContraptionEntity build = route.movingBuild();
				double along = (build.getX() - START.getX()) / (END.getX() - START.getX());
				Vec3 line = Vec3.atLowerCornerOf(START.above())
					.lerp(Vec3.atLowerCornerOf(END.above()), along);
				helper.assertTrue(along > .3 && along < 1, "it was a third of the way, now " + along);
				helper.assertNear(build.position(), line, 1e-4, "the build after the restart");
				route.assertNothingLost();
			})
			// The turn module sits below: clockwise seen from there.
			.thenWaitUntil(() -> route.assertPlaced(1, pos -> new BlockPos(pos.getZ(), pos.getY(), -pos.getX())))
			.thenExecute(() -> helper.assertTrue(route.handle()
				.call(0), "the call home is refused"))
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenSucceed();
	}
}
