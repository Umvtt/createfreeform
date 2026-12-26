package dev.freeform.client.controls;

import net.minecraft.client.gui.Font;

class ScreenText {
	/** Cuts a text that is too wide for its field. */
	static String fit(Font font, String text, int width) {
		if (font.width(text) <= width)
			return text;
		return font.plainSubstrByWidth(text, width - font.width("...")) + "...";
	}
}
