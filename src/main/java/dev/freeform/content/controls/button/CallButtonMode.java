package dev.freeform.content.controls.button;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

import net.createmod.catnip.lang.Lang;

/** What a press on the button does. */
public enum CallButtonMode implements INamedIconOptions {
	CALL_HERE(AllIcons.I_TARGET),
	NEXT_STOP(AllIcons.I_CONFIG_NEXT),
	PAUSE(AllIcons.I_PAUSE),
	CLEAR_CALLS(AllIcons.I_TRASH);

	private final AllIcons icon;

	CallButtonMode(AllIcons icon) {
		this.icon = icon;
	}

	/** True if the press sends the build somewhere. */
	public boolean isCall() {
		return this == CALL_HERE || this == NEXT_STOP;
	}

	@Override
	public AllIcons getIcon() {
		return icon;
	}

	@Override
	public String getTranslationKey() {
		return "freeform.call_button." + Lang.asId(name());
	}
}
