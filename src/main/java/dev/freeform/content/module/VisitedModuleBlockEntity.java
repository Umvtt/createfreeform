package dev.freeform.content.module;

import dev.freeform.api.NodeVisit;
import dev.freeform.api.RouteHandle;
import dev.freeform.api.RouteNode;
import dev.freeform.content.carriage.CarriageBlock;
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
		setLazyTickRate(20);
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

	/** Catches what comes without an arrival or departure: a new carriage, a broken build, a module added later. */
	@Override
	public void lazyTick() {
		super.lazyTick();
		if (level != null && !level.isClientSide)
			lookForBuild();
	}

	private void lookForBuild() {
		BlockPos nodePos = attachedNode();
		if (!(level.getBlockEntity(nodePos) instanceof RouteNode node) || !level.isLoaded(node.carriagePos()))
			return;
		if (level.getBlockState(node.carriagePos())
			.getBlock() instanceof CarriageBlock) {
			setBuildHere(true);
			return;
		}

		RouteHandle route = RouteHandle.ofNode(level, nodePos);
		if (route == null) {
			if (RouteLinks.hasNoDrive(level, nodePos))
				setBuildHere(false);
			return;
		}
		boolean lastHere = route.currentNode() == RouteLinks.indexOf(route, nodePos);
		switch (route.phase()) {
		case RESTING, WAITING -> setBuildHere(lastHere);
		// Real blocks, but no carriage here.
		case PLACED, NO_ROUTE -> setBuildHere(false);
		// It may still be here, halted before it left.
		case MOVING, TURNING, HALTED -> {
			if (!lastHere)
				setBuildHere(false);
		}
		}
	}

	@Override
	protected void refreshState() {
		super.refreshState();
		onBuildHereChanged();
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
