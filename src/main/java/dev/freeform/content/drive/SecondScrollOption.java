package dev.freeform.content.drive;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Create keeps one scroll box per block entity. This is a second one, with its own type, number and save key. */
public class SecondScrollOption<E extends Enum<E> & INamedIconOptions> extends ScrollOptionBehaviour<E> {
	public static final BehaviourType<ScrollValueBehaviour> TYPE = new BehaviourType<>();

	public SecondScrollOption(Class<E> options, Component label, SmartBlockEntity be, ValueBoxTransform slot) {
		super(options, label, be, slot);
	}

	@Override
	public BehaviourType<?> getType() {
		return TYPE;
	}

	@Override
	public int netId() {
		return 1;
	}

	@Override
	public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
		nbt.putInt("SecondScrollValue", value);
	}

	@Override
	public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
		value = nbt.getInt("SecondScrollValue");
	}

	@Override
	public String getClipboardKey() {
		return "Second" + super.getClipboardKey();
	}
}
