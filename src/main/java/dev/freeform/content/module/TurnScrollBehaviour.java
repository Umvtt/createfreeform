package dev.freeform.content.module;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;

import dev.freeform.api.TurnMode;
import dev.freeform.content.controls.ControlsLang;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

/** Degrees, with one row for each mix of "on the way / on the spot" and direction. */
public class TurnScrollBehaviour extends ScrollValueBehaviour {
	public static final int MAX_DEGREES = 180;
	private static final String[] ROWS =
		{ "on_the_way_clockwise", "on_the_way_counter_clockwise", "on_the_spot_clockwise", "on_the_spot_counter_clockwise" };

	private int row;

	public TurnScrollBehaviour(Component label, SmartBlockEntity be, ValueBoxTransform slot) {
		super(label, be, slot);
		between(0, MAX_DEGREES);
		withFormatter(degrees -> degrees + "\u00b0");
	}

	/** As seen when looking at the module. */
	public boolean isClockwise() {
		return row % 2 == 0;
	}

	void flipDirection() {
		row ^= 1;
		blockEntity.notifyUpdate();
	}

	public TurnMode mode() {
		return row < 2 ? TurnMode.ON_THE_WAY : TurnMode.ON_THE_SPOT;
	}

	public String rowKey() {
		return "module.turn." + ROWS[row];
	}

	@Override
	public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
		return new ValueSettingsBoard(label, MAX_DEGREES, 15, ControlsLang.rows("module.turn", ROWS),
			new ValueSettingsFormatter(TurnScrollBehaviour::formatSettings));
	}

	private static MutableComponent formatSettings(ValueSettings settings) {
		return Component.literal(settings.value() + "\u00b0 " + (settings.row() % 2 == 0 ? "\u27f3" : "\u27f2"));
	}

	@Override
	public void setValueSettings(Player player, ValueSettings settings, boolean ctrlDown) {
		if (settings.equals(getValueSettings()))
			return;
		row = Mth.clamp(settings.row(), 0, ROWS.length - 1);
		value = Mth.clamp(settings.value(), 0, MAX_DEGREES);
		blockEntity.setChanged();
		blockEntity.sendData();
		playFeedbackSound(this);
	}

	@Override
	public ValueSettings getValueSettings() {
		return new ValueSettings(row, value);
	}

	@Override
	public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
		nbt.putInt("TurnRow", row);
		super.write(nbt, registries, clientPacket);
	}

	@Override
	public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
		row = Mth.clamp(nbt.getInt("TurnRow"), 0, ROWS.length - 1);
		super.read(nbt, registries, clientPacket);
	}

	@Override
	public String getClipboardKey() {
		return "FreeformTurn";
	}
}
