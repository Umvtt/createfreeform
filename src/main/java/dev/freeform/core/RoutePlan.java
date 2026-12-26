package dev.freeform.core;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import dev.freeform.api.RouteStop;
import dev.freeform.core.math.NodeSpec;
import dev.freeform.core.math.NodeSpec.Turn;
import dev.freeform.core.math.Route;
import dev.freeform.core.math.V3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** A route as it was read from the world. The moving build carries its own copy, so nodes may unload behind it. */
public class RoutePlan {
	/** @param pos the drive or waypoint block */
	public record Entry(BlockPos pos, Direction side, NodeSpec spec) {
		public BlockPos carriagePos() {
			return pos.relative(side);
		}
	}

	private final List<Entry> entries;
	private final boolean loop;
	private final Route route;
	private final List<RouteStop> stops = new ArrayList<>();

	public RoutePlan(List<Entry> entries, boolean loop) {
		this.entries = List.copyOf(entries);
		this.loop = loop;
		route = new Route(entries.stream().map(Entry::spec).toList(), loop);
		for (int i = 0; i < entries.size(); i++) {
			Entry entry = entries.get(i);
			if (!entry.spec().isStop())
				continue;
			String name = entry.spec().stopName();
			stops.add(new RouteStop(i, name.isEmpty() ? String.valueOf(stops.size() + 1) : name, entry.pos()));
		}
	}

	public Route route() {
		return route;
	}

	public int size() {
		return entries.size();
	}

	public Entry entry(int node) {
		return entries.get(node);
	}

	List<Entry> entriesFrom(int node) {
		return entries.subList(node, entries.size());
	}

	public List<RouteStop> stops() {
		return stops;
	}

	public boolean isLoop() {
		return route.isLoop();
	}

	/** The index of a drive or waypoint, or -1. */
	public int indexOf(@Nullable BlockPos nodePos) {
		for (int i = 0; i < entries.size(); i++)
			if (entries.get(i).pos().equals(nodePos))
				return i;
		return -1;
	}

	public CompoundTag write() {
		CompoundTag tag = new CompoundTag();
		tag.putBoolean("Loop", loop);
		ListTag list = new ListTag();
		for (Entry entry : entries) {
			NodeSpec spec = entry.spec();
			CompoundTag node = new CompoundTag();
			node.putLong("Pos", entry.pos().asLong());
			node.putByte("Side", (byte) entry.side().get3DDataValue());
			if (!spec.wayTurns().isEmpty())
				node.put("Way", writeTurns(spec.wayTurns()));
			if (!spec.spotTurns().isEmpty())
				node.put("Spot", writeTurns(spec.spotTurns()));
			if (spec.waitTicks() > 0)
				node.putInt("Wait", spec.waitTicks());
			if (spec.speedFactor() != 1)
				node.putFloat("Speed", spec.speedFactor());
			if (spec.smoothTicks() != NodeSpec.DEFAULT_SMOOTH)
				node.putInt("Smooth", spec.smoothTicks());
			if (spec.cornerRadius() > 0)
				node.putFloat("Corner", spec.cornerRadius());
			if (spec.stopName() != null)
				node.putString("Stop", spec.stopName());
			if (spec.mayHold())
				node.putBoolean("Hold", true);
			list.add(node);
		}
		tag.put("Nodes", list);
		return tag;
	}

	/** Null if the tag holds no usable route. */
	@Nullable
	public static RoutePlan read(CompoundTag tag) {
		ListTag list = tag.getList("Nodes", Tag.TAG_COMPOUND);
		if (list.size() < 2)
			return null;
		List<Entry> entries = new ArrayList<>();
		for (int i = 0; i < list.size(); i++) {
			CompoundTag node = list.getCompound(i);
			BlockPos pos = BlockPos.of(node.getLong("Pos"));
			Direction side = Direction.from3DDataValue(node.getByte("Side"));
			BlockPos at = pos.relative(side);
			entries.add(new Entry(pos, side, new NodeSpec(new V3(at.getX(), at.getY(), at.getZ()),
				readTurns(node.getList("Way", Tag.TAG_COMPOUND)), readTurns(node.getList("Spot", Tag.TAG_COMPOUND)),
				node.getInt("Wait"), node.contains("Speed") ? node.getFloat("Speed") : 1,
				node.contains("Smooth") ? node.getInt("Smooth") : NodeSpec.DEFAULT_SMOOTH, node.getFloat("Corner"),
				node.contains("Stop") ? node.getString("Stop") : null, node.getBoolean("Hold"))));
		}
		return new RoutePlan(entries, tag.getBoolean("Loop"));
	}

	private static ListTag writeTurns(List<Turn> turns) {
		ListTag list = new ListTag();
		for (Turn turn : turns) {
			CompoundTag tag = new CompoundTag();
			tag.putByte("Axis", (byte) turn.axis());
			tag.putFloat("Degrees", turn.degrees());
			list.add(tag);
		}
		return list;
	}

	private static List<Turn> readTurns(ListTag list) {
		List<Turn> turns = new ArrayList<>();
		for (int i = 0; i < list.size(); i++) {
			CompoundTag tag = list.getCompound(i);
			turns.add(new Turn(tag.getByte("Axis"), tag.getFloat("Degrees")));
		}
		return List.copyOf(turns);
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof RoutePlan plan && plan.loop == loop && plan.entries.equals(entries);
	}

	@Override
	public int hashCode() {
		return entries.hashCode();
	}
}
