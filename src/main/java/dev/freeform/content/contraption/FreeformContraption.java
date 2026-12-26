package dev.freeform.content.contraption;

import java.util.Queue;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.ContraptionType;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.TranslatingContraption;

import dev.freeform.registry.FreeformContraptionTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Everything that hangs together with the carriage. It is a TranslatingContraption because Create only keeps players from
 * sinking into a fast floor on those.
 */
public class FreeformContraption extends TranslatingContraption {
	private Direction facing = Direction.UP;
	private BlockPos node;
	private final HoneyGlue honey = new HoneyGlue();

	public FreeformContraption() {}

	/**
	 * @param facing the side of the carriage that faces away from the node; the block there comes along without glue
	 * @param node   the drive or waypoint it stands on, which stays behind
	 */
	public FreeformContraption(Direction facing, BlockPos node) {
		this.facing = facing;
		this.node = node;
	}

	@Override
	public boolean assemble(Level level, BlockPos carriage) throws AssemblyException {
		if (!searchMovedStructure(level, carriage, null))
			return false;
		startMoving(level);
		// Create does this once the entity exists, but the drive already asks for the size before that.
		storage.initialize();
		return !blocks.isEmpty();
	}

	@Override
	protected boolean addToInitialFrontier(Level level, BlockPos pos, Direction forcedDirection,
		Queue<BlockPos> frontier) {
		BlockPos front = pos.relative(facing);
		BlockState state = level.getBlockState(front);
		if (!isAnchoringBlockAt(front) && !BlockMovementChecks.isBrittle(state)
			&& BlockMovementChecks.isMovementNecessary(state, level, front)
			&& BlockMovementChecks.isMovementAllowed(state, level, front))
			frontier.add(front);
		return true;
	}

	/** Create looks at its own glue only. */
	@Override
	protected boolean moveBlock(Level level, @Nullable Direction forcedDirection, Queue<BlockPos> frontier,
		Set<BlockPos> visited) throws AssemblyException {
		BlockPos pos = frontier.peek();
		int before = blocks.size();
		if (!super.moveBlock(level, forcedDirection, frontier, visited))
			return false;
		if (pos == null || blocks.size() == before)
			return true;
		for (Direction side : Direction.values()) {
			BlockPos other = pos.relative(side);
			if (visited.contains(other) || isAnchoringBlockAt(other) || !honey.holds(level, pos, other)
				|| !movementAllowed(level.getBlockState(other), level, other))
				continue;
			frontier.add(other);
		}
		return true;
	}

	@Override
	public void removeBlocksFromWorld(Level level, BlockPos offset) {
		super.removeBlocksFromWorld(level, offset);
		honey.pickUp(blocks.keySet(), anchor.offset(offset));
	}

	@Override
	public void addBlocksToWorld(Level level, StructureTransform transform) {
		super.addBlocksToWorld(level, transform);
		honey.putBack(level, transform);
	}

	@Override
	public CompoundTag writeNBT(HolderLookup.Provider registries, boolean spawnPacket) {
		CompoundTag tag = super.writeNBT(registries, spawnPacket);
		if (!spawnPacket)
			tag.put("HoneyGlue", honey.write());
		return tag;
	}

	@Override
	public void readNBT(Level level, CompoundTag tag, boolean spawnData) {
		super.readNBT(level, tag, spawnData);
		honey.read(tag, "HoneyGlue");
	}

	@Override
	protected boolean isAnchoringBlockAt(BlockPos pos) {
		return pos.equals(node);
	}

	@Override
	public boolean canBeStabilized(Direction facing, BlockPos localPos) {
		return false;
	}

	@Override
	public ContraptionType getType() {
		return FreeformContraptionTypes.FREEFORM.get();
	}
}
