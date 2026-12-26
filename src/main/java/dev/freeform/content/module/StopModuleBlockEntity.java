package dev.freeform.content.module;

import java.util.List;

import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import dev.freeform.api.NodeSettings;
import dev.freeform.content.controls.ControlsLang;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Makes its node a stop with a name. */
public class StopModuleBlockEntity extends VisitedModuleBlockEntity implements IHaveHoveringInformation {
	public static final int MAX_NAME_LENGTH = 24;

	private String name = "";

	public StopModuleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

	/** Empty if the player gave none. */
	public String getName() {
		return name;
	}

	private static String clean(String text) {
		String clean = StringUtil.filterText(text)
			.strip();
		return clean.length() > MAX_NAME_LENGTH ? clean.substring(0, MAX_NAME_LENGTH) : clean;
	}

	public void setName(String newName) {
		String clean = clean(newName);
		if (clean.equals(name))
			return;
		name = clean;
		notifyUpdate();
	}

	@Override
	protected void contributeSettings(NodeSettings settings) {
		settings.stop(name.isEmpty() ? null : name);
	}

	@Override
	protected void onBuildHereChanged() {
		if (level != null && getBlockState().getValue(StopModuleBlock.ACTIVE) != isBuildHere())
			level.setBlockAndUpdate(worldPosition, getBlockState().setValue(StopModuleBlock.ACTIVE, isBuildHere()));
	}

	@Override
	protected Component describe() {
		return name.isEmpty() ? ControlsLang.component("module.stop.unnamed")
			: ControlsLang.component("module.stop.description", name);
	}

	@Override
	public boolean addToTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
		if (name.isEmpty())
			return false;
		ControlsLang.builder()
			.text(name)
			.forGoggles(tooltip);
		return true;
	}

	@Override
	public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
		super.writeSafe(tag, registries);
		tag.putString("StopName", name);
	}

	@Override
	protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.write(tag, registries, clientPacket);
		tag.putString("StopName", name);
	}

	@Override
	protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.read(tag, registries, clientPacket);
		name = clean(tag.getString("StopName"));
	}
}
