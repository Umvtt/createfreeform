package dev.freeform.api;

/** What a route does by itself while its drive is turning. */
public enum RunMode {
	/** End to end and back again. A closed loop keeps going round. */
	CONTINUOUS,
	/** One redstone pulse on the drive sends the build to the next stop. */
	STEP,
	/** Only goes where it is called. */
	ON_CALL
}
