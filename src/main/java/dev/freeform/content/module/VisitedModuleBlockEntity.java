package dev.freeform.content.module;

import dev.freeform.api.NodeVisit;
import dev.freeform.api.RouteHandle;
import dev.freeform.api.RoutePhase;
import dev.freeform.content.controls.RouteLinks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** A module that remembers whether the build is resting at its node. */
public abstract class VisitedModuleBlockEntity extends RouteModuleBlockEntity {
	private boolean buildHere;

	protected VisitedModuleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	public boolean isBuildHere() {
		return buildHere;
	}

	/** Server side, after {@link #isBuildHere()} changed. */
	protected abstract void onBuildHereChanged();

	private void setBuildHere(boolean here) {
		if (buildHere == here)
			return;
		buildHere = here;
		setChanged();
		onBuildHereChanged();
	}

	@Override
	public void onArrive(NodeVisit visit) {
		if (visit.stopping())
			setBuildHere(true);
	}

	@Override
	public void onDepart(NodeVisit visit) {
		setBuildHere(false);
	}

	/** Catches builds that went away without departing, for example because someone broke them. */
	@Override
	public void lazyTick() {
		super.lazyTick();
		if (!buildHere || level == null || level.isClientSide)
			return;
		RouteHandle route = RouteHandle.ofNode(level, attachedNode());
		if (route == null)
			return;
		int node = RouteLinks.indexOf(route, attachedNode());
		if (route.phase() == RoutePhase.NO_ROUTE || node != -1 && route.currentNode() != node)
			setBuildHere(false);
	}

	@Override
	protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.write(tag, registries, clientPacket);
		tag.putBoolean("BuildHere", buildHere);
	}

	@Override
	protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.read(tag, registries, clientPacket);
		buildHere = tag.getBoolean("BuildHere");
	}
}
