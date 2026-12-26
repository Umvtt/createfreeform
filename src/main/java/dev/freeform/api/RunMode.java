package dev.freeform.api;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** What a route does by itself while its drive is turning. */
public enum RunMode implements INamedIconOptions {
	/** End to end and back again. A closed loop keeps going round. */
	CONTINUOUS(AllIcons.I_REFRESH, "continuous"),
	/** One redstone pulse on the drive sends the build to the next stop. */
	STEP(AllIcons.I_PLAY, "step"),
	/** Only goes where it is called. */
	ON_CALL(AllIcons.I_TARGET, "on_call");

	private final AllIcons icon;
	private final String key;

	RunMode(AllIcons icon, String key) {
		this.icon = icon;
		this.key = "freeform.run_mode." + key;
	}

	@Override
	public AllIcons getIcon() {
		return icon;
	}

	@Override
	public String getTranslationKey() {
		return key;
	}
}
