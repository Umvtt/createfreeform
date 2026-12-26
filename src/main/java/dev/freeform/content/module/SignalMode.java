package dev.freeform.content.module;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

public enum SignalMode implements INamedIconOptions {
	WHILE_RESTING(AllIcons.I_ACTIVE, true),
	PULSE(AllIcons.I_PASSIVE, true),
	HOLD_UNTIL_POWERED(AllIcons.I_PLAY, false),
	HOLD_WHILE_POWERED(AllIcons.I_PAUSE, false);

	private final AllIcons icon;
	/** True if the module gives a signal, false if it listens to one. */
	public final boolean output;

	SignalMode(AllIcons icon, boolean output) {
		this.icon = icon;
		this.output = output;
	}

	@Override
	public AllIcons getIcon() {
		return icon;
	}

	@Override
	public String getTranslationKey() {
		return "freeform.module.signal." + net.createmod.catnip.lang.Lang.asId(name());
	}
}
