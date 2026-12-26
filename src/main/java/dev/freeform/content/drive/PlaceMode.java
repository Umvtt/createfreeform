package dev.freeform.content.drive;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** When a build turns back into real blocks. It only can where it stands in line with the grid. */
public enum PlaceMode implements INamedIconOptions {
	/** Wherever it rests with nothing left to do. */
	WHEN_IDLE(AllIcons.I_MOVE_PLACE, "when_idle"),
	/** The same, but only back at the drive. */
	AT_THE_DRIVE(AllIcons.I_MOVE_PLACE_RETURNED, "at_the_drive"),
	NEVER(AllIcons.I_MOVE_NEVER_PLACE, "never");

	private final AllIcons icon;
	private final String key;

	PlaceMode(AllIcons icon, String key) {
		this.icon = icon;
		this.key = "freeform.place_mode." + key;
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
