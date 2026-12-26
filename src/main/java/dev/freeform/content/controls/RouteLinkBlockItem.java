package dev.freeform.content.controls;

import com.simibubi.create.content.redstone.displayLink.ClickToLinkBlockItem;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;

/**
 * Placed like a Display Link: click a node or one of its modules first, then the place for the block. The block entity
 * gets the clicked position as "TargetOffset". Placing it without a click first leaves that out, and the block looks
 * for a node by itself.
 */
public class RouteLinkBlockItem extends ClickToLinkBlockItem {
	public static final int MAX_DISTANCE = 128;

	public RouteLinkBlockItem(Block block, Properties properties) {
		super(block, properties);
	}

	@Override
	public int getMaxDistanceFromSelection() {
		return MAX_DISTANCE;
	}

	/** Create puts "create." in front and .set, .clear, .success and .too_far behind. */
	@Override
	public String getMessageTranslationKey() {
		return "freeform.route_link";
	}

	@Override
	public boolean placeWhenInvalid() {
		return true;
	}

	@Override
	public boolean isValidTarget(LevelAccessor level, BlockPos pos) {
		return RouteLinks.nodeBehind(level, pos) != null;
	}
}
