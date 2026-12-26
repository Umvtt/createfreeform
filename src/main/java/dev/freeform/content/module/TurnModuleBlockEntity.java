package dev.freeform.content.module;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import dev.freeform.api.NodeSettings;
import dev.freeform.api.RouteNode;
import dev.freeform.content.controls.ControlsLang;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Turns the build about the axis of the side it sits on. */
public class TurnModuleBlockEntity extends RouteModuleBlockEntity implements TransformableBlockEntity {
	private TurnScrollBehaviour turn;

	public TurnModuleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
		turn = new TurnScrollBehaviour(ControlsLang.component("module.turn.label"), this, new ModuleValueSlot());
		turn.value = 90;
		behaviours.add(turn);
	}

	/** Counter-clockwise seen from the positive end of the axis, as the route wants it. */
	public static float worldDegrees(Direction side, int degrees, boolean clockwise) {
		boolean seenFromPositiveEnd = side.getAxisDirection() == AxisDirection.POSITIVE;
		return clockwise == seenFromPositiveEnd ? -degrees : degrees;
	}

	@Override
	protected void contributeSettings(NodeSettings settings) {
		if (turn.getValue() != 0)
			settings.turn(side().getAxis(), worldDegrees(side(), turn.getValue(), turn.isClockwise()), turn.mode());
	}

	@Nullable
	@Override
	protected String uselessBecause(RouteNode node) {
		return node.previousNode() == null ? "first_point" : null;
	}

	/** A mirrored build has to turn the other way as well. */
	@Override
	public void transform(BlockEntity blockEntity, StructureTransform transform) {
		if (transform.mirror != null && transform.mirror != Mirror.NONE)
			turn.flipDirection();
	}

	/** The hand turns as far as the build will, seen from the front. */
	@Override
	protected float handTarget() {
		return turn.isClockwise() ? -turn.getValue() : turn.getValue();
	}

	@Override
	protected Component describe() {
		return ControlsLang.component("module.turn.description", turn.formatValue(),
			ControlsLang.component(turn.rowKey() + ".sentence"));
	}
}
