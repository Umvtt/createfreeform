package dev.freeform.content.waypoint;

import java.util.List;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import dev.freeform.Freeform;
import dev.freeform.content.drive.RouteDriveBlockEntity;
import dev.freeform.core.RouteLookup;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class WaypointBlockEntity extends SmartBlockEntity
	implements LinkedNode, TransformableBlockEntity, IHaveGoggleInformation {

	private final Links links = new Links();

	public WaypointBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
		setLazyTickRate(20);
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

	@Override
	public void lazyTick() {
		super.lazyTick();
		if (level.isClientSide && links.refreshRail(this))
			invalidateRenderBoundingBox();
	}

	@Override
	public void destroy() {
		super.destroy();
		if (!level.isClientSide)
			LinkedNode.remove(this);
	}

	@Override
	public Links links() {
		return links;
	}

	@Override
	public void linksChanged() {
		BlockState state = getBlockState();
		boolean linked = !links.isEmpty();
		if (!isRemoved() && state.hasProperty(WaypointBlock.LINKED) && state.getValue(WaypointBlock.LINKED) != linked)
			level.setBlock(worldPosition, state.setValue(WaypointBlock.LINKED, linked), 2);
		notifyUpdate();
	}

	@Override
	public Level nodeLevel() {
		return level;
	}

	@Override
	public BlockPos nodePos() {
		return worldPosition;
	}

	@Override
	public Direction carriageSide() {
		return getBlockState().getValue(WaypointBlock.FACING);
	}

	@Override
	protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.write(tag, registries, clientPacket);
		links.write(tag);
	}

	@Override
	public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
		super.writeSafe(tag, registries);
		links.write(tag);
	}

	@Override
	protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.read(tag, registries, clientPacket);
		links.read(tag);
		if (clientPacket && hasLevel() && links.refreshRail(this))
			invalidateRenderBoundingBox();
	}

	@Override
	public void transform(BlockEntity blockEntity, StructureTransform transform) {
		links.transform(transform);
		notifyUpdate();
	}

	@Override
	protected AABB createRenderBoundingBox() {
		return links.bounds(worldPosition);
	}

	@Override
	public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
		RouteDriveBlockEntity drive = RouteLookup.driveOf(level, worldPosition);
		int index = drive == null ? -1 : drive.indexOf(worldPosition);
		tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
		tooltip.add(Component.literal("    ").append(index == -1 ? Freeform.text("goggles.no_drive")
			: Freeform.text("goggles.node", index)).withStyle(ChatFormatting.GRAY));
		return true;
	}
}
