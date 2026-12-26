package dev.freeform.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;

import dev.freeform.api.RunMode;
import dev.freeform.api.TurnMode;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.drive.PlaceMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * How much of the server's time builds take. Runs only with FREEFORM_LOAD=1 (load.yml), because it needs the server for
 * itself. A server has 50 ms for each tick.
 */
final class LoadTests {
	private static final int WARM_UP = 200;
	private static final int MEASURE = 200;
	/** Nothing is loaded there, so copies travel on by themselves. */
	private static final BlockPos NOWHERE = new BlockPos(20_000_000, 100, 20_000_000);

	private static final AtomicLong SPENT = new AtomicLong();
	private static long started;
	private static long longest;
	private static boolean listening;

	private LoadTests() {}

	static boolean wanted() {
		return "1".equals(System.getenv("FREEFORM_LOAD"));
	}

	private static void listen() {
		if (listening)
			return;
		listening = true;
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre event) -> started = System.nanoTime());
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
			long took = System.nanoTime() - started;
			SPENT.addAndGet(took);
			longest = Math.max(longest, took);
		});
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 20000, batch = "load1")
	static void small(FreeformTestHelper helper) {
		measure(helper, 5, "about 125 blocks", 1, 5, 20);
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 20000, batch = "load2")
	static void medium(FreeformTestHelper helper) {
		measure(helper, 11, "about 530 blocks", 1, 5, 20);
	}

	@GameTest(template = "empty_48x32x48", timeoutTicks = 20000, batch = "load3")
	static void large(FreeformTestHelper helper) {
		measure(helper, 22, "about 2030 blocks", 1, 5, 20);
	}

	private static void measure(FreeformTestHelper helper, int radius, String size, int... counts) {
		listen();
		// Builds halt where the land isn't running.
		helper.keepLoaded(helper.getLevel(), helper.absolutePos(new BlockPos(-32, 0, -32)),
			helper.absolutePos(new BlockPos(80, 0, 80)));
		TestRoute route = new TestRoute(helper, 32, new BlockPos(23, 5, 23), new BlockPos(24, 20, 25))
			.build(RunMode.CONTINUOUS, PlaceMode.NEVER)
			.withPlatform(radius);
		TestModule.under(route, 1, settings -> settings.turn(Axis.Y, 90, TurnMode.ON_THE_WAY));
		long[] lift = new long[1];
		CompoundTag[] saved = new CompoundTag[1];
		List<Entity> extra = new ArrayList<>();
		List<Vec3> before = new ArrayList<>();
		double[] empty = new double[1];

		GameTestSequence sequence = helper.startSequence()
			.thenIdle(WARM_UP)
			.thenExecute(LoadTests::reset)
			.thenIdle(MEASURE)
			.thenExecute(() -> {
				empty[0] = average();
				reset();
				route.start();
			})
			.thenWaitUntil(() -> helper.assertTrue(!route.builds()
				.isEmpty(), "not started"))
			.thenExecute(() -> {
				lift[0] = longest;
				FreeformContraptionEntity build = route.builds()
					.get(0);
				saved[0] = new CompoundTag();
				build.save(saved[0]);
				saved[0].remove("UUID");
				saved[0].putLong("Drive", NOWHERE.asLong());
				int bytes = build.getContraption()
					.writeNBT(helper.getLevel()
						.registryAccess(), true)
					.sizeInBytes();
				note("%s: lifting off took %.1f ms once; the build's data is %d KB in memory", size, lift[0] / 1e6,
					bytes / 1024);
			});
		for (int count : counts)
			sequence.thenExecute(() -> {
				while (extra.size() < count - 1)
					extra.add(copy(helper, saved[0]));
			})
				.thenIdle(WARM_UP)
				.thenExecute(() -> {
					reset();
					before.clear();
					for (AbstractContraptionEntity build : all(route, extra))
						before.add(build.position());
				})
				.thenIdle(MEASURE)
				.thenExecute(() -> {
					List<AbstractContraptionEntity> builds = all(route, extra);
					helper.assertValueEqual(builds.size(), count, "builds");
					for (int i = 0; i < count; i++)
						helper.assertTrue(builds.get(i)
							.isAlive() && builds.get(i)
								.position()
								.distanceTo(before.get(i)) > .1, "build " + i + " stands still, so this measures nothing");
					double each = (average() - empty[0]) / count;
					note("%s, %d moving and turning: %.3f ms per tick in all, %.3f ms each, longest tick %.1f ms", size, count,
						average(), each, longest / 1e6);
					// A generous limit, only to notice when something goes badly wrong.
					helper.assertTrue(average() < 25, "half of the server's time is gone: " + average() + " ms");
				});
		sequence
			.thenExecute(() -> {
				for (int i = 0; i < 30; i++)
					extra.add(helper.spawnWithNoFreeWill(EntityType.COW, route.where(route.builds()
						.get(0))
						.add((i % 6) * 1.5 - 3.5, 2, i / 6 * 1.5 - 3)));
			})
			.thenIdle(WARM_UP)
			.thenExecute(LoadTests::reset)
			.thenIdle(MEASURE)
			.thenExecute(() -> note("%s, %d of them with 30 cows on board: %.3f ms per tick in all", size,
				counts[counts.length - 1], average()))
			.thenExecute(() -> extra.forEach(Entity::discard))
			.thenSucceed();
	}

	private static List<AbstractContraptionEntity> all(TestRoute route, List<Entity> copies) {
		List<AbstractContraptionEntity> all = new ArrayList<>();
		all.add(original(route, copies));
		for (Entity copy : copies)
			all.add((AbstractContraptionEntity) copy);
		return all;
	}

	private static AbstractContraptionEntity original(TestRoute route, List<Entity> copies) {
		for (FreeformContraptionEntity build : route.builds())
			if (!copies.contains(build))
				return build;
		throw new IllegalStateException("The first build is gone");
	}

	private static Entity copy(FreeformTestHelper helper, CompoundTag saved) {
		Entity copy = EntityType.loadEntityRecursive(saved.copy(), helper.getLevel(), entity -> entity);
		if (!(copy instanceof AbstractContraptionEntity) || !helper.getLevel()
			.addFreshEntity(copy))
			helper.fail("Could not copy the build");
		return copy;
	}

	private static void reset() {
		SPENT.set(0);
		longest = 0;
	}

	private static double average() {
		return SPENT.get() / 1e6 / MEASURE;
	}

	private static void note(String text, Object... values) {
		TestResultFile.note(text.formatted(values));
	}
}
