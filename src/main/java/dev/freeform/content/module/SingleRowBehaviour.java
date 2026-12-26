package dev.freeform.content.module;

import java.util.List;
import java.util.function.IntFunction;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

/** One row of values from 1 up, shown with a unit. */
public class SingleRowBehaviour extends ScrollValueBehaviour {
	private final int milestone;
	private final Component row;
	private final String clipboardKey;
	private final IntFunction<String> format;

	public SingleRowBehaviour(Component label, Component row, SmartBlockEntity be, ValueBoxTransform slot, int max,
		int milestone, String clipboardKey, IntFunction<String> format) {
		super(label, be, slot);
		this.row = row;
		this.milestone = milestone;
		this.clipboardKey = clipboardKey;
		this.format = format;
		between(1, max);
		withFormatter(format::apply);
	}

	@Override
	public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
		return new ValueSettingsBoard(label, max, milestone, List.of(row),
			new ValueSettingsFormatter(v -> Component.literal(format.apply(Math.max(1, v.value())))));
	}

	@Override
	public String getClipboardKey() {
		return clipboardKey;
	}
}
