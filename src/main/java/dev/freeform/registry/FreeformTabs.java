package dev.freeform.registry;

import com.tterrag.registrate.util.entry.RegistryEntry;

import dev.freeform.Freeform;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class FreeformTabs {
	private static final DeferredRegister<CreativeModeTab> TABS =
		DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Freeform.ID);

	public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main",
		() -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.freeform"))
			.icon(FreeformTabs::icon)
			.displayItems((params, output) -> {
				for (RegistryEntry<Item, Item> entry : Freeform.REGISTRATE.getAll(Registries.ITEM))
					output.accept(entry.get());
			})
			.build());

	private static ItemStack icon() {
		Item drive = BuiltInRegistries.ITEM.get(Freeform.id("route_drive"));
		return new ItemStack(drive == Items.AIR ? Items.COMPASS : drive);
	}

	public static void register(IEventBus modBus) {
		TABS.register(modBus);
	}
}
