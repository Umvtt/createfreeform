package dev.freeform.gametest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.bearing.BearingBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;

/** Checks the tools the other tests rely on, with Create's own bearing. If these fail, look here first. */
final class TestHelperTests {
	private static final BlockPos MOTOR = new BlockPos(7, 2, 7);
	private static final BlockPos BEARING = MOTOR.above();
	private static final BlockPos BASE = BEARING.above();
	private static final BlockPos BARREL = BASE.east();
	private static final BlockPos SEAT = BASE.west();

	private TestHelperTests() {}

	/** Set by compat.yml, so a run that lost one of the other mods does not count. */
	@GameTest(template = "empty_16x16x16")
	static void expectedModsAreLoaded(FreeformTestHelper helper) {
		String expected = System.getenv("FREEFORM_EXPECTED_MODS");
		if (expected != null)
			for (String mod : expected.split(","))
				helper.assertTrue(ModList.get()
					.isLoaded(mod.strip()), mod + " is not loaded");
		helper.succeed();
	}

	@GameTest(template = "floor_16x16x16")
	static void motorTurnsShaft(FreeformTestHelper helper) {
		helper.placeMotor(MOTOR, Direction.UP, 64);
		helper.setBlock(MOTOR.above(), AllBlocks.SHAFT.getDefaultState());
		helper.succeedWhen(() -> helper.assertValueEqual(Math.abs(helper.speedAt(MOTOR.above())), 64f, "shaft speed"));
	}

	@GameTest(template = "floor_16x16x16", timeoutTicks = 200)
	static void gluedBuildSurvivesReload(FreeformTestHelper helper) {
		helper.setBlock(BASE, AllBlocks.ANDESITE_CASING.getDefaultState());
		helper.setBlock(BARREL, Blocks.BARREL);
		helper.insert(BARREL, new ItemStack(Items.IRON_INGOT, 40));
		helper.placeSeatWith(SEAT, helper.spawnWithNoFreeWill(EntityType.COW, SEAT.above()));
		helper.glue(SEAT, BARREL);
		helper.setBlock(BEARING, AllBlocks.MECHANICAL_BEARING.getDefaultState()
			.setValue(BearingBlock.FACING, Direction.UP));
		helper.placeMotor(MOTOR, Direction.UP, 16);

		helper.startSequence()
			.thenWaitUntil(() -> helper.onlyContraptionNear(BASE, 3))
			.thenIdle(10)
			.thenExecute(() -> {
				AbstractContraptionEntity before = helper.onlyContraptionNear(BASE, 3);
				check(helper, before);
				check(helper, helper.saveAndReload(before));
			})
			.thenIdle(5)
			.thenExecute(() -> check(helper, helper.onlyContraptionNear(BASE, 3)))
			.thenSucceed();
	}

	private static void check(FreeformTestHelper helper, AbstractContraptionEntity build) {
		helper.assertValueEqual(build.getContraption()
			.getBlocks()
			.size(), 3, "blocks in the build");
		helper.assertValueEqual(FreeformTestHelper.itemCount(build), 40, "items in the build");
		helper.assertValueEqual(build.getPassengers()
			.size(), 1, "riders");
	}
}
