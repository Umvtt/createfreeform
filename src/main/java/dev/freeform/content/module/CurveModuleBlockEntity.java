package dev.freeform.content.module;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import dev.freeform.api.NodeSettings;
import dev.freeform.api.RouteNode;
import dev.freeform.content.controls.ControlsLang;
import dev.freeform.core.NodeConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Rounds the corner at this node. */
public class CurveModuleBlockEntity extends RouteModuleBlockEntity {
	private SingleRowBehaviour radius;

	public CurveModuleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
		radius = new SingleRowBehaviour(ControlsLang.component("module.curve.label"),
			ControlsLang.component("module.curve.row"), this, new ModuleValueSlot(), 32, 8, "FreeformCurve",
			Integer::toString);
		radius.value = 3;
		behaviours.add(radius);
	}

	@Override
	protected void contributeSettings(NodeSettings settings) {
		settings.cornerRadius(radius.getValue());
	}

	@Nullable
	@Override
	protected String uselessBecause(RouteNode node) {
		if (node.previousNode() == null || node.nextNode() == null)
			return "no_corner";
		return level != null && NodeConfig.read(level, node)
			.isExact() ? "exact_point" : null;
	}

	/** From -2 pixels for the largest radius to 2 for the smallest. */
	@Override
	protected float handTarget() {
		return 2 - 4 * (radius.getValue() - 1) / 31f;
	}

	@Override
	protected Component describe() {
		return ControlsLang.component("module.curve.description", radius.getValue());
	}
}
