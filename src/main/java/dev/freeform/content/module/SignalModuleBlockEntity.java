package dev.freeform.content.module;

import java.util.List;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;

import dev.freeform.api.NodeVisit;
import dev.freeform.content.controls.ControlsLang;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Links a node to redstone: tells when the build is there, or keeps it there. */
public class SignalModuleBlockEntity extends VisitedModuleBlockEntity {
	private static final int PULSE_TICKS = 4;

	private ScrollOptionBehaviour<SignalMode> mode;
	private int pulseTicks;

	public SignalModuleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
		mode = new ScrollOptionBehaviour<>(SignalMode.class, ControlsLang.component("module.signal.label"), this,
			new ModuleValueSlot());
		mode.withCallback(selected -> onModeChanged());
		behaviours.add(mode);
	}

	public SignalMode mode() {
		return mode.get();
	}

	/** Here POWERED is the signal itself, not a switch. */
	@Override
	public boolean isEnabled() {
		return true;
	}

	private void onModeChanged() {
		if (level == null || level.isClientSide)
			return;
		pulseTicks = 0;
		setPowered(switch (mode()) {
		case WHILE_RESTING -> isBuildHere();
		case PULSE -> false;
		case HOLD_UNTIL_POWERED, HOLD_WHILE_POWERED -> level.hasNeighborSignal(worldPosition);
		});
		// The neighbours have to look again even if POWERED stayed the same: it may now be an input.
		level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
	}

	void readInput() {
		if (level != null && !mode().output)
			setPowered(level.hasNeighborSignal(worldPosition));
	}

	private void setPowered(boolean powered) {
		if (level == null || getBlockState().getValue(RouteModuleBlock.POWERED) == powered)
			return;
		level.setBlockAndUpdate(worldPosition, getBlockState().setValue(RouteModuleBlock.POWERED, powered));
	}

	@Override
	protected void onBuildHereChanged() {
		if (mode() == SignalMode.WHILE_RESTING)
			setPowered(isBuildHere());
	}

	@Override
	public void onArrive(NodeVisit visit) {
		// A build that was standing here as blocks arrives again when it starts to move.
		boolean wasHere = isBuildHere();
		super.onArrive(visit);
		if (mode() != SignalMode.PULSE || wasHere)
			return;
		pulseTicks = PULSE_TICKS;
		setPowered(true);
	}

	@Override
	public void tick() {
		super.tick();
		if (level == null || level.isClientSide || pulseTicks == 0)
			return;
		if (--pulseTicks == 0 && mode() == SignalMode.PULSE)
			setPowered(false);
	}

	@Override
	public boolean mayHold() {
		return !mode().output;
	}

	@Override
	public boolean holdsDeparture(NodeVisit visit) {
		boolean powered = getBlockState().getValue(RouteModuleBlock.POWERED);
		return switch (mode()) {
		case HOLD_UNTIL_POWERED -> !powered;
		case HOLD_WHILE_POWERED -> powered;
		case WHILE_RESTING, PULSE -> false;
		};
	}

	@Override
	protected Component describe() {
		return ControlsLang.component("module.signal." + net.createmod.catnip.lang.Lang.asId(mode().name()) + ".description");
	}

	@Override
	protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.write(tag, registries, clientPacket);
		tag.putInt("PulseTicks", pulseTicks);
	}

	@Override
	protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.read(tag, registries, clientPacket);
		pulseTicks = tag.getInt("PulseTicks");
	}
}
