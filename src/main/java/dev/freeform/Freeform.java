package dev.freeform;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;

import dev.freeform.content.controls.FreeformControls;
import dev.freeform.registry.FreeformBlockEntities;
import dev.freeform.registry.FreeformBlocks;
import dev.freeform.registry.FreeformContraptionTypes;
import dev.freeform.registry.FreeformEntityTypes;
import dev.freeform.registry.FreeformTabs;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

@Mod(Freeform.ID)
public class Freeform {
	/** Also in gradle.properties. */
	public static final String ID = "freeform";
	public static final String NAME = "Create: Freeform";

	public static final Logger LOGGER = LogUtils.getLogger();

	/** Every block, item and block entity of the mod is registered through this. */
	public static final CreateRegistrate REGISTRATE = CreateRegistrate.create(ID)
		// Our own tab lists the items. Registrate would add them to the search tab a second time, and that stops the game.
		.defaultCreativeTab((ResourceKey<CreativeModeTab>) null)
		.setTooltipModifierFactory(item -> new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE)
			.andThen(TooltipModifier.mapNull(KineticStats.create(item))));

	public Freeform(IEventBus modBus, ModContainer container) {
		container.registerConfig(ModConfig.Type.SERVER, FreeformConfig.SPEC);
		REGISTRATE.registerEventListeners(modBus);
		FreeformTabs.register(modBus);
		REGISTRATE.setCreativeTab(FreeformTabs.MAIN);
		FreeformContraptionTypes.register(modBus);
		FreeformBlocks.register();
		FreeformBlockEntities.register();
		FreeformEntityTypes.register();
		FreeformControls.register();
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(ID, path);
	}

	/** Text key {@code freeform.<key>}. */
	public static MutableComponent text(String key, Object... args) {
		return Component.translatable(ID + "." + key, args);
	}
}
