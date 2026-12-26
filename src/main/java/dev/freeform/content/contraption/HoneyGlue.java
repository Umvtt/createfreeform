package dev.freeform.content.contraption;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;

import net.createmod.catnip.math.VecHelper;
import net.createmod.catnip.nbt.NBTHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Honey Glue of Create Simulated, which comes with Aeronautics. Like Super Glue it is an entity whose box holds
 * together what is inside. It is found by its id, so that mod doesn't have to be there.
 */
class HoneyGlue {
	static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("simulated", "honey_glue");
	/** A glue is listed where its middle is, so it has to be looked for farther out than its box. */
	private static final int REACH = 64;

	private final Set<Entity> near = new HashSet<>();
	private final Set<Entity> used = new HashSet<>();
	@Nullable
	private AABB searched;
	/** Seen from the carriage, once the blocks have left the world. */
	private final List<AABB> boxes = new ArrayList<>();

	private static Optional<EntityType<?>> type() {
		return BuiltInRegistries.ENTITY_TYPE.getOptional(ID);
	}

	private void lookAround(Level level, BlockPos pos) {
		if (searched != null && searched.contains(Vec3.atCenterOf(pos)))
			return;
		searched = new AABB(pos).inflate(16);
		type().ifPresent(type -> near.addAll(level.getEntities(type, searched.inflate(REACH), Entity::isAlive)));
	}

	boolean holds(Level level, BlockPos pos, BlockPos other) {
		lookAround(level, pos);
		boolean holds = false;
		for (Entity glue : near) {
			AABB box = glue.getBoundingBox();
			if (box.contains(Vec3.atCenterOf(pos)) && box.contains(Vec3.atCenterOf(other))) {
				used.add(glue);
				holds = true;
			}
		}
		return holds;
	}

	/** Takes the glue out of the world and keeps the part around the blocks that come along. */
	void pickUp(Set<BlockPos> blocks, BlockPos anchor) {
		for (Entity glue : used) {
			AABB box = glue.getBoundingBox()
				.move(Vec3.atLowerCornerOf(anchor)
					.scale(-1));
			AABB kept = null;
			for (BlockPos pos : blocks)
				if (box.contains(Vec3.atCenterOf(pos)))
					kept = kept == null ? new AABB(pos) : kept.minmax(new AABB(pos));
			if (kept != null && kept.getSize() > 1.01)
				boxes.add(kept);
			glue.discard();
		}
		used.clear();
		near.clear();
		searched = null;
	}

	void putBack(Level level, StructureTransform transform) {
		if (!level.isClientSide)
			for (AABB box : boxes)
				spawn(level, new AABB(transform.apply(box.getMinPosition()), transform.apply(box.getMaxPosition())));
		boxes.clear();
	}

	/** Without that mod, Super Glue takes its place, so the build still hangs together. */
	static void spawn(Level level, AABB box) {
		Entity glue = null;
		if (type().isPresent()) {
			Vec3 at = new Vec3(box.getCenter().x, box.minY, box.getCenter().z);
			CompoundTag tag = new CompoundTag();
			tag.putString("id", ID.toString());
			tag.put("Pos", VecHelper.writeNBT(at));
			tag.put("From", VecHelper.writeNBT(box.getMinPosition()
				.subtract(at)));
			tag.put("To", VecHelper.writeNBT(box.getMaxPosition()
				.subtract(at)));
			glue = EntityType.loadEntityRecursive(tag, level, entity -> entity);
		}
		level.addFreshEntity(glue == null ? new SuperGlueEntity(level, box) : glue);
	}

	ListTag write() {
		return NBTHelper.writeCompoundList(boxes, box -> {
			CompoundTag tag = new CompoundTag();
			SuperGlueEntity.writeBoundingBox(tag, box);
			return tag;
		});
	}

	void read(CompoundTag tag, String key) {
		boxes.clear();
		boxes.addAll(NBTHelper.readCompoundList(tag.getList(key, Tag.TAG_COMPOUND), SuperGlueEntity::readBoundingBox));
	}
}
