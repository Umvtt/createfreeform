package dev.freeform.content.controls.panel;

import java.util.List;

import dev.freeform.content.controls.ControlsLang;
import io.netty.buffer.ByteBuf;
import net.createmod.catnip.codecs.stream.CatnipStreamCodecBuilders;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/** What one panel shows and which stop is picked on it. Lives on the client, for placed and for moving panels. */
public class StopSelection {
	private static final int REQUEST_INTERVAL = 20;

	private List<Entry> stops = List.of();
	private int picked;
	private int heading = -1;
	private boolean paused;
	private boolean loaded;
	private long lastRequest = -REQUEST_INTERVAL;

	/** Takes a new list. The picked stop stays picked, also if it moved in the list. */
	public void update(List<Entry> newStops, int newHeading, boolean newPaused) {
		int node = stops.isEmpty() ? newHeading : getPickedNode();
		stops = newStops;
		heading = newHeading;
		paused = newPaused;
		loaded = true;

		picked = Mth.clamp(picked, 0, Math.max(0, stops.size() - 1));
		for (int i = 0; i < stops.size(); i++)
			if (stops.get(i)
				.node() == node)
				picked = i;
	}

	/** True if another stop is picked now. */
	public boolean scroll(int steps) {
		int before = picked;
		picked = Mth.clamp(picked + steps, 0, Math.max(0, stops.size() - 1));
		return picked != before;
	}

	/** Answers true at most once a second. */
	public boolean shouldRequest(long gameTime) {
		if (Math.abs(gameTime - lastRequest) < REQUEST_INTERVAL)
			return false;
		lastRequest = gameTime;
		return true;
	}

	/** Node index of the picked stop, or -1. */
	public int getPickedNode() {
		return stops.isEmpty() ? -1 : stops.get(picked)
			.node();
	}

	public int getPickedIndex() {
		return picked;
	}

	public int getStopCount() {
		return stops.size();
	}

	public boolean isPaused() {
		return paused;
	}

	/** The build is at the picked stop or on its way there. */
	public boolean isPickedAhead() {
		return stops.isEmpty() || getPickedNode() == heading;
	}

	/** Empty until the first list has arrived. */
	public String getText() {
		if (!loaded)
			return "";
		return stops.isEmpty() ? ControlsLang.component("stop_panel.no_stops")
			.getString()
			: stops.get(picked)
				.name();
	}

	public List<Entry> getStops() {
		return stops;
	}

	/** Name of the stop the build is at or heading for, or empty. */
	public String getHeadingName() {
		for (Entry stop : stops)
			if (stop.node() == heading)
				return stop.name();
		return "";
	}

	public enum Lamp {
		DARK, CALLED, HERE
	}

	/** One stop: its index on the route, its name and what its lamp shows. */
	public record Entry(int node, String name, Lamp lamp) {
		public static final int MAX_NAME_LENGTH = 64;

		public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Entry::node,
			ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH), Entry::name,
			CatnipStreamCodecBuilders.ofEnum(Lamp.class), Entry::lamp,
			Entry::new);
	}
}
