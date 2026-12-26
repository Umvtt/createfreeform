package dev.freeform.content.controls.sequencer;

import java.util.Locale;

public enum StartMode {
	/** A redstone pulse runs the list once. */
	ON_PULSE,
	/** Starts over as long as there is a signal. */
	WHILE_POWERED,
	/** Starts by itself and starts over. */
	ALWAYS;

	/** Used in text keys. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
