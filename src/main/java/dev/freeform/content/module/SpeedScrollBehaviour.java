package dev.freeform.content.module;

import java.util.List;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;

import dev.freeform.content.controls.ControlsLang;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

/** Two rows that are both in force: speed in steps of 10%, and the time to full speed in quarter seconds. */
public class SpeedScrollBehaviour extends SingleRowBehaviour {
	private static final int MAX = 40;
	private static final int TICKS_PER_STEP = 5;
	/** 0.75 seconds, what every leg has without a module. */
	private static final int DEFAULT_SMOOTHNESS = 3;
	private static final int SMOOTHNESS_ROW = 1;

	private int smoothness = DEFAULT_SMOOTHNESS;

	public SpeedScrollBehaviour(Component label, SmartBlockEntity be, ValueBoxTransform slot) {
		super(label, ControlsLang.component("module.speed.row"), be, slot, MAX, 10, "FreeformSpeed",
			SpeedScrollBehaviour::formatSpeed);
	}

	private static String formatSpeed(int tenths) {
		return tenths * 10 + "%";
	}

	private static String formatSmoothness(int steps) {
		return (steps % 4 == 0 ? String.valueOf(steps / 4) : String.valueOf(steps / 4f)) + "s";
	}

	public String formatSmoothness() {
		return formatSmoothness(smoothness);
	}

	public int smoothTicks() {
		return smoothness * TICKS_PER_STEP;
	}

	@Override
	public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
		return new ValueSettingsBoard(label, MAX, 10,
			List.of(ControlsLang.component("module.speed.row"), ControlsLang.component("module.speed.smoothness")),
			new ValueSettingsFormatter(v -> Component.literal(
				v.row() == SMOOTHNESS_ROW ? formatSmoothness(v.value()) : formatSpeed(Math.max(1, v.value())))));
	}

	@Override
	public void setValueSettings(Player player, ValueSettings settings, boolean ctrlDown) {
		if (settings.row() != SMOOTHNESS_ROW) {
			super.setValueSettings(player, settings, ctrlDown);
			return;
		}
		int steps = Mth.clamp(settings.value(), 0, MAX);
		if (steps == smoothness)
			return;
		smoothness = steps;
		blockEntity.setChanged();
		blockEntity.sendData();
		playFeedbackSound(this);
	}

	@Override
	public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
		nbt.putInt("Smoothness", smoothness);
		super.write(nbt, registries, clientPacket);
	}

	@Override
	public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
		smoothness = nbt.contains("Smoothness") ? Mth.clamp(nbt.getInt("Smoothness"), 0, MAX) : DEFAULT_SMOOTHNESS;
		super.read(nbt, registries, clientPacket);
	}

	/** The clipboard's own way keeps one row only. */
	@Override
	public boolean writeToClipboard(HolderLookup.Provider registries, CompoundTag tag, Direction side) {
		tag.putInt("Smoothness", smoothness);
		return super.writeToClipboard(registries, tag, side);
	}

	@Override
	public boolean readFromClipboard(HolderLookup.Provider registries, CompoundTag tag, Player player, Direction side,
		boolean simulate) {
		if (!super.readFromClipboard(registries, tag, player, side, simulate))
			return false;
		if (!simulate && tag.contains("Smoothness"))
			setValueSettings(player, new ValueSettings(SMOOTHNESS_ROW, tag.getInt("Smoothness")), false);
		return true;
	}
}
