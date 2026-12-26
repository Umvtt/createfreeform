package dev.freeform.content.waypoint;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.contraptions.StructureTransform;

import dev.freeform.Freeform;
import dev.freeform.FreeformConfig;
import dev.freeform.api.RouteNode;
import dev.freeform.core.NodeConfig;
import dev.freeform.core.math.NodeSpec;
import dev.freeform.core.math.Route;
import dev.freeform.core.math.V3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A drive or waypoint that knows its neighbours on the route. */
public interface LinkedNode extends RouteNode {
	/** Most blocks between two nodes. */
	static int maxDistance() {
		return FreeformConfig.MAX_DISTANCE.get();
	}

	Links links();

	/** The links changed: save and tell the clients. Server side. */
	void linksChanged();

	Level nodeLevel();

	@Override
	@Nullable
	default BlockPos nextNode() {
		return links().next == null ? null : nodePos().offset(links().next);
	}

	@Override
	@Nullable
	default BlockPos previousNode() {
		return links().previous == null ? null : nodePos().offset(links().previous);
	}

	@Override
	default List<Vec3> railPoints() {
		return links().rail;
	}

	/** Positions relative to this node, so schematics and copies keep working. */
	class Links {
		@Nullable
		private BlockPos next;
		@Nullable
		private BlockPos previous;
		private List<Vec3> rail = List.of();

		public boolean isEmpty() {
			return next == null && previous == null;
		}

		public void write(CompoundTag tag) {
			if (next != null)
				tag.putLong("Next", next.asLong());
			if (previous != null)
				tag.putLong("Previous", previous.asLong());
		}

		public void read(CompoundTag tag) {
			next = tag.contains("Next") ? BlockPos.of(tag.getLong("Next")) : null;
			previous = tag.contains("Previous") ? BlockPos.of(tag.getLong("Previous")) : null;
		}

		public void transform(StructureTransform transform) {
			if (next != null)
				next = transform.applyWithoutOffset(next);
			if (previous != null)
				previous = transform.applyWithoutOffset(previous);
		}

		/** Client side. True if the rail looks different now. */
		public boolean refreshRail(LinkedNode owner) {
			List<Vec3> fresh = computeRail(owner);
			if (fresh.equals(rail))
				return false;
			rail = fresh;
			return true;
		}

		public AABB bounds(BlockPos pos) {
			AABB box = new AABB(pos);
			for (Vec3 point : rail)
				box = box.minmax(new AABB(pos).move(point.subtract(.5, .5, .5)));
			return box.inflate(1);
		}
	}

	@Nullable
	static LinkedNode at(Level level, @Nullable BlockPos pos) {
		return pos != null && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof LinkedNode node ? node : null;
	}

	/** Null if the link is fine, otherwise what is wrong with it. */
	@Nullable
	static Component checkLink(LinkedNode from, LinkedNode to) {
		if (from == to || from.nodePos().equals(to.nodePos()))
			return Freeform.text("waypoint.same");
		if (!from.nodePos().closerThan(to.nodePos(), maxDistance() + 0.5))
			return Freeform.text("waypoint.too_far", maxDistance());
		// Only its own drive may close a circle. Otherwise the route would have no start, or two.
		boolean closes = to instanceof RouteStart;
		LinkedNode walk = from;
		for (int i = 0; i < 1024 && walk != null; i++) {
			if (walk.nodePos().equals(to.nodePos()))
				return closes ? null : Freeform.text("waypoint.circle");
			if (walk instanceof RouteStart)
				break;
			walk = at(from.nodeLevel(), walk.previousNode());
		}
		return closes ? Freeform.text("waypoint.other_drive") : null;
	}

	/** Links two nodes by position, for code that has no item in hand. Null if it worked, otherwise what is wrong. */
	@Nullable
	static Component link(Level level, BlockPos from, BlockPos to) {
		LinkedNode first = at(level, from);
		LinkedNode second = at(level, to);
		if (first == null || second == null)
			return Freeform.text("goggles.no_drive");
		Component problem = checkLink(first, second);
		if (problem == null)
			link(first, second);
		return problem;
	}

	/** Makes {@code to} the node after {@code from}. Old links of both that this replaces are cut on both ends. */
	static void link(LinkedNode from, LinkedNode to) {
		Level level = from.nodeLevel();
		LinkedNode oldNext = at(level, from.nextNode());
		if (oldNext != null && oldNext != to) {
			oldNext.links().previous = null;
			oldNext.linksChanged();
		}
		LinkedNode oldPrevious = at(level, to.previousNode());
		if (oldPrevious != null && oldPrevious != from) {
			oldPrevious.links().next = null;
			oldPrevious.linksChanged();
		}
		from.links().next = to.nodePos().subtract(from.nodePos());
		to.links().previous = from.nodePos().subtract(to.nodePos());
		from.linksChanged();
		to.linksChanged();
	}

	/** Puts a new node after {@code from}, before the node that came next until now. */
	static void insert(LinkedNode from, LinkedNode added) {
		LinkedNode after = at(from.nodeLevel(), from.nextNode());
		link(from, added);
		if (after != null && after != added && checkLink(added, after) == null)
			link(added, after);
	}

	/** The node is being broken. Its neighbours join up if they are close enough. */
	static void remove(LinkedNode node) {
		Level level = node.nodeLevel();
		LinkedNode before = at(level, node.previousNode());
		LinkedNode after = at(level, node.nextNode());
		if (before != null && node.nodePos().equals(before.nextNode())) {
			before.links().next = null;
			before.linksChanged();
		}
		if (after != null && node.nodePos().equals(after.previousNode())) {
			after.links().previous = null;
			after.linksChanged();
		}
		if (before != null && after != null && before != after && !(node instanceof RouteStart)
			&& checkLink(before, after) == null)
			link(before, after);
	}

	/** Marks the block that starts a route. */
	interface RouteStart {}

	/**
	 * The path of the pivot along the leg after {@code node}, moved to the foot of the carriage so the rail meets the
	 * blocks.
	 */
	private static List<Vec3> computeRail(LinkedNode node) {
		Level level = node.nodeLevel();
		LinkedNode next = at(level, node.nextNode());
		if (next == null || next == node)
			return List.of();
		LinkedNode before = at(level, node.previousNode());
		LinkedNode after = at(level, next.nextNode());
		List<NodeSpec> specs = new ArrayList<>();
		if (before != null)
			specs.add(NodeConfig.read(level, before));
		int leg = specs.size();
		specs.add(NodeConfig.read(level, node));
		specs.add(NodeConfig.read(level, next));
		if (after != null)
			specs.add(NodeConfig.read(level, after));
		Route route = new Route(specs, false);
		for (Route.Segment segment : route.segments()) {
			if (segment.spot() || segment.from() != leg)
				continue;
			List<Vec3> points = new ArrayList<>();
			List<V3> path = segment.curve().points();
			Vec3 startFoot = foot(node.carriageSide());
			Vec3 endFoot = foot(next.carriageSide());
			V3 first = path.get(0);
			double walked = 0;
			double length = Math.max(segment.curve().length(), 1e-6);
			V3 last = first;
			BlockPos origin = node.nodePos();
			for (V3 point : path) {
				walked += point.distance(last);
				last = point;
				Vec3 foot = startFoot.lerp(endFoot, walked / length);
				points.add(new Vec3(point.x() - origin.getX() + .5 + foot.x, point.y() - origin.getY() + .5 + foot.y,
					point.z() - origin.getZ() + .5 + foot.z));
			}
			return List.copyOf(points);
		}
		return List.of();
	}

	private static Vec3 foot(Direction side) {
		return Vec3.atLowerCornerOf(side.getNormal()).scale(-.5);
	}
}
