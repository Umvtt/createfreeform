package dev.freeform.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import dev.freeform.Freeform;
import dev.freeform.FreeformConfig;
import dev.freeform.api.RouteNode;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** Walks from the drive along the links and reads every node. */
public class RouteReader {
	/** Exactly one of the two is set. */
	public record Result(@Nullable RoutePlan plan, @Nullable Component problem) {
		static Result problem(String key, Object... args) {
			return new Result(null, Freeform.text("problem." + key, args));
		}
	}

	public static Result read(Level level, BlockPos drivePos) {
		List<RoutePlan.Entry> entries = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		BlockPos pos = drivePos;
		boolean loop = false;
		int maxPoints = FreeformConfig.MAX_POINTS.get();
		while (pos != null) {
			if (!level.isLoaded(pos))
				return Result.problem("not_loaded", pos.getX(), pos.getY(), pos.getZ());
			if (!(level.getBlockEntity(pos) instanceof RouteNode node))
				break;
			if (!seen.add(pos)) {
				loop = pos.equals(drivePos);
				break;
			}
			if (entries.size() >= maxPoints)
				return Result.problem("too_long", maxPoints);
			entries.add(new RoutePlan.Entry(pos.immutable(), node.carriageSide(), NodeConfig.read(level, node)));
			pos = node.nextNode();
		}
		if (entries.size() < 2)
			return Result.problem("no_waypoints");
		return new Result(new RoutePlan(entries, loop), null);
	}
}
