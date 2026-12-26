package dev.freeform.content.waypoint;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.redstone.displayLink.ClickToLinkBlockItem;

import dev.freeform.Freeform;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;

/**
 * Click a node to pick it, then place waypoints one after another: each links to the one before. Clicking an existing
 * node links to that one instead, and clicking the drive closes a loop.
 */
public class WaypointItem extends ClickToLinkBlockItem {
	public WaypointItem(Block block, Properties properties) {
		super(block, properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null)
			return InteractionResult.FAIL;
		Level level = context.getLevel();
		BlockPos clicked = context.getClickedPos();
		ItemStack stack = context.getItemInHand();
		LinkedNode clickedNode = LinkedNode.at(level, clicked);
		LinkedNode selected = selected(level, stack);

		if (player.isShiftKeyDown() && stack.has(AllDataComponents.CLICK_TO_LINK_DATA)) {
			if (!level.isClientSide)
				clear(player, stack);
			return InteractionResult.SUCCESS;
		}

		if (clickedNode != null) {
			if (level.isClientSide)
				return InteractionResult.SUCCESS;
			if (selected == null) {
				select(stack, level, clicked);
				tell(player, Freeform.text("waypoint.selected"));
				return InteractionResult.SUCCESS;
			}
			if (selected == clickedNode) {
				clear(player, stack);
				return InteractionResult.SUCCESS;
			}
			Component problem = LinkedNode.checkLink(selected, clickedNode);
			if (problem != null)
				return deny(player, problem);
			LinkedNode.link(selected, clickedNode);
			stack.remove(AllDataComponents.CLICK_TO_LINK_DATA);
			tell(player, Freeform.text(clickedNode instanceof LinkedNode.RouteStart ? "waypoint.loop" : "waypoint.linked")
				.withStyle(ChatFormatting.GREEN));
			return InteractionResult.SUCCESS;
		}

		BlockPlaceContext placement = new BlockPlaceContext(context);
		BlockPos placed = placement.getClickedPos();
		if (selected != null && !selected.nodePos().closerThan(placed, LinkedNode.maxDistance() + 0.5)) {
			if (level.isClientSide)
				return InteractionResult.FAIL;
			return deny(player, Freeform.text("waypoint.too_far", LinkedNode.maxDistance()));
		}
		// A creative player keeps the same stack, so what is written on it must not end up in the block.
		InteractionResult result = place(placement);
		if (level.isClientSide || !result.consumesAction())
			return result;
		LinkedNode added = LinkedNode.at(level, placed);
		if (added == null)
			return result;
		if (selected != null)
			LinkedNode.insert(selected, added);
		if (!stack.isEmpty())
			select(stack, level, placed);
		tell(player, Freeform.text(selected == null ? "waypoint.placed" : "waypoint.linked")
			.withStyle(ChatFormatting.GREEN));
		return result;
	}

	private static LinkedNode selected(Level level, ItemStack stack) {
		ClickToLinkData data = stack.get(AllDataComponents.CLICK_TO_LINK_DATA);
		if (data == null || !data.selectedDim().equals(level.dimension().location()))
			return null;
		return LinkedNode.at(level, data.selectedPos());
	}

	private static void select(ItemStack stack, Level level, BlockPos pos) {
		stack.set(AllDataComponents.CLICK_TO_LINK_DATA, new ClickToLinkData(pos.immutable(), level.dimension().location()));
	}

	private static void clear(Player player, ItemStack stack) {
		stack.remove(AllDataComponents.CLICK_TO_LINK_DATA);
		tell(player, Freeform.text("waypoint.cleared"));
	}

	private static InteractionResult deny(Player player, Component problem) {
		AllSoundEvents.DENY.playOnServer(player.level(), player.blockPosition());
		tell(player, problem.copy().withStyle(ChatFormatting.RED));
		return InteractionResult.FAIL;
	}

	private static void tell(Player player, Component message) {
		player.displayClientMessage(message, true);
	}

	@Override
	public int getMaxDistanceFromSelection() {
		return LinkedNode.maxDistance();
	}

	@Override
	public String getMessageTranslationKey() {
		return "freeform.waypoint";
	}

	@Override
	public boolean isValidTarget(LevelAccessor level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof LinkedNode;
	}
}
