package dev.freeform.client;

import dev.freeform.Freeform;
import dev.freeform.content.controls.FreeformControls;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** The part of the mod that only runs where there is a screen. */
@Mod(value = Freeform.ID, dist = Dist.CLIENT)
public class FreeformClient {
	public FreeformClient() {
		FreeformPartials.init();
		FreeformControls.registerClient();
	}
}
