package dev.freeform.content.module;

import java.util.List;

import com.simibubi.create.content.redstone.diodes.BrassDiodeScrollValueBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;

import dev.freeform.api.NodeSettings;
import dev.freeform.content.controls.ControlsLang;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps the build at the node for a while. Same box as on Create's Pulse Repeater. */
public class WaitModuleBlockEntity extends RouteModuleBlockEntity {
	private ScrollValueBehaviour ticks;

	public WaitModuleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
		ticks = new BrassDiodeScrollValueBehaviour(ControlsLang.component("module.wait.label"), this,
			new ModuleValueSlot()).between(2, 60 * 20 * 60)
				.withFormatter(WaitModuleBlockEntity::formatTicks);
		ticks.value = 3 * 20;
		behaviours.add(ticks);
	}

	public static String formatTicks(int ticks) {
		if (ticks < 20 || ticks % 20 != 0)
			return ticks + "t";
		if (ticks < 60 * 20)
			return ticks / 20 + "s";
		return ticks / (60 * 20) + "m";
	}

	@Override
	protected void contributeSettings(NodeSettings settings) {
		settings.waitTicks(ticks.getValue());
	}

	/** Like a clock: the seconds, or the minutes from one minute on. */
	@Override
	protected float handTarget() {
		float seconds = ticks.getValue() / 20f;
		return -6 * (seconds < 60 ? seconds : seconds / 60);
	}

	@Override
	protected Component describe() {
		return ControlsLang.component("module.wait.description", ticks.formatValue());
	}
}
