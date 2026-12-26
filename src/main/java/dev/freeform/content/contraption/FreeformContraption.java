package dev.freeform.content.contraption;

import java.util.Queue;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.ContraptionType;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.TranslatingContraption;

import dev.freeform.registry.FreeformContraptionTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Everything that hangs together with the carriage. It is a TranslatingContraption because Create only keeps players from
 * sinking into a fast floor on those.
 */
public class FreeformContraption extends TranslatingContraption {
	private Direction facing = Direction.UP;
	private BlockPos node;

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
