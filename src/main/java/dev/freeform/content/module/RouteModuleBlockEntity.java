package dev.freeform.content.module;

import java.util.List;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;

import dev.freeform.api.NodeModule;
import dev.freeform.api.NodeSettings;
import dev.freeform.api.RouteNode;
import dev.freeform.content.controls.ControlsLang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Base of all modules. Subclasses add a scroll box, their effect on the node, and a line for the goggles. */
public abstract class RouteModuleBlockEntity extends SmartBlockEntity implements NodeModule, IHaveGoggleInformation {

	protected RouteModuleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	protected Direction side() {
		return getBlockState().getValue(RouteModuleBlock.FACING);
	}

	@Override
	public BlockPos attachedNode() {
		return RouteModuleBlock.nodePos(getBlockState(), worldPosition);
	}

	/** False while redstone has switched this module off. */
	public boolean isEnabled() {
		return !getBlockState().getValue(RouteModuleBlock.POWERED);
	}

	@Override
	public final void contribute(NodeSettings settings) {
		if (isEnabled())
			contributeSettings(settings);
	}

	protected void contributeSettings(NodeSettings settings) {}

	/** One line in plain words on what this module does with its present setting. */
	protected abstract Component describe();

	@Override
	public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
		ControlsLang.builder()
			.add(getBlockState().getBlock()
				.getName())
			.forGoggles(tooltip);
		ControlsLang.builder()
			.add(describe())
			.style(ChatFormatting.GRAY)
			.forGoggles(tooltip, 1);
		if (!isEnabled())
			ControlsLang.translate("module.switched_off")
				.style(ChatFormatting.GOLD)
				.forGoggles(tooltip, 1);
		if (level != null && !(level.getBlockEntity(attachedNode()) instanceof RouteNode))
			ControlsLang.translate("module.no_node")
				.style(ChatFormatting.RED)
				.forGoggles(tooltip, 1);
		return true;
	}
}
