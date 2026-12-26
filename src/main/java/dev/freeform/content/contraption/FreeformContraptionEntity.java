package dev.freeform.content.contraption;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.utility.ServerSpeedProvider;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import dev.freeform.Freeform;
import dev.freeform.FreeformConfig;
import dev.freeform.api.NodeModule;
import dev.freeform.api.NodeVisit;
import dev.freeform.api.RouteHandle;
import dev.freeform.api.RoutePhase;
import dev.freeform.api.RouteStop;
import dev.freeform.api.RunMode;
import dev.freeform.content.drive.PlaceMode;
import dev.freeform.content.drive.RouteDriveBlockEntity;
import dev.freeform.core.NodeConfig;
import dev.freeform.core.RouteBrain;
import dev.freeform.core.RoutePlan;
import dev.freeform.core.math.GridTurn;
import dev.freeform.core.math.Motion;
import dev.freeform.core.math.Pose;
import dev.freeform.core.math.Quat;
import dev.freeform.core.math.V3;
import dev.freeform.registry.FreeformEntityTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * A build on its way along a route. It stands exactly where the route says, so it can't wobble or drift. The server
 * sends its state now and then; in between, clients move it with the same maths.
 */
public class FreeformContraptionEntity extends AbstractContraptionEntity implements RouteHandle {
	// The plan has to come first: clients read these in this order.
	private static final EntityDataAccessor<CompoundTag> PLAN =
		SynchedEntityData.defineId(FreeformContraptionEntity.class, EntityDataSerializers.COMPOUND_TAG);
	private static final EntityDataAccessor<CompoundTag> STATE =
		SynchedEntityData.defineId(FreeformContraptionEntity.class, EntityDataSerializers.COMPOUND_TAG);

	private static final int SYNC_TICKS = 10;
	private static final int SMOOTH_TICKS = 15;
	private static final int IDLE_TICKS = 20;
	/** How long a build without a drive or a route waits for a new one. */
	private static final int LOST_TICKS = 200;
	/** How far a build moves aside to become blocks: when a player asks, and by itself. */
	private static final int FAR = 8;
	private static final int NEAR = 3;
	private static final List<BlockPos> AROUND = BlockPos.betweenClosedStream(-FAR, -FAR, -FAR, FAR, FAR, FAR)
		.map(BlockPos::immutable)
		.filter(pos -> pos.distSqr(BlockPos.ZERO) <= FAR * FAR)
		.sorted(Comparator.<BlockPos>comparingDouble(pos -> pos.distSqr(BlockPos.ZERO))
			.thenComparing(pos -> -pos.getY()))
		.toList();

	@Nullable
	private RoutePlan plan;
	@Nullable
	private Motion motion;
	private RouteBrain brain = new RouteBrain();
	private BlockPos drivePos = BlockPos.ZERO;
	private float rpm;
	private PlaceMode placeMode = PlaceMode.NEVER;
	private int idle;
	private boolean held;
	private boolean syncSoon;
	private boolean announced;
	private boolean triedToPlace;
	private int lostTicks;
	/** Who wants it to become blocks, to tell them how that goes. */
	@Nullable
	private UUID askedBy;

	private Quat turn = Quat.IDENTITY;
	private Quat previousTurn = Quat.IDENTITY;
	/** Client: what is left of the last correction. */
	private V3 posError = V3.ZERO;
	private Quat turnError = Quat.IDENTITY;

	public FreeformContraptionEntity(EntityType<?> type, Level level) {
		super(type, level);
	}

	public static FreeformContraptionEntity create(Level level, Contraption contraption, BlockPos drivePos,
		RoutePlan plan, int node, RouteBrain brain, float rpm) {
		FreeformContraptionEntity entity =
			new FreeformContraptionEntity(FreeformEntityTypes.FREEFORM_CONTRAPTION.get(), level);
		entity.drivePos = drivePos;
		entity.rpm = rpm;
		entity.brain.read(brain.write());
		entity.setPlan(plan);
		entity.motion = new Motion(plan.route(), node);
		entity.setContraption(contraption);
		entity.showPose(entity.motion.pose());
		entity.previousTurn = entity.turn;
		entity.sendState();
		return entity;
	}

	// Moving

	@Override
	protected void tickContraption() {
		previousTurn = turn;
		tickActors();
		if (!isAlive() || motion == null || plan == null)
			return;
		if (level().isClientSide)
			tickClient();
		else
			tickServer();
	}

	private void tickClient() {
		if (!isStalled() && !motion.isResting())
			motion.step(order(), ServerSpeedProvider.get(), SILENT);
		posError = posError.length() < 1e-4 ? V3.ZERO : posError.scale(0.75);
		turnError = turnError.near(Quat.IDENTITY) ? Quat.IDENTITY : turnError.slerp(Quat.IDENTITY, 0.25);
		Pose pose = motion.pose();
		showPose(new Pose(pose.pos().add(posError), turnError.mul(pose.turn())));
	}

	private void tickServer() {
		boolean orphan = false;
		boolean lost = false;
		if (level().isLoaded(drivePos)) {
			RouteDriveBlockEntity drive = drive();
			if (drive != null && drive.isLeftover(this)) {
				discard();
				return;
			}
			orphan = drive == null || !drive.attach(this);
			lost = !orphan && drive.hasNoRoute();
		}
		if (lost != brain.lost) {
			brain.lost = lost;
			syncSoon = true;
		}
		// Without a route it still goes on to the point ahead, where it has the best chance to fit.
		if (!orphan && (!lost || isUnderway()))
			lostTicks = 0;
		else if (becomeBlocksAlone())
			return;
		if (isStalled()) {
			setContraptionMotion(Vec3.ZERO);
			return;
		}
		if (!announced) {
			announced = true;
			visit(motion.node(), true, NodeModule::onArrive);
		}
		boolean blocked = orphan || !isLandAheadReady();
		if (blocked != brain.blocked) {
			brain.blocked = blocked;
			syncSoon = true;
		}
		if (motion.isResting() && !leaveNode()) {
			setContraptionMotion(Vec3.ZERO);
			if (syncSoon)
				sendState();
			return;
		}
		Vec3 before = position();
		motion.step(order(), 1, EVENTS);
		showPose(motion.pose());
		setContraptionMotion(position().subtract(before));
		if (syncSoon || tickCount % SYNC_TICKS == 0)
			sendState();
	}

	/** Nobody will come for this build any more, so it may not hang in the air forever. True if it is blocks now. */
	private boolean becomeBlocksAlone() {
		lostTicks++;
		if (lostTicks % IDLE_TICKS != 0)
			return false;
		if (canPlace()) {
			placeAt(here(), false);
			return true;
		}
		return lostTicks >= LOST_TICKS && lostTicks % 100 == 0 && takeApart(NEAR) != null;
	}

	private boolean isUnderway() {
		RoutePhase phase = phase();
		return !isStalled() && (phase == RoutePhase.MOVING || phase == RoutePhase.TURNING);
	}

	/** Runs while the build rests at a node. True if it sets off now. */
	private boolean leaveNode() {
		int node = motion.node();
		if (brain.placeRequested && (!triedToPlace || tickCount % IDLE_TICKS == 0)) {
			RouteDriveBlockEntity drive = drive();
			Component problem = whyNotHere();
			if (drive != null && problem == null) {
				placeAt(here(), false);
				tellAsker(Freeform.text("drive.placed"));
				return false;
			}
			if (drive != null)
				drive.reportPlacing(problem);
			if (!triedToPlace && problem != null)
				tellAsker(Freeform.text("drive.not_here", problem)
					.withStyle(ChatFormatting.RED));
			triedToPlace = true;
		}
		if (brain.wait > 0) {
			brain.wait--;
			// Players only hear that it waits, not each tick of it. So tell them when it is over.
			if (brain.wait == 0)
				syncSoon = true;
			return false;
		}
		boolean wasHeld = held;
		held = false;
		boolean paused = rpm == 0 || brain.halted || brain.blocked || brain.lost
			|| brain.mode == RunMode.CONTINUOUS && brain.powered;
		if (!paused && !brain.isOnTrip() && !brain.wantsToLeave(node))
			paused = true;
		if (paused) {
			rest();
			return false;
		}
		held = isHeld(node);
		if (held != wasHeld)
			syncSoon = true;
		if (held) {
			idle = 0;
			return false;
		}
		refreshPlan();
		node = motion.node();
		brain.endTripAtDeadEnd(plan.route(), node);
		if (!brain.isOnTrip() && !brain.depart(plan, node)) {
			rest();
			return false;
		}
		idle = 0;
		syncSoon = true;
		RouteDriveBlockEntity drive = drive();
		if (drive != null)
			drive.reportPlacing(null);
		visit(node, true, NodeModule::onDepart);
		return true;
	}

	private void rest() {
		idle++;
		RouteDriveBlockEntity drive = drive();
		// Without the drive nobody would know where the blocks are.
		if (idle < IDLE_TICKS || placeMode == PlaceMode.NEVER || drive == null)
			return;
		if (placeMode == PlaceMode.AT_THE_DRIVE && motion.node() != 0)
			return;
		// Looking at every block costs something, so not on every tick.
		if (idle % IDLE_TICKS != 0)
			return;
		Component problem = whyNotHere();
		if (problem == null)
			placeAt(here(), true);
		else
			drive.reportPlacing(problem);
	}

	public boolean canPlace() {
		return whyNotHere() == null;
	}

	/** Why the build can't become blocks exactly as it is now. Null if it can. */
	@Nullable
	public Component whyNotHere() {
		if (contraption == null || GridTurn.exact(turn) == null)
			return Freeform.text("place_problem.tilted");
		if (position().distanceTo(Vec3.atLowerCornerOf(here())) > 0.01)
			return Freeform.text("place_problem.between");
		return whyNotAt(here());
	}

	/**
	 * What keeps a block from landing if the carriage stood here. Create itself doesn't ask: it breaks what is in the
	 * way, and can lose what is in a chest.
	 */
	@Nullable
	private Component whyNotAt(BlockPos at) {
		StructureTransform transform = transformTo(at);
		for (BlockPos local : contraption.getBlocks().keySet()) {
			BlockPos target = transform.apply(local);
			if (level().isOutsideBuildHeight(target))
				return Freeform.text("place_problem.too_high");
			if (!level().isLoaded(target))
				return Freeform.text("place_problem.not_loaded");
			BlockState there = level().getBlockState(target);
			// Create doesn't replace what can't be broken, such as light blocks.
			if (!there.canBeReplaced() || there.getDestroySpeed(level(), target) == -1)
				return Freeform.text("place_problem.in_the_way", there.getBlock()
					.getName(), target.getX(), target.getY(), target.getZ());
		}
		return null;
	}

	/** The block that the carriage is in, more or less. */
	private BlockPos here() {
		return BlockPos.containing(getAnchorVec().add(.5, .5, .5));
	}

	/**
	 * Becomes blocks right now, whatever it is doing: straightened up, and at the nearest place where nothing is in the
	 * way. Returns where, or null if there is no room anywhere near.
	 */
	@Nullable
	private BlockPos takeApart(int distance) {
		if (contraption == null)
			return null;
		BlockPos here = here();
		for (BlockPos offset : AROUND) {
			if (offset.distSqr(BlockPos.ZERO) > distance * distance)
				break;
			BlockPos at = here.offset(offset);
			if (whyNotAt(at) != null)
				continue;
			placeAt(at, false);
			return at;
		}
		return null;
	}

	/** Takes it apart for a player, and tells them how that went. */
	public void takeApart(Player player) {
		BlockPos here = here();
		BlockPos at = takeApart(FAR);
		// Its own route may have room where the way there doesn't.
		if (at == null && plan != null) {
			at = IntStream.range(0, plan.size())
				.mapToObj(node -> plan.entry(node)
					.carriagePos())
				.filter(pos -> whyNotAt(pos) == null)
				.min(Comparator.comparingDouble(here::distSqr))
				.orElse(null);
			if (at != null)
				placeAt(at, false);
		}
		if (at == null)
			player.displayClientMessage(Freeform.text("drive.no_room", whyNotAt(here))
				.withStyle(ChatFormatting.RED), true);
		else
			player.displayClientMessage(at.equals(here) ? Freeform.text("drive.placed")
				: Freeform.text("drive.placed_at", at.getX(), at.getY(), at.getZ()), true);
	}

	/** A click on the drive. On its way the build goes on to the next point first. A second click doesn't wait for that. */
	public void askToPlace(Player player) {
		if (brain.placeRequested || !isUnderway()) {
			takeApart(player);
			return;
		}
		brain.placeRequested = true;
		askedBy = player.getUUID();
		triedToPlace = false;
		syncSoon = true;
		player.displayClientMessage(Freeform.text("drive.placing"), true);
	}

	private void tellAsker(Component message) {
		Player player = askedBy == null ? null : level().getPlayerByUUID(askedBy);
		if (player != null)
			player.displayClientMessage(message, true);
	}

	/** Sneaking with a wrench takes any build apart, also one that has lost its drive. */
	@Override
	public boolean handlePlayerInteraction(Player player, BlockPos localPos, Direction side, InteractionHand hand) {
		if (!player.isShiftKeyDown() || !player.mayBuild() || !AllItems.WRENCH.isIn(player.getItemInHand(hand)))
			return super.handlePlayerInteraction(player, localPos, side, hand);
		if (!level().isClientSide)
			takeApart(player);
		return true;
	}

	/** True if the build can go on without entering land that isn't running. */
	private boolean isLandAheadReady() {
		if (!(level() instanceof ServerLevel server))
			return true;
		double ahead = 2 + Math.abs(motion.isTurningOnTheSpot() ? 0 : motion.velocity()) * 9;
		AABB box = getBoundingBox().inflate(ahead, 0, ahead);
		for (int x = SectionPos.blockToSectionCoord(box.minX); x <= SectionPos.blockToSectionCoord(box.maxX); x++)
			for (int z = SectionPos.blockToSectionCoord(box.minZ); z <= SectionPos.blockToSectionCoord(box.maxZ); z++)
				if (!server.isPositionEntityTicking(new BlockPos(SectionPos.sectionToBlockCoord(x), 0,
					SectionPos.sectionToBlockCoord(z))))
					return false;
		return true;
	}

	/** Turns into blocks with the carriage here. Everything has to fit. */
	private void placeAt(BlockPos at, boolean keepRunning) {
		RouteDriveBlockEntity drive = drive();
		int node = -1;
		for (int i = 0; plan != null && i < plan.size(); i++)
			if (plan.entry(i)
				.carriagePos()
				.equals(at) && (node == -1 || i == currentNode()))
				node = i;
		turn = GridTurn.nearest(turn)
			.toQuat();
		setPos(at.getX(), at.getY(), at.getZ());
		disassemble();
		if (drive != null)
			drive.buildPlaced(this, brain, node, keepRunning);
	}

	/** Takes over changes that were made to the route. Only at a node, so nothing jumps. */
	private void refreshPlan() {
		RouteDriveBlockEntity drive = drive();
		if (drive == null)
			return;
		RoutePlan fresh = drive.plan(true);
		if (fresh == null || fresh.equals(plan))
			return;
		int node = fresh.indexOf(plan.entry(motion.node()).pos());
		// The node it stands on was taken away, or turned so that the build would have to jump.
		if (node == -1 || !fresh.entry(node).carriagePos().equals(plan.entry(motion.node()).carriagePos()))
			return;
		brain.remap(plan, fresh);
		setPlan(fresh);
		motion = new Motion(fresh.route(), node, turn);
		syncSoon = true;
	}

	private void setPlan(RoutePlan fresh) {
		plan = fresh;
		entityData.set(PLAN, fresh.write());
	}

	private Motion.Order order() {
		int direction = brain.halted || brain.blocked ? 0 : brain.direction;
		float speed = Math.abs(rpm);
		return new Motion.Order(KineticBlockEntity.convertToLinear(speed), FreeformConfig.MAX_SPEED.get(),
			KineticBlockEntity.convertToAngular(speed), Math.toDegrees(FreeformConfig.MAX_EDGE_SPEED.get() / Math.max(1, reach())), direction, SMOOTH_TICKS,
			node -> brain.placeRequested || brain.haltsAt(plan.route(), node));
	}

	/** From the pivot to the farthest corner. */
	private double reach() {
		AABB box = contraption.bounds;
		double x = Math.max(Math.abs(box.minX - .5), Math.abs(box.maxX - .5));
		double y = Math.max(Math.abs(box.minY - .5), Math.abs(box.maxY - .5));
		double z = Math.max(Math.abs(box.minZ - .5), Math.abs(box.maxZ - .5));
		return Math.sqrt(x * x + y * y + z * z);
	}

	private boolean isHeld(int node) {
		boolean[] result = new boolean[1];
		visit(node, true, (module, visit) -> result[0] |= module.holdsDeparture(visit));
		return result[0];
	}

	private void visit(int node, boolean stopping, BiConsumer<NodeModule, NodeVisit> action) {
		BlockPos pos = plan.entry(node).pos();
		if (!level().isLoaded(pos))
			return;
		NodeVisit visit = new NodeVisit(this, node, stopping);
		NodeConfig.forEachModule(level(), pos, module -> action.accept(module, visit));
	}

	private static final Motion.Listener SILENT = new Motion.Listener() {
		@Override
		public void passed(int node) {}

		@Override
		public void arrived(int node) {}
	};

	private final Motion.Listener EVENTS = new Motion.Listener() {
		@Override
		public void passed(int node) {
			brain.pass(node);
			visit(node, false, NodeModule::onArrive);
			visit(node, false, NodeModule::onDepart);
		}

		@Override
		public void arrived(int node) {
			brain.arrive(plan.route(), node);
			idle = 0;
			triedToPlace = false;
			syncSoon = true;
			visit(node, true, NodeModule::onArrive);
		}
	};

	private void showPose(Pose pose) {
		turn = pose.turn();
		setPos(pose.pos().x(), pose.pos().y(), pose.pos().z());
	}

	/** Keeps the box around the build as it is turned now. */
	@Override
	public void setPos(double x, double y, double z) {
		super.setPos(x, y, z);
		if (contraption == null || contraption.bounds == null || turn == null)
			return;
		AABB local = contraption.bounds.move(-.5, -.5, -.5);
		Vec3 center = local.getCenter();
		V3 middle = turn.rotate(new V3(center.x, center.y, center.z));
		V3 ax = turn.rotate(new V3(local.getXsize() / 2, 0, 0));
		V3 ay = turn.rotate(new V3(0, local.getYsize() / 2, 0));
		V3 az = turn.rotate(new V3(0, 0, local.getZsize() / 2));
		double hx = Math.abs(ax.x()) + Math.abs(ay.x()) + Math.abs(az.x());
		double hy = Math.abs(ax.y()) + Math.abs(ay.y()) + Math.abs(az.y());
		double hz = Math.abs(ax.z()) + Math.abs(ay.z()) + Math.abs(az.z());
		Vec3 at = new Vec3(x + .5 + middle.x(), y + .5 + middle.y(), z + .5 + middle.z());
		setBoundingBox(new AABB(at.x - hx, at.y - hy, at.z - hz, at.x + hx, at.y + hy, at.z + hz));
		if (level().isClientSide)
			for (Entity passenger : getPassengers())
				positionRider(passenger);
	}

	// The drive

	@Nullable
	private RouteDriveBlockEntity drive() {
		return level().isLoaded(drivePos) && level().getBlockEntity(drivePos) instanceof RouteDriveBlockEntity drive ? drive
			: null;
	}

	public void updateFromDrive(float speed, boolean powered, RunMode mode, PlaceMode placeMode) {
		this.placeMode = placeMode;
		if (brain.powered != powered) {
			brain.powered = powered;
			syncSoon = true;
		}
		if (rpm != speed) {
			rpm = speed;
			syncSoon = true;
		}
		if (brain.mode != mode) {
			brain.mode = mode;
			// What it was doing no longer counts. On the way, it still goes on to the next node.
			if (motion != null && motion.isResting()) {
				brain.direction = 0;
				brain.target = -1;
			} else if (brain.direction != 0) {
				brain.target = nodeAhead();
			}
			syncSoon = true;
		}
	}

	private int nodeAhead() {
		int node = motion.node();
		if (brain.direction < 0 && motion.offset() > 0) {
			int from = plan.route().segments().get(motion.segment()).from();
			return from == node && motion.velocity() < 0 ? Math.floorMod(node - 1, plan.size()) : from;
		}
		return brain.direction > 0 ? plan.route().segments().get(motion.segment()).node() : node;
	}

	/** The drive turns the other way now. */
	public void reverse() {
		if (plan == null)
			return;
		brain.reverse(plan);
		syncSoon = true;
	}

	public void stateChanged() {
		idle = 0;
		syncSoon = true;
	}

	@Nullable
	public RoutePlan plan() {
		return plan;
	}

	public RouteBrain brain() {
		return brain;
	}

	public Quat turn() {
		return turn;
	}

	@Override
	public void remove(RemovalReason reason) {
		boolean gone = !level().isClientSide && reason.shouldDestroy() && !isRemoved();
		super.remove(reason);
		if (!gone)
			return;
		RouteDriveBlockEntity drive = drive();
		if (drive != null)
			drive.buildLost(this);
	}

	/** Without the drive's terrain check: a turned build has no single front. */
	@Override
	public boolean supportsTerrainCollision() {
		return false;
	}

	// What others ask

	@Override
	public int nodeAt(BlockPos nodePos) {
		return plan == null ? -1 : plan.indexOf(nodePos);
	}

	@Override
	public RoutePhase phase() {
		if (motion == null)
			return RoutePhase.NO_ROUTE;
		if (brain.halted || brain.blocked || rpm == 0)
			return RoutePhase.HALTED;
		if (!motion.isResting())
			return motion.isTurningOnTheSpot() ? RoutePhase.TURNING : RoutePhase.MOVING;
		return brain.wait > 0 ? RoutePhase.WAITING : RoutePhase.RESTING;
	}

	@Override
	public RunMode runMode() {
		return brain.mode;
	}

	@Override
	public int nodeCount() {
		return plan == null ? 0 : plan.size();
	}

	@Override
	public int currentNode() {
		return motion == null ? 0 : motion.node();
	}

	@Override
	public int targetNode() {
		return brain.target;
	}

	@Override
	public List<RouteStop> stops() {
		return plan == null ? List.of() : plan.stops();
	}

	@Override
	public boolean call(int node) {
		if (!brain.call(node, nodeCount()))
			return false;
		stateChanged();
		return true;
	}

	@Override
	public List<Integer> pendingCalls() {
		return brain.calls();
	}

	@Override
	public void clearCalls() {
		brain.clearCalls();
		stateChanged();
	}

	@Override
	public void setHalted(boolean halted) {
		if (brain.halted == halted)
			return;
		brain.halted = halted;
		stateChanged();
	}

	@Override
	public boolean isHalted() {
		return brain.halted;
	}

	// Sending and saving

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PLAN, new CompoundTag());
		builder.define(STATE, new CompoundTag());
	}

	private void sendState() {
		syncSoon = false;
		if (motion != null)
			entityData.set(STATE, writeState());
	}

	private CompoundTag writeState() {
		CompoundTag tag = new CompoundTag();
		tag.putInt("Segment", motion.segment());
		tag.putDouble("Offset", motion.offset());
		tag.putDouble("Velocity", motion.velocity());
		tag.putBoolean("Resting", motion.isResting());
		tag.putInt("Node", motion.node());
		Quat base = motion.base();
		tag.putDouble("X", base.x());
		tag.putDouble("Y", base.y());
		tag.putDouble("Z", base.z());
		tag.putDouble("W", base.w());
		tag.putFloat("Rpm", rpm);
		tag.put("Brain", brain.write());
		return tag;
	}

	private void readState(CompoundTag tag) {
		if (tag.isEmpty() || plan == null)
			return;
		rpm = tag.getFloat("Rpm");
		brain.read(tag.getCompound("Brain"));
		Quat base = new Quat(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"), tag.getDouble("W")).normalized();
		motion = new Motion(plan.route(), tag.getInt("Segment"), tag.getDouble("Offset"), tag.getDouble("Velocity"),
			tag.getBoolean("Resting"), tag.getInt("Node"), base);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (!level().isClientSide)
			return;
		if (PLAN.equals(key)) {
			RoutePlan fresh = RoutePlan.read(entityData.get(PLAN));
			if (fresh != null)
				plan = fresh;
		}
		if (STATE.equals(key)) {
			boolean first = motion == null;
			V3 shown = new V3(getX(), getY(), getZ());
			Quat shownTurn = turn;
			readState(entityData.get(STATE));
			if (motion == null)
				return;
			Pose pose = motion.pose();
			V3 error = shown.sub(pose.pos());
			boolean jump = first || error.length() > 4;
			posError = jump ? V3.ZERO : error;
			turnError = jump ? Quat.IDENTITY : shownTurn.mul(pose.turn().inverse());
		}
	}

	@Override
	protected void writeAdditional(CompoundTag tag, HolderLookup.Provider registries, boolean spawnPacket) {
		super.writeAdditional(tag, registries, spawnPacket);
		tag.putLong("Drive", drivePos.asLong());
		tag.putByte("PlaceMode", (byte) placeMode.ordinal());
		if (plan != null)
			tag.put("Plan", plan.write());
		if (motion != null)
			tag.put("State", writeState());
	}

	@Override
	protected void readAdditional(CompoundTag tag, boolean spawnPacket) {
		super.readAdditional(tag, spawnPacket);
		if (tag.isEmpty())
			return;
		drivePos = BlockPos.of(tag.getLong("Drive"));
		placeMode = PlaceMode.values()[Math.floorMod(tag.getByte("PlaceMode"), PlaceMode.values().length)];
		plan = RoutePlan.read(tag.getCompound("Plan"));
		readState(tag.getCompound("State"));
		announced = true;
		if (motion == null)
			return;
		if (!level().isClientSide) {
			entityData.set(PLAN, plan.write());
			sendState();
		}
		showPose(motion.pose());
		previousTurn = turn;
	}

	// How Create sees the turn

	private Quat turnAt(float partialTicks) {
		return partialTicks == 1 ? turn : previousTurn.slerp(turn, partialTicks);
	}

	private static Vec3 rotate(Quat turn, Vec3 vec) {
		if (turn == Quat.IDENTITY)
			return vec;
		V3 result = turn.rotate(new V3(vec.x, vec.y, vec.z));
		return new Vec3(result.x(), result.y(), result.z());
	}

	@Override
	public Vec3 applyRotation(Vec3 localPos, float partialTicks) {
		return rotate(turnAt(partialTicks), localPos);
	}

	@Override
	public Vec3 reverseRotation(Vec3 localPos, float partialTicks) {
		return rotate(turnAt(partialTicks).inverse(), localPos);
	}

	@Override
	public ContraptionRotationState getRotationState() {
		float[] angles = turn.toEulerXYZ();
		ContraptionRotationState state = new ContraptionRotationState();
		state.xRotation = angles[0];
		state.yRotation = angles[1];
		state.zRotation = angles[2];
		return state;
	}

	@Override
	protected StructureTransform makeStructureTransform() {
		return transformTo(here());
	}

	private StructureTransform transformTo(BlockPos at) {
		GridTurn grid = GridTurn.nearest(turn);
		return new StructureTransform(at,
			grid.axis() == 0 ? grid.degrees() : 0, grid.axis() == 1 ? grid.degrees() : 0,
			grid.axis() == 2 ? grid.degrees() : 0);
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void applyLocalTransforms(PoseStack poseStack, float partialTicks) {
		Quat now = turnAt(partialTicks);
		TransformStack.of(poseStack)
			.nudge(getId())
			.center()
			.rotate(new org.joml.Quaternionf(now.x(), now.y(), now.z(), now.w()))
			.uncenter();
	}

	@Override
	protected float getStalledAngle() {
		return 0;
	}

	/** Nothing to do: the state that is sent on its own holds more than this packet. */
	@Override
	protected void handleStallInformation(double x, double y, double z, float angle) {}

	@Override
	protected void onContraptionStalled() {
		syncSoon = true;
		super.onContraptionStalled();
	}

	/** The route alone decides where the build is. */
	@Override
	public void teleportTo(double x, double y, double z) {}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {}
}
