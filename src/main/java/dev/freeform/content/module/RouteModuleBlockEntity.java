package dev.freeform.content.module;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;

import dev.freeform.api.NodeModule;
import dev.freeform.api.NodeSettings;
import dev.freeform.api.RouteNode;
import dev.freeform.content.controls.ControlsLang;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Base of all modules. Subclasses add a scroll box, their effect on the node, and a line for the goggles. */
public abstract class RouteModuleBlockEntity extends SmartBlockEntity implements NodeModule, IHaveGoggleInformation {

	/** Client side: the hand or slider on top, in degrees or pixels. */
	private final LerpedFloat hand = LerpedFloat.linear();
	private boolean handSet;

	protected RouteModuleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	/** A printed schematic can bring the switches along as they were when it was saved. */
	@Override
	public void initialize() {
		super.initialize();
		if (level != null && !level.isClientSide)
			refreshState();
	}

	/** Server side. Brings the block state in line with what is really going on. */
	protected void refreshState() {
		setPowered(RouteModuleBlock.hasSignal(getBlockState(), level, worldPosition));
	}

	protected void setPowered(boolean powered) {
		if (level != null && getBlockState().getValue(RouteModuleBlock.POWERED) != powered)
			level.setBlockAndUpdate(worldPosition, getBlockState().setValue(RouteModuleBlock.POWERED, powered));
	}

	/** The key of why this module can't do anything at this node, or null if it can. */
	@Nullable
	protected String uselessBecause(RouteNode node) {
		return null;
	}

	/** Where the hand or slider should be for the present setting. */
	protected float handTarget() {
		return 0;
	}

	public float hand(float partialTicks) {
		return hand.getValue(partialTicks);
	}

	@Override
	public void tick() {
		super.tick();
		if (level == null || !level.isClientSide)
			return;
		if (!handSet) {
			hand.startWithValue(handTarget());
			handSet = true;
		}
		hand.chase(handTarget(), .3f, Chaser.EXP);
		hand.tickChaser();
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
		if (level != null && level.getBlockEntity(attachedNode()) instanceof RouteNode node) {
			String problem = uselessBecause(node);
			if (problem != null)
				ControlsLang.translate("module.useless." + problem)
					.style(ChatFormatting.GOLD)
					.forGoggles(tooltip, 1);
		} else
			ControlsLang.translate("module.no_node")
				.style(ChatFormatting.RED)
				.forGoggles(tooltip, 1);
		return true;
	}
}
