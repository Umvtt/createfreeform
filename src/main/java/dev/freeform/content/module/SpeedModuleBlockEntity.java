package dev.freeform.content.module;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import dev.freeform.api.NodeSettings;
import dev.freeform.api.RouteNode;
import dev.freeform.content.controls.ControlsLang;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Makes the leg that starts at this node slower or faster than the drive turns. Set in steps of 10%. */
public class SpeedModuleBlockEntity extends RouteModuleBlockEntity {
	private SingleRowBehaviour speed;

	public SpeedModuleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
		speed = new SingleRowBehaviour(ControlsLang.component("module.speed.label"),
			ControlsLang.component("module.speed.row"), this, new ModuleValueSlot(), 40, 10, "FreeformSpeed",
			tenths -> tenths * 10 + "%");
		speed.value = 5;
		behaviours.add(speed);
	}

	@Override
	protected void contributeSettings(NodeSettings settings) {
		settings.speedFactor(speed.getValue() / 10f);
	}

	@Nullable
	@Override
	protected String uselessBecause(RouteNode node) {
		return node.nextNode() == null ? "last_point" : null;
	}

	/** 0 is normal, +120 the slowest, -120 the fastest. */
	@Override
	protected float handTarget() {
		int tenths = speed.getValue();
		return tenths <= 10 ? 120 * (10 - tenths) / 9f : -120 * (tenths - 10) / 30f;
	}

	@Override
	protected Component describe() {
		return ControlsLang.component("module.speed.description", speed.formatValue());
	}
}
