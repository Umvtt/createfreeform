package dev.freeform.gametest;

import java.lang.reflect.Method;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.server.level.ServerLevel;

/**
 * A real server restart, in two runs of the test server on the same world folder. The variable FREEFORM_RESTART_PHASE
 * picks the run: 1 builds a machine and saves while it moves, 2 finds it again. Without it, neither test runs.
 * The machine stands far from the test, at a fixed place, because a passed test clears its own area.
 */
final class RestartTests {
	static final BlockPos SITE = new BlockPos(8, 100, 8);

	private RestartTests() {}

	static int phase() {
		String value = System.getenv("FREEFORM_RESTART_PHASE");
		return value == null || value.isBlank() ? 0 : Integer.parseInt(value.strip());
	}

	static boolean belongsToPhase(Method method) {
		return method.getDeclaringClass() != RestartTests.class || method.getName()
			.startsWith("phase" + phase());
	}

	@GameTest(template = "empty_16x16x16", timeoutTicks = 1200)
	static void phase1StartMoving(FreeformTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.keepLoaded(level, SITE.offset(-16, 0, -16), SITE.offset(16, 0, 16));
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTicking(level, SITE))
			// TODO once the blocks exist: build drive, waypoints, carriage and motor at SITE with level.setBlock.
			.thenExecute(() -> {})
			// TODO wait until RouteHandle.ofEntity(build).phase() == RoutePhase.MOVING, well away from both ends.
			.thenIdle(1)
			.thenExecute(() -> level.getServer()
				.saveEverything(true, true, true))
			.thenSucceed();
	}

	@GameTest(template = "empty_16x16x16", timeoutTicks = 2400)
	static void phase2FindItAgain(FreeformTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.keepLoaded(level, SITE.offset(-16, 0, -16), SITE.offset(16, 0, 16));
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTicking(level, SITE))
			// TODO exactly one build near SITE, same blocks and items, then wait until it reaches the next stop.
			.thenSucceed();
	}
}
