package dev.freeform.content.controls.button;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

import dev.freeform.client.render.FreeformGuiTextures.Icon;
import net.createmod.catnip.lang.Lang;

/** What a press on the button does. */
public enum CallButtonMode implements INamedIconOptions {
	CALL_HERE(Icon.GO_TO_STOP),
	NEXT_STOP(AllIcons.I_CONFIG_NEXT),
	PAUSE(Icon.HALT),
	CLEAR_CALLS(Icon.CLEAR_CALLS);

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
