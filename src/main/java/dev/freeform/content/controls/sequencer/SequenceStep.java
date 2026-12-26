package dev.freeform.content.controls.sequencer;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import dev.freeform.api.RouteStop;
import dev.freeform.content.module.StopModuleBlockEntity;
import io.netty.buffer.ByteBuf;
import net.createmod.catnip.codecs.stream.CatnipStreamCodecBuilders;
import net.createmod.catnip.codecs.stream.CatnipStreamCodecs;
import net.createmod.catnip.nbt.NBTHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringUtil;

/**
 * One row of the program. The constructor corrects bad values, so a step from the network or from a file is safe to use.
 *
 * @param value      ticks for WAIT, number of times for REPEAT, otherwise 0
 * @param stopName   name of the stop for GO_TO, empty if none was picked
 * @param stopOffset position of that stop seen from the sequencer
 */
public record SequenceStep(StepType type, int value, String stopName, @Nullable BlockPos stopOffset) {
	public static final int MAX_STEPS = 12;
	public static final int MAX_NAME_LENGTH = StopModuleBlockEntity.MAX_NAME_LENGTH;

	private static final StreamCodec<ByteBuf, StepType> TYPE_CODEC = CatnipStreamCodecBuilders.ofEnum(StepType.class);
	public static final StreamCodec<ByteBuf, SequenceStep> STREAM_CODEC = StreamCodec.composite(
		TYPE_CODEC, SequenceStep::type,
		ByteBufCodecs.VAR_INT, SequenceStep::value,
		ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH), SequenceStep::stopName,
		CatnipStreamCodecs.NULLABLE_BLOCK_POS, SequenceStep::stopOffset,
		SequenceStep::new);

	public SequenceStep {
		value = type.clamp(value);
		stopName = type == StepType.GO_TO ? cleanName(stopName) : "";
		stopOffset = type == StepType.GO_TO && stopOffset != null ? stopOffset.immutable() : null;
	}

	public static SequenceStep of(StepType type) {
		return new SequenceStep(type, type.defaultValue, "", null);
	}

	/** @param stops all stops of the route */
	public static SequenceStep goTo(RouteStop stop, List<RouteStop> stops, BlockPos sequencerPos) {
		// A stop without a name shows its place in the list, which can be another one tomorrow
		boolean numbered = stop.name()
			.equals(String.valueOf(stops.indexOf(stop) + 1));
		return new SequenceStep(StepType.GO_TO, 0, numbered ? "" : stop.name(), stop.pos()
			.subtract(sequencerPos));
	}

	/** For stops that have a name. */
	public static SequenceStep goTo(RouteStop stop, BlockPos sequencerPos) {
		return goTo(stop, List.of(), sequencerPos);
	}

	public SequenceStep withValue(int newValue) {
		return new SequenceStep(type, newValue, stopName, stopOffset);
	}

	private static String cleanName(String name) {
		String clean = StringUtil.filterText(name)
			.strip();
		return clean.length() > MAX_NAME_LENGTH ? clean.substring(0, MAX_NAME_LENGTH) : clean;
	}

	/** Looks for the stop by position, so it may be renamed, then by name, so it may be moved. */
	@Nullable
	public RouteStop findStop(List<RouteStop> stops, BlockPos sequencerPos) {
		if (stopOffset != null) {
			BlockPos stopPos = sequencerPos.offset(stopOffset);
			for (RouteStop stop : stops)
				if (stop.pos()
					.equals(stopPos))
					return stop;
		}
		if (!stopName.isEmpty())
			for (RouteStop stop : stops)
				if (cleanName(stop.name()).equals(stopName))
					return stop;
		return null;
	}

	/** Cuts everything after the first END, and adds an END if there is room for it. */
	public static List<SequenceStep> tidy(List<SequenceStep> steps) {
		List<SequenceStep> result = new ArrayList<>();
		for (SequenceStep step : steps) {
			if (result.size() == MAX_STEPS)
				return List.copyOf(result);
			result.add(step);
			if (step.type == StepType.END)
				return List.copyOf(result);
		}
		if (result.size() < MAX_STEPS)
			result.add(of(StepType.END));
		return List.copyOf(result);
	}

	public CompoundTag write() {
		CompoundTag tag = new CompoundTag();
		NBTHelper.writeEnum(tag, "Type", type);
		if (type.hasValue)
			tag.putInt("Value", value);
		if (!stopName.isEmpty())
			tag.putString("Stop", stopName);
		if (stopOffset != null)
			tag.put("Offset", NbtUtils.writeBlockPos(stopOffset));
		return tag;
	}

	public static SequenceStep read(CompoundTag tag) {
		return new SequenceStep(NBTHelper.readEnum(tag, "Type", StepType.class), tag.getInt("Value"),
			tag.getString("Stop"), NbtUtils.readBlockPos(tag, "Offset")
				.orElse(null));
	}

	public static ListTag writeAll(List<SequenceStep> steps) {
		ListTag list = new ListTag();
		for (SequenceStep step : steps)
			list.add(step.write());
		return list;
	}

	public static List<SequenceStep> readAll(ListTag list) {
		List<SequenceStep> steps = new ArrayList<>();
		for (int i = 0; i < Math.min(list.size(), MAX_STEPS); i++)
			steps.add(read(list.getCompound(i)));
		return tidy(steps);
	}
}
