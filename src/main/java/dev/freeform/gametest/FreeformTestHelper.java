package dev.freeform.gametest;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.simibubi.create.infrastructure.gametest.CreateGameTestHelper;

import net.createmod.catnip.math.VecHelper;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * What our tests need on top of the game's helper. {@link #create} has Create's own extras.
 * Positions are relative to the test. y = 0 is the layer of the structure block; the template starts at y = 1.
 */
public final class FreeformTestHelper extends GameTestHelper {
	static final ResourceLocation HONEY_GLUE = ResourceLocation.fromNamespaceAndPath("simulated", "honey_glue");

	public final CreateGameTestHelper create;

	FreeformTestHelper(GameTestInfo info) {
		super(info);
		create = CreateGameTestHelper.of(this);
	}

	/** Like relativePos, which looks the wrong way in this version of the game. */
	public BlockPos fromAbsolute(BlockPos pos) {
		return pos.subtract(absolutePos(BlockPos.ZERO));
	}

	// rotation

	public void placeMotor(BlockPos pos, Direction facing, int rpm) {
		setBlock(pos, AllBlocks.CREATIVE_MOTOR.getDefaultState()
			.setValue(CreativeMotorBlock.FACING, facing));
		setMotorSpeed(pos, rpm);
	}

	/** Between -256 and 256. Create reads 0 as "stopped". */
	public void setMotorSpeed(BlockPos pos, int rpm) {
		create.getBehavior(pos, ScrollValueBehaviour.TYPE)
			.setValue(rpm);
	}

	public float speedAt(BlockPos pos) {
		if (!(getBlockEntity(pos) instanceof KineticBlockEntity kinetic))
			throw new IllegalStateException("Nothing that rotates at " + pos);
		return kinetic.getSpeed();
	}

	// building

	public void fill(BlockPos from, BlockPos to, BlockState state) {
		for (BlockPos pos : BlockPos.betweenClosed(from, to))
			setBlock(pos.immutable(), state);
	}

	/** Super glue over the whole box, corners included. */
	public SuperGlueEntity glue(BlockPos from, BlockPos to) {
		SuperGlueEntity glue = new SuperGlueEntity(getLevel(), SuperGlueEntity.span(absolutePos(from), absolutePos(to)));
		getLevel().addFreshEntity(glue);
		return glue;
	}

	static boolean hasHoneyGlue() {
		return BuiltInRegistries.ENTITY_TYPE.containsKey(HONEY_GLUE);
	}

	/** Create Simulated's glue, the way that mod saves it. */
	public Entity honeyGlue(BlockPos from, BlockPos to) {
		AABB box = SuperGlueEntity.span(absolutePos(from), absolutePos(to));
		Vec3 at = new Vec3(box.getCenter().x, box.minY, box.getCenter().z);
		CompoundTag tag = new CompoundTag();
		tag.putString("id", HONEY_GLUE.toString());
		tag.put("Pos", VecHelper.writeNBT(at));
		SuperGlueEntity.writeBoundingBox(tag, box.move(at.scale(-1)));
		Entity glue = EntityType.loadEntityRecursive(tag, getLevel(), e -> e);
		getLevel().addFreshEntity(glue);
		return glue;
	}

	/** The boxes of all honey glue in this test, seen from the test's corner. */
	public List<AABB> honeyGlues() {
		return getLevel().getEntitiesOfClass(Entity.class, getBounds().inflate(1), entity -> HONEY_GLUE
			.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())))
			.stream()
			.map(entity -> entity.getBoundingBox()
				.move(Vec3.atLowerCornerOf(absolutePos(BlockPos.ZERO))
					.scale(-1)))
			.toList();
	}

	public void insert(BlockPos container, ItemStack stack) {
		IItemHandler items = create.itemStorageAt(container);
		for (int slot = 0; slot < items.getSlots() && !stack.isEmpty(); slot++)
			stack = items.insertItem(slot, stack, false);
		assertTrue(stack.isEmpty(), "No room for the items at " + container);
	}

	/** Places a seat and sits the entity on it. Create takes it along when the seat is assembled. */
	public void placeSeatWith(BlockPos pos, Entity rider) {
		setBlock(pos, AllBlocks.SEATS.get(DyeColor.WHITE)
			.getDefaultState());
		SeatBlock.sitDown(getLevel(), absolutePos(pos), rider);
	}

	// contraptions

	/** Every moving build of this test that touches the box {@code radius} blocks around the position. */
	public List<AbstractContraptionEntity> contraptionsNear(BlockPos pos, double radius) {
		AABB own = getBounds().inflate(1);
		return contraptionsNear(getLevel(), absolutePos(pos), radius).stream()
			.filter(build -> own.contains(build.position()))
			.toList();
	}

	public static List<AbstractContraptionEntity> contraptionsNear(ServerLevel level, BlockPos absolute, double radius) {
		AABB area = new AABB(absolute).inflate(radius);
		return level.getEntitiesOfClass(AbstractContraptionEntity.class, area);
	}

	public AbstractContraptionEntity onlyContraptionNear(BlockPos pos, double radius) {
		List<AbstractContraptionEntity> found = contraptionsNear(pos, radius);
		if (found.size() != 1)
			fail("Expected 1 moving build near " + pos + ", found " + found.size());
		return found.getFirst();
	}

	public static int itemCount(AbstractContraptionEntity entity) {
		IItemHandler items = entity.getContraption()
			.getStorage()
			.getAllItems();
		int count = 0;
		for (int slot = 0; slot < items.getSlots(); slot++)
			count += items.getStackInSlot(slot)
				.getCount();
		return count;
	}

	/** Tests run up to 15 million blocks from the origin, so compare positions with this, never as floats. */
	public void assertNear(Vec3 actual, Vec3 expected, double tolerance, String what) {
		double off = actual.distanceTo(expected);
		assertTrue(off <= tolerance, "%s is %.4f blocks off: at %s, expected %s".formatted(what, off,
			relativeVec(actual), relativeVec(expected)));
	}

	// chunks

	/**
	 * Keeps the chunks loaded and ticking for the rest of the run. Loading takes some ticks: wait with
	 * {@link #assertTicking} in a sequence before anything has to move there.
	 */
	public void keepLoaded(ServerLevel level, BlockPos absoluteFrom, BlockPos absoluteTo) {
		int fromX = SectionPos.blockToSectionCoord(Math.min(absoluteFrom.getX(), absoluteTo.getX()));
		int toX = SectionPos.blockToSectionCoord(Math.max(absoluteFrom.getX(), absoluteTo.getX()));
		int fromZ = SectionPos.blockToSectionCoord(Math.min(absoluteFrom.getZ(), absoluteTo.getZ()));
		int toZ = SectionPos.blockToSectionCoord(Math.max(absoluteFrom.getZ(), absoluteTo.getZ()));
		for (int x = fromX; x <= toX; x++)
			for (int z = fromZ; z <= toZ; z++)
				level.setChunkForced(x, z, true);
	}

	public void assertTicking(ServerLevel level, BlockPos absolute) {
		assertTrue(level.isPositionEntityTicking(absolute), "Chunk at " + absolute + " is not running yet");
	}

	// saving

	/**
	 * What happens when a chunk unloads and loads again: saved with its riders, taken out of the world without
	 * being destroyed, then read back. Players are never saved with a build, so do not use it with one aboard.
	 */
	public <T extends Entity> T saveAndReload(T entity) {
		return saveAndReload(entity, saved -> {});
	}

	/** @param edit changes what was saved, for example to what an older version wrote */
	@SuppressWarnings("unchecked")
	public <T extends Entity> T saveAndReload(T entity, Consumer<CompoundTag> edit) {
		ServerLevel level = (ServerLevel) entity.level();
		CompoundTag saved = new CompoundTag();
		assertTrue(entity.save(saved), "The game would not save " + entity);

		edit.accept(saved);

		List<Entity> riders = List.copyOf(entity.getPassengers());
		entity.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
		riders.forEach(rider -> rider.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK));

		Entity loaded = EntityType.loadEntityRecursive(saved, level, e -> e);
		if (loaded == null)
			throw new IllegalStateException("Could not read back " + entity);
		assertTrue(level.tryAddFreshEntityWithPassengers(loaded), "The old copy is still in the world");
		return (T) loaded;
	}

	// players

	/**
	 * A real server player with a dead-end connection, needed to test packets, menus and tracking.
	 * For everything else use {@link #makeMockPlayer}. Remove it with {@link #removePlayer} before the test ends.
	 * The game's own makeMockServerPlayerInLevel does not tell NeoForge which packets the connection knows.
	 */
	public ServerPlayer addServerPlayer(BlockPos pos) {
		ServerLevel level = getLevel();
		CommonListenerCookie cookie =
			CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "freeform-test"), false);
		ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
		Vec3 at = Vec3.atBottomCenterOf(absolutePos(pos));
		player.setPos(at);
		Connection connection = new Connection(PacketFlow.SERVERBOUND) {
			@Override
			public boolean isMemoryConnection() {
				return true;
			}
		};
		new EmbeddedChannel(connection);
		NetworkRegistry.configureMockConnection(connection);
		level.getServer()
			.getPlayerList()
			.placeNewPlayer(connection, player, cookie);
		player.teleportTo(at.x, at.y, at.z);
		return player;
	}

	public void removePlayer(ServerPlayer player) {
		getLevel().getServer()
			.getPlayerList()
			.remove(player);
	}

	/** All builds in a level, wherever they are. */
	public static List<? extends AbstractContraptionEntity> allContraptions(ServerLevel level) {
		return level.getEntities(EntityTypeTest.forClass(AbstractContraptionEntity.class), entity -> true);
	}
}
