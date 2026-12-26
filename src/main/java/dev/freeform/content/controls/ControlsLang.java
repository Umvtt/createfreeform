package dev.freeform.content.controls;

import java.util.List;

import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Text of this mod. Keys are written without the "freeform." in front. */
public class ControlsLang {
	public static final String NAMESPACE = "freeform";

	public static LangBuilder builder() {
		return new LangBuilder(NAMESPACE);
	}

	public static LangBuilder translate(String key, Object... args) {
		return builder().translate(key, args);
	}

	public static MutableComponent component(String key, Object... args) {
		return Component.translatable(NAMESPACE + "." + key, args);
	}

	public static List<Component> rows(String prefix, String... keys) {
		return java.util.Arrays.stream(keys)
			.<Component>map(key -> component(prefix + "." + key))
			.toList();
	}
}
