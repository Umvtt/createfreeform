package dev.freeform.registry;

import com.simibubi.create.content.contraptions.render.ContraptionEntityRenderer;
import com.simibubi.create.content.contraptions.render.ContraptionVisual;
import com.simibubi.create.foundation.data.CreateEntityBuilder;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.EntityEntry;

import dev.freeform.Freeform;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import net.minecraft.world.entity.MobCategory;

public class FreeformEntityTypes {
	private static final CreateEntityBuilder<FreeformContraptionEntity, CreateRegistrate> BUILDER = Freeform.REGISTRATE
		.<FreeformContraptionEntity>entity("freeform_contraption", FreeformContraptionEntity::new, MobCategory.MISC)
		.visual(() -> ContraptionVisual::new);

	public static final EntityEntry<FreeformContraptionEntity> FREEFORM_CONTRAPTION = BUILDER
		.properties(b -> b.setTrackingRange(20)
			.setUpdateInterval(40)
			.setShouldReceiveVelocityUpdates(false)
			.fireImmune()
			.sized(1, 1))
		.renderer(() -> ContraptionEntityRenderer::new)
		.register();

	public static void register() {}
}
