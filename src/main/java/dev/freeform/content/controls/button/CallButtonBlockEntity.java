package dev.freeform.content.controls.button;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import dev.freeform.api.RouteHandle;
import dev.freeform.api.RouteStop;
import dev.freeform.api.RunMode;
import dev.freeform.content.controls.ControlsLang;
import dev.freeform.content.controls.RouteLinks;
import dev.freeform.content.module.StopModuleBlockEntity;
import net.createmod.catnip.lang.Lang;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.nbt.NBTHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Remembers which node the button is linked to and which call it is waiting for. */
public class CallButtonBlockEntity extends SmartBlockEntity
	implements IHaveGoggleInformation, TransformableBlockEntity {
	private static final int LINK_RANGE = 16;
	private static final int LIT_REFRESH_TICKS = 5;
	private static final int PAUSE_REFRESH_TICKS = 20;

	private ScrollOptionBehaviour<CallButtonMode> mode;

	/** From this block to the node, or to a module on it. Null if not linked. */
	@Nullable
	private BlockPos targetOffset;
	/** The node this button called the build to, or -1. */
	private int calledNode = -1;
	private int refreshTimer;
	private boolean redstoneInput;
	private boolean redstoneInputKnown;

	public CallButtonBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
		mode = new ScrollOptionBehaviour<>(CallButtonMode.class, ControlsLang.component("call_button.label"), this,
			new ButtonValueSlot());
		mode.requiresWrench();
		mode.withCallback(selected -> onModeChanged());
		behaviours.add(mode);
	}

	@Override
	public void initialize() {
		super.initialize();
		if (level.isClientSide)
			return;
		// A signal that is already there when the block is placed or loaded is not a press.
		readInput();
		redstoneInputKnown = true;
		// The tick that lets go of the button is lost when it is moved or copied while pressed in.
		if (getBlockState().getValue(CallButtonBlock.POWERED))
			level.scheduleTick(worldPosition, getBlockState().getBlock(), CallButtonBlock.PRESSED_TICKS);

		if (isLinkBroken()) {
			linkToNearest();
			return;
		}
		// Keep the node instead of the module that was clicked, so that swapping the module does not break the link.
		BlockPos node = findNode();
		if (node != null)
			link(node);
	}

	@Override
	public void tick() {
		super.tick();
		if (level.isClientSide)
			return;
		boolean lit = isLit();
		if (!lit && mode.get() != CallButtonMode.PAUSE)
			return;
		if (++refreshTimer < (lit ? LIT_REFRESH_TICKS : PAUSE_REFRESH_TICKS))
			return;
		refreshTimer = 0;
		if (targetOffset == null || level.isLoaded(targetPos()))
			refreshLight(findRoute());
	}

	/** Server side. True if a redstone signal has just come in. */
	boolean readInput() {
		boolean before = redstoneInput;
		redstoneInput = level.hasNeighborSignal(worldPosition);
		return redstoneInputKnown && redstoneInput && !before;
	}

	/** Server side. The player is null if redstone did it. */
	void press(@Nullable Player player) {
		if (isLinkBroken())
			linkToNearest();
		RouteHandle route = findRoute();
		String problem = route != null ? act(route) : targetOffset == null ? "not_linked" : "no_route";
		if (problem == null) {
			AllSoundEvents.CONTROLLER_CLICK.playOnServer(level, worldPosition);
		} else {
			AllSoundEvents.DENY.playOnServer(level, worldPosition);
			if (player != null)
				player.displayClientMessage(ControlsLang.component("call_button." + problem)
					.withStyle(ChatFormatting.RED), true);
		}
		refreshLight(route);
	}

	/** Never linked, or the node is gone, or a build carried the button away from it. */
	private boolean isLinkBroken() {
		return targetOffset == null || level.isLoaded(targetPos()) && findNode() == null;
	}

	/** Returns the key of what went wrong, or null. */
	@Nullable
	private String act(RouteHandle route) {
		if (route.nodeCount() == 0)
			return "no_route";
		// In the other modes the build goes its own way and would leave the call waiting.
		if (mode.get()
			.isCall() && route.runMode() != RunMode.ON_CALL)
			return "not_on_call";
		switch (mode.get()) {
		case CALL_HERE -> {
			int stop = RouteLinks.indexOf(route, findNode());
			if (stop == -1)
				return "no_stop";
			return call(route, stop);
		}
		case NEXT_STOP -> {
			int stop = nextStop(route);
			if (stop == -1)
				return "no_stops";
			return call(route, stop);
		}
		case PAUSE -> route.setHalted(!route.isHalted());
		case CLEAR_CALLS -> route.clearCalls();
		}
		return null;
	}

	@Nullable
	private String call(RouteHandle route, int node) {
		if (!RouteLinks.call(route, node))
			return "build_far_away";
		calledNode = node;
		setChanged();
		return null;
	}

	/** The first stop after the current node, or else the first one of the route. -1 if there are none. */
	private static int nextStop(RouteHandle route) {
		int first = -1;
		int next = -1;
		for (RouteStop stop : route.stops()) {
			int node = stop.node();
			if (first == -1 || node < first)
				first = node;
			if (node > route.currentNode() && (next == -1 || node < next))
				next = node;
		}
		return next == -1 ? first : next;
	}

	private void onModeChanged() {
		if (level == null || level.isClientSide)
			return;
		calledNode = -1;
		refreshLight(findRoute());
	}

	private boolean isLit() {
		return getBlockState().getValue(CallButtonBlock.LIT);
	}

	private void refreshLight(@Nullable RouteHandle route) {
		// The press may have picked up this very block as a part of the build.
		if (isRemoved())
			return;
		boolean lit = false;
		if (route != null)
			lit = mode.get() == CallButtonMode.PAUSE ? route.isHalted()
				: calledNode != -1 && (route.targetNode() == calledNode || route.pendingCalls()
					.contains(calledNode));
		if (!lit && calledNode != -1) {
			calledNode = -1;
			setChanged();
		}
		if (lit != isLit())
			level.setBlock(worldPosition, getBlockState().setValue(CallButtonBlock.LIT, lit), Block.UPDATE_CLIENTS);
	}

	private void linkToNearest() {
		BlockPos node = RouteLinks.nearestNode(level, worldPosition, LINK_RANGE, true);
		if (node == null)
			node = RouteLinks.nearestNode(level, worldPosition, LINK_RANGE, false);
		if (node != null)
			link(node);
	}

	private void link(BlockPos node) {
		BlockPos offset = node.subtract(worldPosition);
		if (offset.equals(targetOffset))
			return;
		targetOffset = offset;
		notifyUpdate();
	}

	private BlockPos targetPos() {
		return worldPosition.offset(targetOffset);
	}

	/** Null if not linked, not loaded, or if the node is gone. */
	@Nullable
	private BlockPos findNode() {
		return targetOffset == null || !level.isLoaded(targetPos()) ? null : RouteLinks.nodeBehind(level, targetPos());
	}

	@Nullable
	private RouteHandle findRoute() {
		BlockPos node = findNode();
		return node == null ? null : RouteHandle.ofNode(level, node);
	}

	@Override
	public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
		ControlsLang.builder()
			.add(getBlockState().getBlock()
				.getName())
			.forGoggles(tooltip);

		BlockPos node = findNode();
		if (node == null && (targetOffset == null || level.isLoaded(targetPos()))) {
			ControlsLang.translate("call_button.not_linked")
				.style(ChatFormatting.RED)
				.forGoggles(tooltip, 1);
			return true;
		}

		String description = "call_button." + Lang.asId(mode.get()
			.name()) + ".description";
		// Too far away to be known on this side: leave the name out.
		if (mode.get() != CallButtonMode.CALL_HERE || node == null) {
			ControlsLang.translate(description)
				.style(ChatFormatting.GRAY)
				.forGoggles(tooltip, 1);
			return true;
		}

		String stopName = stopName(node);
		(stopName.isEmpty() ? ControlsLang.translate(description)
			: ControlsLang.translate("call_button.call_here.description_named", stopName))
				.style(ChatFormatting.GRAY)
				.forGoggles(tooltip, 1);
		return true;
	}

	/** Read from the modules, since the client need not know the route. Empty if the point has no name. */
	private String stopName(BlockPos node) {
		String name = "";
		for (Direction side : Direction.values())
			if (level.getBlockEntity(node.relative(side)) instanceof StopModuleBlockEntity stop && stop.isEnabled()
				&& stop.attachedNode()
					.equals(node)
				&& name.isEmpty())
				name = stop.getName();
		return name;
	}

	/** Turns the link along when a schematic is placed rotated or mirrored. */
	@Override
	public void transform(BlockEntity blockEntity, StructureTransform transform) {
		if (targetOffset == null)
			return;
		targetOffset = transform.applyWithoutOffset(targetOffset);
		notifyUpdate();
	}

	private void writeTarget(CompoundTag tag) {
		if (targetOffset != null)
			tag.put("TargetOffset", NbtUtils.writeBlockPos(targetOffset));
	}

	@Override
	public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
		super.writeSafe(tag, registries);
		writeTarget(tag);
	}

	@Override
	protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.write(tag, registries, clientPacket);
		writeTarget(tag);
		if (!clientPacket)
			tag.putInt("CalledNode", calledNode);
	}

	@Override
	protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.read(tag, registries, clientPacket);
		targetOffset = tag.contains("TargetOffset") ? NBTHelper.readBlockPos(tag, "TargetOffset") : null;
		calledNode = tag.contains("CalledNode") ? tag.getInt("CalledNode") : -1;
	}

	/** Scroll box in the middle of the button's outer side. */
	private static class ButtonValueSlot extends ValueBoxTransform {
		@Override
		public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
			Direction outwards = CallButtonBlock.supportSide(state)
				.getOpposite();
			float height = state.getValue(CallButtonBlock.POWERED) ? CallButtonBlock.PRESSED_HEIGHT : CallButtonBlock.HEIGHT;
			double fromCentre = (height - 0.5) / 16d - 0.5;
			return new Vec3(0.5 + outwards.getStepX() * fromCentre, 0.5 + outwards.getStepY() * fromCentre,
				0.5 + outwards.getStepZ() * fromCentre);
		}

		@Override
		public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
			Direction outwards = CallButtonBlock.supportSide(state)
				.getOpposite();
			float yRot = AngleHelper.horizontalAngle(outwards) + 180;
			float xRot = outwards == Direction.UP ? 90 : outwards == Direction.DOWN ? 270 : 0;
			TransformStack.of(ms)
				.rotateYDegrees(yRot)
				.rotateXDegrees(xRot);
		}
	}
}
