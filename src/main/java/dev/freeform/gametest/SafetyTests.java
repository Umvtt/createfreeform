package dev.freeform.gametest;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;

import dev.freeform.api.RunMode;
import dev.freeform.api.TurnMode;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.drive.PlaceMode;
import dev.freeform.content.drive.RouteDriveBlock;
import dev.freeform.content.drive.RouteDriveBlockEntity;
import dev.freeform.registry.FreeformBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Things going wrong during a trip. Whatever happens, no block and no item may disappear or double. */
final class SafetyTests {
	private static final BlockPos FROM = new BlockPos(3, 4, 7);
	private static final BlockPos TO = new BlockPos(12, 7, 9);

	private SafetyTests() {}

	private static TestRoute route(FreeformTestHelper helper) {
		return new TestRoute(helper, 64, FROM, TO).build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.start();
	}

	private static void halfway(TestRoute route) {
		route.helper.assertTrue(route.where(route.movingBuild()).x > 7, "not halfway yet");
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 600)
	static void driveBrokenOnTheWay(FreeformTestHelper helper) {
		TestRoute route = route(helper);
		TestModule.under(route, 1, settings -> settings.turn(Axis.Y, 70, TurnMode.ON_THE_WAY));
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> helper.destroyBlock(route.drivePos()))
			.thenIdle(20)
			.thenExecute(route::assertNothingLost)
			.thenSucceed();
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 900)
	static void targetBrokenOnTheWay(FreeformTestHelper helper) {
		TestRoute route = route(helper);
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> helper.destroyBlock(route.nodes.get(1)))
			.thenIdle(200)
			.thenExecute(route::assertNothingLost)
			// A new waypoint in the same place brings the route back.
			.thenExecute(() -> {
				helper.setBlock(route.nodes.get(1), FreeformBlocks.WAYPOINT.getDefaultState());
				route.link(0, 1);
			})
			.thenIdle(5)
			.thenExecute(() -> helper.assertTrue(route.handle()
				.call(0), "the call home is refused, " + route.handle()
					.phase()))
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenSucceed();
	}

	/** The build hangs in the air without its drive. A new drive in the same place has to get it moving again. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1200)
	static void newDriveTakesTheBuildBack(FreeformTestHelper helper) {
		TestRoute route = route(helper);
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> helper.destroyBlock(route.drivePos()))
			.thenIdle(60)
			.thenExecute(() -> {
				route.movingBuild();
				route.assertNothingLost();
				helper.setBlock(route.drivePos(), FreeformBlocks.ROUTE_DRIVE.getDefaultState()
					.setValue(RouteDriveBlock.FACING, Direction.UP));
				route.setMode(RunMode.ON_CALL);
				route.link(0, 1);
			})
			.thenWaitUntil(() -> helper.assertTrue(route.build() == null || route.handle()
				.currentNode() == 1, "still hanging, " + route.handle()
					.phase()))
			.thenIdle(5)
			.thenExecute(() -> route.handle()
				.call(0))
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenSucceed();
	}

	/** An ordinary block where the barrel has to go. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 600)
	static void stoneInTheWay(FreeformTestHelper helper) {
		inTheWay(helper, Blocks.STONE);
	}

	/** A block nobody can break where the barrel has to go. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 600)
	static void bedrockInTheWay(FreeformTestHelper helper) {
		inTheWay(helper, Blocks.BEDROCK);
	}

	/** Somebody's chest where the barrel has to go. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 600)
	static void chestInTheWay(FreeformTestHelper helper) {
		inTheWay(helper, Blocks.CHEST);
	}

	private static void inTheWay(FreeformTestHelper helper, Block block) {
		TestRoute route = route(helper);
		TestModule end = TestModule.under(route, 1, settings -> {});
		helper.setBlock(route.pivot(1)
			.above()
			.east(), block);
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> helper.assertTrue(end.arrived == 1, "not there yet: " + route.describe()))
			.thenIdle(60)
			.thenExecute(route::assertNothingLost)
			.thenSucceed();
	}

	/** The chunk with the build unloads and loads again in the middle of a turn. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void buildSavedAndLoadedOnTheWay(FreeformTestHelper helper) {
		TestRoute route = route(helper);
		TestModule.under(route, 1, settings -> settings.turn(Axis.X, 90, TurnMode.ON_THE_WAY));
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> {
				FreeformContraptionEntity old = route.movingBuild();
				FreeformContraptionEntity loaded = helper.saveAndReload(old);
				helper.assertNear(loaded.position(), old.position(), 1e-6, "loaded build");
				double turned = loaded.turn()
					.angleTo(old.turn());
				helper.assertTrue(turned < .01, "turned " + turned + " degrees by loading");
			})
			.thenIdle(2)
			.thenExecute(route::assertNothingLost)
			.thenWaitUntil(() -> {
				helper.assertTrue(route.build() == null, "still moving: " + route.describe());
				route.assertNothingLost();
			})
			.thenExecute(() -> route.handle()
				.call(0))
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenSucceed();
	}

	/** Only the chunk with the drive unloads and loads again. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void driveSavedAndLoadedOnTheWay(FreeformTestHelper helper) {
		TestRoute route = route(helper);
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> {
				RouteDriveBlockEntity old = route.drive();
				BlockPos pos = old.getBlockPos();
				CompoundTag saved = old.saveWithFullMetadata(helper.getLevel()
					.registryAccess());
				old.onChunkUnloaded();
				helper.getLevel()
					.removeBlockEntity(pos);
				helper.getLevel()
					.setBlockEntity(BlockEntity.loadStatic(pos, helper.getLevel()
						.getBlockState(pos), saved,
						helper.getLevel()
							.registryAccess()));
			})
			.thenIdle(5)
			.thenExecute(() -> {
				route.movingBuild();
				route.assertNothingLost();
			})
			.thenWaitUntil(() -> route.assertPlaced(1))
			.thenExecute(() -> route.handle()
				.call(0))
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenSucceed();
	}

	/**
	 * After a crash one chunk can be older than the other: the build stands as blocks, and its moving self of before is
	 * still there as well. That must not become a second set of blocks.
	 */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 1200)
	static void oldCopyAfterACrashGivesNothingExtra(FreeformTestHelper helper) {
		TestRoute route = route(helper);
		CompoundTag old = new CompoundTag();
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> halfway(route))
			.thenExecute(() -> route.movingBuild()
				.save(old))
			.thenWaitUntil(() -> route.assertPlaced(1))
			.thenExecute(() -> EntityType.loadEntityRecursive(old, helper.getLevel(), copy -> {
				helper.getLevel()
					.addFreshEntity(copy);
				return copy;
			}))
			.thenIdle(300)
			.thenExecute(() -> route.assertPlaced(1))
			.thenSucceed();
	}

	/** Land ahead that isn't loaded: it waits in front of it, whole, and goes on when the land is there. */
	@GameTest(template = "empty_16x16x16", timeoutTicks = 3000)
	static void waitsForLandThatIsNotLoaded(FreeformTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos start = new BlockPos(1608, 100, 1608);
		BlockPos end = start.east(80);
		TestRoute route = new TestRoute(helper, 64, helper.fromAbsolute(start), helper.fromAbsolute(end));
		route.area = new AABB(Vec3.atLowerCornerOf(start), Vec3.atLowerCornerOf(end)).inflate(4);
		helper.keepLoaded(level, start.offset(-32, 0, -32), end.offset(32, 0, 32));
		double[] at = new double[1];
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTicking(level, start))
			.thenWaitUntil(() -> helper.assertTicking(level, end.east(16)))
			.thenExecute(() -> {
				route.build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
					.start();
				route.handle()
					.call(1);
			})
			.thenWaitUntil(() -> helper.assertTrue(route.movingBuild()
				.getX() > start.getX() + 8, "not on its way: " + route.describe()))
			.thenExecute(() -> setForced(level, start.east(40), end.east(32), false))
			.thenWaitUntil(() -> helper.assertTrue(route.movingBuild()
				.brain().blocked, "not waiting: " + route.describe()))
			.thenIdle(100)
			.thenExecute(() -> {
				FreeformContraptionEntity build = route.movingBuild();
				at[0] = build.getX();
				helper.assertTrue(at[0] < start.getX() + 48, "it went on into land that isn't running, " + route.describe());
				helper.assertValueEqual(build.getContraption()
					.getBlocks()
					.size(), 5, "blocks while waiting");
				helper.assertValueEqual(FreeformTestHelper.itemCount(build), TestRoute.INGOTS + TestRoute.DIAMONDS,
					"items while waiting");
			})
			.thenIdle(60)
			.thenExecute(() -> {
				helper.assertValueEqual(route.movingBuild()
					.getX(), at[0], "place while waiting");
				setForced(level, start.east(40), end.east(32), true);
			})
			.thenWaitUntil(() -> route.assertPlaced(1))
			.thenExecute(() -> setForced(level, start.offset(-32, 0, -32), end.offset(32, 0, 32), false))
			.thenSucceed();
	}

	/** The drive's own land unloads. The build must not become blocks that its drive knows nothing about. */
	@GameTest(template = "empty_16x16x16", timeoutTicks = 4000)
	static void waitsForItsDriveBeforeItBecomesBlocks(FreeformTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos start = new BlockPos(3208, 100, 3208);
		BlockPos end = start.east(80);
		TestRoute route = new TestRoute(helper, 64, helper.fromAbsolute(start), helper.fromAbsolute(end));
		route.area = new AABB(Vec3.atLowerCornerOf(start), Vec3.atLowerCornerOf(end)).inflate(4);
		helper.keepLoaded(level, start.offset(-32, 0, -32), end.offset(32, 0, 32));
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTicking(level, start))
			.thenWaitUntil(() -> helper.assertTicking(level, end.east(16)))
			.thenExecute(() -> {
				route.build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
					.start();
				route.handle()
					.call(1);
			})
			.thenWaitUntil(() -> helper.assertTrue(route.movingBuild()
				.getX() > start.getX() + 50, "not on its way"))
			.thenExecute(() -> setForced(level, start.west(32), start.east(20), false))
			.thenWaitUntil(() -> helper.assertFalse(level.isLoaded(start), "the drive is still loaded"))
			.thenWaitUntil(() -> helper.assertValueEqual(route.movingBuild()
				.currentNode(), 1, "node"))
			.thenIdle(100)
			.thenExecute(() -> {
				helper.assertFalse(level.isLoaded(start), "the drive was loaded again");
				route.movingBuild();
				setForced(level, start.west(32), start.east(20), true);
			})
			.thenWaitUntil(() -> helper.assertTicking(level, start))
			.thenWaitUntil(() -> route.assertPlaced(1))
			.thenExecute(() -> helper.assertTrue(route.handle()
				.call(0), "the call home is refused: " + route.describe()))
			.thenWaitUntil(() -> route.assertPlaced(0))
			.thenExecute(() -> setForced(level, start.west(32), end.east(32), false))
			.thenSucceed();
	}

	private static void setForced(ServerLevel level, BlockPos from, BlockPos to, boolean forced) {
		for (int x = from.getX() >> 4; x <= to.getX() >> 4; x++)
			for (int z = Math.min(from.getZ() - 32, to.getZ()) >> 4; z <= to.getZ() + 32 >> 4; z++)
				level.setChunkForced(x, z, forced);
	}

	/** A long arm at full speed. Its tip should not jump through people. */
	@GameTest(template = "floor_16x16x16", timeoutTicks = 800)
	static void tipOfTheBuildStaysBelowOneBlockPerTick(FreeformTestHelper helper) {
		TestRoute route = new TestRoute(helper, 256, new BlockPos(5, 5, 5), new BlockPos(9, 5, 9))
			.build(RunMode.ON_CALL, PlaceMode.WHEN_IDLE)
			.withPlatform(4)
			.start();
		TestModule.under(route, 1, settings -> settings.turn(Axis.Y, 180, TurnMode.ON_THE_SPOT));
		Vec3[] last = new Vec3[1];
		double[] fastest = new double[1];
		helper.onEachTick(() -> {
			for (AbstractContraptionEntity build : route.builds()) {
				Vec3 now = build.toGlobalVector(new Vec3(4.5, 1.5, 4.5), 1);
				if (last[0] != null)
					fastest[0] = Math.max(fastest[0], now.distanceTo(last[0]));
				last[0] = now;
			}
		});
		helper.startSequence()
			.thenExecute(() -> route.handle()
				.call(1))
			.thenWaitUntil(() -> helper.assertTrue(route.build() != null, "not started"))
			.thenWaitUntil(() -> helper.assertTrue(route.build() == null, "still moving: " + route.describe()))
			.thenExecute(() -> helper.assertTrue(fastest[0] < 1, "the tip moves %.1f blocks per tick".formatted(fastest[0])))
			.thenSucceed();
	}
}
