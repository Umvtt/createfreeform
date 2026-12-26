package dev.freeform.content.controls.panel;

import java.util.List;
import java.util.Objects;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import dev.freeform.api.RouteHandle;
import dev.freeform.content.controls.ControlsLang;
import dev.freeform.content.controls.RouteLinkBlockItem;
import dev.freeform.content.controls.RouteLinks;
import net.createmod.catnip.nbt.NBTHelper;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Remembers its route by the world position of one node, because the panel moves and the route does not. */
public class StopPanelBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
	static final String ROUTE_NODE = "RouteNode";
	/** Where the panel stood when it was saved. Left out when a build sets it down, because then the node is right. */
	static final String SAVED_AT = "SavedAt";
	private static final int SEARCH_RANGE = 16;

	/** Right after placing this may still be a module on the node. */
	@Nullable
	private BlockPos routeNode;
	private boolean linked;

	/** Only used on the client. */
	private final StopSelection selection = new StopSelection();

	public StopPanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
		setLazyTickRate(40);
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

	public StopSelection getSelection() {
		return selection;
	}

	/** Server side. Null while not linked, or while that part of the route is not loaded. */
	@Nullable
	public RouteHandle getRoute() {
		return routeAt(routeNode);
	}

	@Nullable
	private RouteHandle routeAt(@Nullable BlockPos node) {
		return node == null || level == null || !level.isLoaded(node) ? null : RouteHandle.ofNode(level, node);
	}

	@Override
	public void tick() {
		super.tick();
		if (level != null && level.isClientSide && !isVirtual())
			CatnipServices.PLATFORM.executeOnClientOnly(() -> () -> StopListRequestPacket.sendIfNeeded(selection,
				StopListRequestPacket.NO_ENTITY, worldPosition, Vec3.atCenterOf(worldPosition)));
	}

	/** Also runs on the first tick. */
	@Override
	public void lazyTick() {
		super.lazyTick();
		if (level != null && !level.isClientSide && !isVirtual())
			updateLink();
	}

	private void updateLink() {
		BlockPos node = routeNode;
		boolean loaded = node != null && level.isLoaded(node);
		if (loaded) {
			BlockPos behind = RouteLinks.nodeBehind(level, node);
			if (behind != null)
				node = behind;
		}

		// A linked node in an unloaded chunk is probably still there
		boolean mayComeBack =
			node != null && !loaded && node.closerThan(worldPosition, RouteLinkBlockItem.MAX_DISTANCE);
		if (!mayComeBack && routeAt(node) == null) {
			BlockPos nearest = RouteLinks.nearestNode(level, worldPosition, SEARCH_RANGE, false);
			if (nearest != null && (node == null || routeAt(nearest) != null))
				node = nearest;
		}

		boolean nowLinked = routeAt(node) != null;
		if (nowLinked == linked && Objects.equals(node, routeNode))
			return;
		linked = nowLinked;
		routeNode = node;
		notifyUpdate();
	}

	@Override
	public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
		ControlsLang.builder()
			.add(getBlockState().getBlock()
				.getName())
			.forGoggles(tooltip);
		if (!linked) {
			ControlsLang.translate("stop_panel.not_linked")
				.style(ChatFormatting.RED)
				.forGoggles(tooltip, 1);
			ControlsLang.translate("stop_panel.how_to_link")
				.style(ChatFormatting.GRAY)
				.forGoggles(tooltip, 1);
			return true;
		}
		ControlsLang.translate("stop_panel.linked")
			.style(ChatFormatting.GREEN)
			.forGoggles(tooltip, 1);
		for (String key : List.of("how_to_pick", "how_to_go", "how_to_open"))
			ControlsLang.translate("stop_panel." + key)
				.style(ChatFormatting.GRAY)
				.forGoggles(tooltip, 1);
		return true;
	}

	@Override
	protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.write(tag, registries, clientPacket);
		if (routeNode != null) {
			tag.put(ROUTE_NODE, NbtUtils.writeBlockPos(routeNode));
			tag.put(SAVED_AT, NbtUtils.writeBlockPos(worldPosition));
		}
		if (clientPacket)
			tag.putBoolean("Linked", linked);
	}

	@Override
	protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.read(tag, registries, clientPacket);
		// Written by Create's item when a node was clicked before placing
		if (tag.contains("TargetOffset"))
			routeNode = worldPosition.offset(NBTHelper.readBlockPos(tag, "TargetOffset"));
		else
			routeNode = NbtUtils.readBlockPos(tag, ROUTE_NODE)
				.orElse(null);
		// A copy somewhere else, for example from a schematic, must not steer the original's route
		if (NbtUtils.readBlockPos(tag, SAVED_AT)
			.filter(at -> !at.equals(worldPosition))
			.isPresent())
			routeNode = null;
		if (clientPacket)
			linked = tag.getBoolean("Linked");
	}
}
