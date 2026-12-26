package dev.freeform.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import dev.freeform.api.NodeModule;
import dev.freeform.api.NodeSettings;
import dev.freeform.api.RouteNode;
import dev.freeform.api.TurnMode;
import dev.freeform.core.math.NodeSpec;
import dev.freeform.core.math.NodeSpec.Turn;
import dev.freeform.core.math.V3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/** Adds up what the modules around a node ask for. */
public class NodeConfig implements NodeSettings {
	private final List<Turn> wayTurns = new ArrayList<>();
	private final List<Turn> spotTurns = new ArrayList<>();
	private int waitTicks;
	private float speedFactor = 1;
	private int smoothTicks = NodeSpec.DEFAULT_SMOOTH;
	private float cornerRadius;
	private String stopName;
	private boolean mayHold;

	@Override
	public void turn(Axis axis, float degrees, TurnMode mode) {
		if (degrees == 0 || !Float.isFinite(degrees))
			return;
		(mode == TurnMode.ON_THE_SPOT ? spotTurns : wayTurns).add(new Turn(axis.ordinal(), degrees));
	}

	@Override
	public void waitTicks(int ticks) {
		waitTicks += Math.max(0, ticks);
	}

	@Override
	public void speedFactor(float factor) {
		speedFactor = Mth.clamp(speedFactor * factor, 0.05f, 8);
	}

	@Override
	public void smoothTicks(int ticks) {
		smoothTicks = Math.max(smoothTicks, Math.max(0, ticks));
	}

	@Override
	public void cornerRadius(float blocks) {
		cornerRadius = Math.max(cornerRadius, blocks);
	}

	@Override
	public void stop(@Nullable String name) {
		if (stopName == null || stopName.isEmpty())
			stopName = name == null ? "" : name;
	}

	/** Runs through the modules stuck to a node. */
	public static void forEachModule(Level level, BlockPos nodePos, Consumer<NodeModule> action) {
		for (Direction side : Direction.values()) {
			BlockPos pos = nodePos.relative(side);
			if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof NodeModule module
				&& nodePos.equals(module.attachedNode()))
				action.accept(module);
		}
	}

	public static NodeSpec read(Level level, RouteNode node) {
		NodeConfig config = new NodeConfig();
		forEachModule(level, node.nodePos(), module -> {
			module.contribute(config);
			config.mayHold |= module.mayHold();
		});
		BlockPos at = node.carriagePos();
		return new NodeSpec(new V3(at.getX(), at.getY(), at.getZ()), List.copyOf(config.wayTurns),
			List.copyOf(config.spotTurns), config.waitTicks, config.speedFactor, config.smoothTicks, config.cornerRadius, config.stopName,
			config.mayHold);
	}
}
