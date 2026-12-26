package dev.freeform.gametest;

import java.util.function.Consumer;

import dev.freeform.api.NodeModule;
import dev.freeform.api.NodeSettings;
import dev.freeform.api.NodeVisit;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Stands in for any module, so the movement can be tested without the real ones. It pretends to be a jukebox and is
 * not saved.
 */
final class TestModule extends BlockEntity implements NodeModule {
	private final BlockPos node;
	private final Consumer<NodeSettings> settings;
	int arrived;
	int departed;
	boolean hold;

	private TestModule(BlockPos pos, BlockPos node, Consumer<NodeSettings> settings) {
		super(BlockEntityType.JUKEBOX, pos, Blocks.JUKEBOX.defaultBlockState());
		this.node = node;
		this.settings = settings;
	}

	/** Under the given waypoint. For the drive, use another side: its motor is there. */
	static TestModule under(TestRoute route, int node, Consumer<NodeSettings> settings) {
		FreeformTestHelper helper = route.helper;
		BlockPos at = route.nodes.get(node);
		BlockPos pos = node == 0 ? at.west() : at.below();
		helper.setBlock(pos, Blocks.JUKEBOX);
		TestModule module = new TestModule(helper.absolutePos(pos), helper.absolutePos(at), settings);
		helper.getLevel()
			.setBlockEntity(module);
		return module;
	}

	@Override
	public BlockPos attachedNode() {
		return node;
	}

	@Override
	public void contribute(NodeSettings target) {
		settings.accept(target);
	}

	@Override
	public void onArrive(NodeVisit visit) {
		arrived++;
	}

	@Override
	public void onDepart(NodeVisit visit) {
		departed++;
	}

	@Override
	public boolean mayHold() {
		return hold;
	}

	@Override
	public boolean holdsDeparture(NodeVisit visit) {
		return hold;
	}
}
