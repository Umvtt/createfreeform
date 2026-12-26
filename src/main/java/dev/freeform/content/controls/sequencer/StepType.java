package dev.freeform.content.controls.sequencer;

import java.util.Locale;

/** The kinds of steps. Free of Minecraft classes, like {@link SequenceRunner}. */
public enum StepType {
	GO_TO,
	NEXT_STOP,
	PREVIOUS_STOP,
	/** Value: ticks. */
	WAIT(1, 12000, 100, 20),
	AWAIT_REDSTONE,
	/** Value: how many times to jump to the top, 0 is forever. */
	REPEAT(0, 100, 0, 5),
	END;

	public final boolean hasValue;
	public final int minValue;
	public final int maxValue;
	public final int defaultValue;
	public final int shiftStep;

	StepType() {
		this(false, 0, 0, 0, 1);
	}

	StepType(int minValue, int maxValue, int defaultValue, int shiftStep) {
		this(true, minValue, maxValue, defaultValue, shiftStep);
	}

	StepType(boolean hasValue, int minValue, int maxValue, int defaultValue, int shiftStep) {
		this.hasValue = hasValue;
		this.minValue = minValue;
		this.maxValue = maxValue;
		this.defaultValue = defaultValue;
		this.shiftStep = shiftStep;
	}

	/** Used in text keys. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public int clamp(int value) {
		return Math.max(minValue, Math.min(maxValue, value));
	}

	/** How far one notch of the mouse wheel goes. Waiting times below a second go tick by tick, as in Create. */
	public int scrollStep(int value, boolean forward, boolean shift) {
		if (this != WAIT)
			return shift ? shiftStep : 1;
		if (!forward)
			value--;
		if (value < 20)
			return shift ? 20 : 1;
		return shift ? 100 : 20;
	}

	public String formatValue(int value) {
		return switch (this) {
		case WAIT -> value >= 20 ? value / 20 + "s" : value + "t";
		case REPEAT -> value == 0 ? "\u221e" : value + "x";
		default -> "";
		};
	}
}
