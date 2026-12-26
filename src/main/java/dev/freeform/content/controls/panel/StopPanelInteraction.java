package dev.freeform.content.controls.panel;

import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

public class StopPanelInteraction extends MovingInteractionBehaviour {

	/** The server does its part when the packet arrives, because only the client knows which stop is picked. */
	@Override
	public boolean handlePlayerInteraction(Player player, InteractionHand activeHand, BlockPos localPos,
		AbstractContraptionEntity contraptionEntity) {
		if (!contraptionEntity.level().isClientSide)
			return true;
		StopSelection selection = StopPanelMovement.selectionAt(contraptionEntity, localPos);
		if (selection != null)
			StopPanelCommandPacket.click(selection, contraptionEntity.getId(), localPos, player.isShiftKeyDown());
		return true;
	}
}
