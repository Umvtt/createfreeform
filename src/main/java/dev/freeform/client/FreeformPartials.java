package dev.freeform.client;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.freeform.Freeform;

/** Moving parts that are drawn apart from their block. Pivots and axes: docs/LOOKS.md. */
public final class FreeformPartials {
	public static final PartialModel
		ROUTE_DRIVE_WHEEL = block("route_drive/wheel"),
		TURN_MODULE_HAND = block("turn_module/hand"),
		WAIT_MODULE_HAND = block("wait_module/hand"),
		SPEED_MODULE_HAND = block("speed_module/hand"),
		CURVE_MODULE_SLIDER = block("curve_module/slider"),
		ROUTE_SEQUENCER_DRUM = block("route_sequencer/drum");

	private FreeformPartials() {}

	private static PartialModel block(String path) {
		return PartialModel.of(Freeform.id("block/" + path));
	}

	/** Call from the client-only mod constructor. Models that are first named after the game has asked for them stay unloaded. */
	public static void init() {
		// loads the class, and with it the fields above
	}
}
