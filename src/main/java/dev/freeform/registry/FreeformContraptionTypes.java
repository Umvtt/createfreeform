package dev.freeform.registry;

import com.simibubi.create.api.contraption.ContraptionType;
import com.simibubi.create.api.registry.CreateRegistries;

import dev.freeform.Freeform;
import dev.freeform.content.contraption.FreeformContraption;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class FreeformContraptionTypes {
	private static final DeferredRegister<ContraptionType> TYPES =
		DeferredRegister.create(CreateRegistries.CONTRAPTION_TYPE, Freeform.ID);

	public static final DeferredHolder<ContraptionType, ContraptionType> FREEFORM =
		TYPES.register("freeform", () -> new ContraptionType(FreeformContraption::new));

	public static void register(IEventBus modBus) {
		TYPES.register(modBus);
	}
}
