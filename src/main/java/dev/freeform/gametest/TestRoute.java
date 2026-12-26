package dev.freeform.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;

import dev.freeform.api.RouteHandle;
import dev.freeform.api.RoutePhase;
import dev.freeform.api.RunMode;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.drive.PlaceMode;
import dev.freeform.content.drive.RouteDriveBlock;
import dev.freeform.content.drive.RouteDriveBlockEntity;
import dev.freeform.content.drive.SecondScrollOption;
import dev.freeform.content.waypoint.LinkedNode;
import dev.freeform.content.waypoint.WaypointBlock;
import dev.freeform.registry.FreeformBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A route with a small lopsided build on it: carriage, two casings, stairs, a barrel with items. Positions are relative
 * to the test. The carriage side is up everywhere, so the pivot at a node is the block above it.
 */
final class TestRoute {
	static final int INGOTS = 40;
	static final int DIAMONDS = 7;

	final FreeformTestHelper helper;
	final List<BlockPos> nodes = new ArrayList<>();
	final int rpm;
	/** Where to look for the build, in the world. The whole test, unless the route stands elsewhere. */
	@Nullable
	AABB area;
	private Map<String, Integer> before;
	/** Holds the build together with the glue of another mod. */
	boolean honey;

	TestRoute(FreeformTestHelper helper, int rpm, BlockPos... nodes) {
		this.helper = helper;
		this.rpm = rpm;
		this.nodes.addAll(List.of(nodes));
	}

	/** Places everything except the motor. */
	TestRoute build(RunMode mode, PlaceMode place) {
		// A build halts before land that isn't running, and the game only keeps the test's own chunks going.
		if (area == null)
			helper.keepLoaded(helper.getLevel(), BlockPos.containing(helper.getBounds()
				.getMinPosition())
				.offset(-16, 0, -16), BlockPos.containing(helper.getBounds()
					.getMaxPosition())
					.offset(16, 0, 16));
		helper.setBlock(drivePos(), FreeformBlocks.ROUTE_DRIVE.getDefaultState()
			.setValue(RouteDriveBlock.FACING, Direction.UP));
		for (int i = 1; i < nodes.size(); i++)
			helper.setBlock(nodes.get(i), FreeformBlocks.WAYPOINT.getDefaultState()
				.setValue(WaypointBlock.FACING, Direction.UP));
		for (int i = 1; i < nodes.size(); i++)
			link(i - 1, i);
		setMode(mode);
		helper.create.getBehavior(drivePos(), SecondScrollOption.TYPE)
			.setValue(place.ordinal());

		BlockPos pivot = pivot(0);
		helper.setBlock(pivot, FreeformBlocks.CARRIAGE.getDefaultState());
		helper.setBlock(pivot.above(), AllBlocks.ANDESITE_CASING.getDefaultState());
		helper.setBlock(pivot.above(2), AllBlocks.BRASS_CASING.getDefaultState());
		helper.setBlock(pivot.above().north(), Blocks.OAK_STAIRS.defaultBlockState()
			.setValue(StairBlock.FACING, Direction.WEST));
		helper.setBlock(pivot.above().east(), Blocks.BARREL);
		helper.insert(pivot.above().east(), new ItemStack(Items.IRON_INGOT, INGOTS));
		helper.insert(pivot.above().east(), new ItemStack(Items.DIAMOND, DIAMONDS));
		glue(pivot, pivot.above(2));
		glue(pivot.above(), pivot.above().north());
		glue(pivot.above(), pivot.above().east());
		return this;
	}

	private void glue(BlockPos from, BlockPos to) {
		if (honey)
			helper.honeyGlue(from, to);
		else
			helper.glue(from, to);
	}

	/** A floor around the first casing, for things to stand on. Its top is two blocks above the pivot. */
	TestRoute withPlatform(int radius) {
		BlockPos middle = pivot(0).above();
		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-radius, 0, -radius), middle.offset(radius, 0, radius)))
			if (helper.getBlockState(pos)
				.isAir())
				helper.setBlock(pos.immutable(), AllBlocks.ANDESITE_CASING.getDefaultState());
		helper.glue(middle.offset(-radius, 0, -radius), middle.offset(radius, 0, radius));
		return this;
	}

	void link(int from, int to) {
		LinkedNode.link(node(from), node(to));
	}

	void setMode(RunMode mode) {
		helper.create.getBehavior(drivePos(), ScrollOptionBehaviour.TYPE)
			.setValue(mode.ordinal());
	}

	/** The motor sits below the drive. Rotation is what sets a new route going. */
	TestRoute start() {
		before = contents();
		helper.placeMotor(drivePos().below(), Direction.UP, rpm);
		return this;
	}

	/** For a route that was built earlier: what has to be there. */
	void expectWholeBuild() {
		before = new TreeMap<>(Map.of("carriage", 1, "andesite_casing", 1, "brass_casing", 1, "oak_stairs", 1, "barrel", 1,
			"iron_ingot", INGOTS, "diamond", DIAMONDS));
	}

	void setSpeed(int rpm) {
		helper.setMotorSpeed(drivePos().below(), rpm);
	}

	BlockPos drivePos() {
		return nodes.get(0);
	}

	BlockPos pivot(int node) {
		return nodes.get(node)
			.above();
	}

	LinkedNode node(int index) {
		return (LinkedNode) helper.getBlockEntity(nodes.get(index));
	}

	RouteDriveBlockEntity drive() {
		return helper.getBlockEntity(drivePos());
	}

	RouteHandle handle() {
		RouteHandle handle = RouteHandle.ofNode(helper.getLevel(), helper.absolutePos(drivePos()));
		if (handle == null)
			helper.fail("The drive is not found");
		return handle;
	}

	// what is there

	List<FreeformContraptionEntity> builds() {
		return helper.getLevel()
			.getEntitiesOfClass(FreeformContraptionEntity.class, area());
	}

	/** The one moving build, or null while it stands as blocks. */
	@Nullable
	FreeformContraptionEntity build() {
		List<FreeformContraptionEntity> builds = builds();
		helper.assertTrue(builds.size() < 2, builds.size() + " builds on one route");
		return builds.isEmpty() ? null : builds.get(0);
	}

	FreeformContraptionEntity movingBuild() {
		FreeformContraptionEntity build = build();
		if (build == null)
			helper.fail("The build does not move");
		return build;
	}

	/** Where the pivot is, relative to the test; in blocks from the corner of the carriage's block. */
	Vec3 where(FreeformContraptionEntity build) {
		return build.position()
			.subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
	}

	private AABB area() {
		return area != null ? area
			: helper.getBounds()
				.inflate(1);
	}

	/** The build's blocks and items, wherever they are now: standing, moving or lying about. */
	Map<String, Integer> contents() {
		Map<String, Integer> found = new TreeMap<>();
		AABB area = area();
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(area.minX, area.minY, area.minZ),
			BlockPos.containing(area.maxX, area.maxY, area.maxZ))) {
			BlockState state = helper.getLevel()
				.getBlockState(pos);
			if (isOurs(state))
				add(found, state.getBlock(), 1);
			BlockEntity be = helper.getLevel()
				.getBlockEntity(pos);
			if (be instanceof BarrelBlockEntity barrel)
				for (int slot = 0; slot < barrel.getContainerSize(); slot++)
					add(found, barrel.getItem(slot));
		}
		for (AbstractContraptionEntity build : builds()) {
			for (StructureBlockInfo info : build.getContraption()
				.getBlocks()
				.values())
				if (isOurs(info.state()))
					add(found, info.state()
						.getBlock(), 1);
			var items = build.getContraption()
				.getStorage()
				.getAllItems();
			for (int slot = 0; slot < items.getSlots(); slot++)
				add(found, items.getStackInSlot(slot));
		}
		for (ItemEntity item : helper.getLevel()
			.getEntitiesOfClass(ItemEntity.class, area))
			add(found, item.getItem());
		return found;
	}

	static boolean isOurs(BlockState state) {
		return FreeformBlocks.CARRIAGE.has(state) || AllBlocks.ANDESITE_CASING.has(state)
			|| AllBlocks.BRASS_CASING.has(state) || state.is(Blocks.OAK_STAIRS) || state.is(Blocks.BARREL);
	}

	private static void add(Map<String, Integer> found, ItemStack stack) {
		if (!stack.isEmpty())
			found.merge(BuiltInRegistries.ITEM.getKey(stack.getItem())
				.getPath(), stack.getCount(), Integer::sum);
	}

	private static void add(Map<String, Integer> found, Block block, int count) {
		found.merge(BuiltInRegistries.BLOCK.getKey(block)
			.getPath(), count, Integer::sum);
	}

	// checks

	void assertNothingLost() {
		Map<String, Integer> now = contents();
		// Drops of other blocks don't matter here.
		now.keySet()
			.retainAll(before.keySet());
		helper.assertTrue(before.equals(now), "had " + before + ", now " + now);
	}

	/** The build stands as blocks at this node, turned as told, with everything still in the barrel. */
	void assertPlaced(int node, UnaryOperator<BlockPos> turn) {
		if (build() != null)
			helper.fail("Still a moving build, " + handle().phase() + " at node " + handle().currentNode());
		BlockPos pivot = pivot(node);
		check(pivot, FreeformBlocks.CARRIAGE.get());
		check(pivot.offset(turn.apply(new BlockPos(0, 1, 0))), AllBlocks.ANDESITE_CASING.get());
		check(pivot.offset(turn.apply(new BlockPos(0, 2, 0))), AllBlocks.BRASS_CASING.get());
		check(pivot.offset(turn.apply(new BlockPos(0, 1, -1))), Blocks.OAK_STAIRS);
		BlockPos barrel = pivot.offset(turn.apply(new BlockPos(1, 1, 0)));
		check(barrel, Blocks.BARREL);
		helper.assertValueEqual((int) helper.create.getTotalItems(barrel), INGOTS + DIAMONDS, "items in the barrel");
		assertNothingLost();
	}

	void assertPlaced(int node) {
		assertPlaced(node, pos -> pos);
	}

	private void check(BlockPos pos, Block block) {
		helper.assertBlockPresent(block, pos);
	}

	/** What the route is doing, for messages. */
	String describe() {
		if (!(helper.getLevel()
			.getBlockEntity(helper.absolutePos(drivePos())) instanceof RouteDriveBlockEntity drive))
			return "no drive, builds at " + builds().stream()
				.map(this::where)
				.toList();
		var problem = drive.getLastAssemblyException();
		return drive.phase() + " at " + drive.currentNode() + ", heading for " + drive.targetNode() + ", speed "
			+ drive.getSpeed() + ", calls " + drive.pendingCalls() + ", builds " + builds().stream()
				.map(build -> build.phase() + (build.brain().blocked ? " (blocked)" : "") + " at " + where(build))
				.toList()
			+ (problem == null ? "" : ", problem " + problem.component.getString());
	}

	/** Resting at this node, as blocks or not. */
	void assertAt(int node) {
		RouteHandle handle = handle();
		RoutePhase phase = handle.phase();
		helper.assertTrue(handle.currentNode() == node && (phase == RoutePhase.PLACED || phase == RoutePhase.RESTING),
			"waits for node " + node + ", but is " + phase + " at " + handle.currentNode());
	}

	/** While it moves: never off the straight line between its two nodes, never faster than the shaft allows. */
	void watchStraightLine() {
		double fastest = Math.abs(rpm) / 512d + 1e-6;
		Vec3[] last = new Vec3[1];
		helper.onEachTick(() -> {
			List<FreeformContraptionEntity> builds = builds();
			if (builds.isEmpty()) {
				last[0] = null;
				return;
			}
			Vec3 now = where(builds.get(0));
			double off = Double.MAX_VALUE;
			for (int i = 1; i < nodes.size(); i++)
				off = Math.min(off, distance(now, Vec3.atLowerCornerOf(pivot(i - 1)), Vec3.atLowerCornerOf(pivot(i))));
			helper.assertTrue(off < 1e-4, "%.5f blocks off its line, at %s".formatted(off, now));
			if (last[0] != null)
				helper.assertTrue(now.distanceTo(last[0]) <= fastest, "jumped %.4f blocks".formatted(now.distanceTo(last[0])));
			last[0] = now;
		});
	}

	private static double distance(Vec3 point, Vec3 a, Vec3 b) {
		Vec3 line = b.subtract(a);
		double t = Math.clamp(point.subtract(a)
			.dot(line) / line.lengthSqr(), 0, 1);
		return point.distanceTo(a.add(line.scale(t)));
	}
}
