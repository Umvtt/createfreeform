package dev.freeform.content.drive;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.IDisplayAssemblyExceptions;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.data.ContraptionSyncLimiting;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;

import dev.freeform.Freeform;
import dev.freeform.api.NodeVisit;
import dev.freeform.api.RouteController;
import dev.freeform.api.RouteHandle;
import dev.freeform.api.RouteNode;
import dev.freeform.api.RoutePhase;
import dev.freeform.api.RouteStop;
import dev.freeform.api.RunMode;
import dev.freeform.content.carriage.CarriageBlock;
import dev.freeform.content.contraption.FreeformContraption;
import dev.freeform.content.contraption.FreeformContraptionEntity;
import dev.freeform.content.waypoint.LinkedNode;
import dev.freeform.core.NodeConfig;
import dev.freeform.core.RouteBrain;
import dev.freeform.core.RoutePlan;
import dev.freeform.core.RouteReader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class RouteDriveBlockEntity extends KineticBlockEntity
	implements LinkedNode, LinkedNode.RouteStart, RouteHandle, TransformableBlockEntity, IDisplayAssemblyExceptions {

	private static final int RETRY_TICKS = 60;

	private final Links links = new Links();
	private final RouteBrain brain = new RouteBrain();
	private ScrollOptionBehaviour<RunMode> modeBox;
	private SecondScrollOption<PlaceMode> placeBox;

	/** The moving build, as long as it is loaded. */
	@Nullable
	private FreeformContraptionEntity build;
	@Nullable
	private UUID buildId;
	/** The last build that became blocks. After a crash an old copy of it can come back. */
	@Nullable
	private UUID placedId;
	/** The way the shaft last turned: 1, -1, or 0 if it never did. */
	private int lastWay;
	/** Set by a hand, a change of speed or redstone. Without it a build in the making would run off. */
	private boolean armed;
	/** Where the build stands while it is made of blocks. */
	private BlockPos restNode;
	private int cooldown;
	private boolean announced;
	private AssemblyException lastException;
	/** Why the moving build can't become blocks where it rests. */
	@Nullable
	private Component placeProblem;

	@Nullable
	private RoutePlan plan;
	@Nullable
	private Component problem;
	/** The last plan that worked. Calls are numbers of its nodes, and it fills in for land that is not loaded. */
	@Nullable
	private RoutePlan known;
	private boolean stale = true;
	private long planTime;

	public RouteDriveBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
		restNode = pos;
		setLazyTickRate(20);
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
		super.addBehaviours(behaviours);
		modeBox = new ScrollOptionBehaviour<>(RunMode.class, Freeform.text("run_mode"), this,
			new DriveValueSlot(true));
		modeBox.withCallback(i -> modeChanged());
		behaviours.add(modeBox);
		placeBox = new SecondScrollOption<>(PlaceMode.class, Freeform.text("place_mode"), this,
			new DriveValueSlot(false));
		behaviours.add(placeBox);
	}

	// Running

	@Override
	public void tick() {
		super.tick();
		if (level.isClientSide)
			return;
		if (build != null && build.isRemoved())
			build = null;
		boolean controlled = tickControllers();
		RunMode mode = controlled ? RunMode.ON_CALL : modeBox.get();
		if (build != null) {
			build.updateFromDrive(getSpeed(), brain.powered, mode, placeBox.get());
			return;
		}
		if (buildId != null)
			return;
		if (brain.mode != mode) {
			brain.mode = mode;
			brain.target = -1;
			brain.direction = 0;
		}
		tickPlaced();
	}

	private boolean tickControllers() {
		boolean controlled = false;
		for (Direction side : Direction.values()) {
			BlockPos pos = worldPosition.relative(side);
			if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof RouteController controller)
				|| !worldPosition.equals(controller.attachedDrive()))
				continue;
			controller.controlTick(this);
			controlled |= controller.isControlling();
		}
		return controlled;
	}

	private void tickPlaced() {
		if (!armed || getSpeed() == 0)
			return;
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		if (brain.wait > 0) {
			brain.wait--;
			return;
		}
		RoutePlan plan = plan(false);
		if (plan == null)
			return;
		int node = plan.indexOf(restNode);
		if (node == -1) {
			restNode = worldPosition;
			node = 0;
		}
		if (!brain.wantsToLeave(node))
			return;
		if (!level.isLoaded(plan.entry(node).pos()))
			return;
		NodeVisit visit = new NodeVisit(this, node, true);
		boolean[] held = new boolean[1];
		NodeConfig.forEachModule(level, plan.entry(node).pos(), module -> held[0] |= module.holdsDeparture(visit));
		if (!held[0])
			start();
	}

	/** Turns the blocks on the carriage into a moving build. */
	private void start() {
		RoutePlan plan = plan(true);
		if (plan == null) {
			fail(problem);
			return;
		}
		int node = findCarriage(plan);
		if (node == -1) {
			fail(Freeform.text("problem.no_carriage"));
			return;
		}
		RoutePlan.Entry entry = plan.entry(node);
		BlockPos carriage = entry.carriagePos();
		FreeformContraption contraption =
			new FreeformContraption(level.getBlockState(carriage).getValue(CarriageBlock.FACING), entry.pos());
		try {
			if (!contraption.assemble(level, carriage)) {
				cooldown = RETRY_TICKS;
				return;
			}
		} catch (AssemblyException e) {
			lastException = e;
			cooldown = RETRY_TICKS;
			sendData();
			return;
		}
		lastException = null;
		if (contraption.writeNBT(level.registryAccess(), true).sizeInBytes() > ContraptionSyncLimiting.LIMIT * 4L) {
			fail(Freeform.text("problem.too_much_data"));
			return;
		}
		contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
		build = FreeformContraptionEntity.create(level, contraption, worldPosition, plan, node, brain, getSpeed());
		buildId = build.getUUID();
		level.addFreshEntity(build);
		AllSoundEvents.CONTRAPTION_ASSEMBLE.playOnServer(level, carriage);
		notifyUpdate();
	}

	private void fail(@Nullable Component message) {
		cooldown = RETRY_TICKS;
		lastException = message == null ? null : new AssemblyException(message);
		sendData();
	}

	/** The node that has the carriage on it: where it was left, or anywhere else on the route. */
	private int findCarriage(RoutePlan plan) {
		int expected = plan.indexOf(restNode);
		if (expected != -1 && hasCarriage(plan, expected))
			return expected;
		for (int i = 0; i < plan.size(); i++)
			if (hasCarriage(plan, i))
				return i;
		return -1;
	}

	private boolean hasCarriage(RoutePlan plan, int node) {
		BlockPos pos = plan.entry(node).carriagePos();
		return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof CarriageBlock;
	}

	/** A click with an empty hand. */
	public void toggle(Player player) {
		if (buildId != null) {
			if (build == null) {
				player.displayClientMessage(Freeform.text("drive.far_away").withStyle(ChatFormatting.RED), true);
				return;
			}
			build.askToPlace(player);
			return;
		}
		armed = true;
		cooldown = 0;
		brain.halted = false;
		if (getSpeed() == 0) {
			player.displayClientMessage(Freeform.text("drive.no_rotation"), true);
			return;
		}
		RoutePlan plan = plan(true);
		if (plan == null) {
			fail(problem);
			cooldown = 0;
			player.displayClientMessage(problem.copy().withStyle(ChatFormatting.RED), true);
			return;
		}
		if (findCarriage(plan) == -1)
			player.displayClientMessage(Freeform.text("problem.no_carriage").withStyle(ChatFormatting.RED), true);
		else if (!brain.wantsToLeave(Math.max(0, plan.indexOf(restNode))))
			player.displayClientMessage(Freeform.text("drive.ready." + brain.mode.name().toLowerCase(java.util.Locale.ROOT)),
				true);
		setChanged();
	}

	/** Told by the build, for the goggles. */
	public void reportPlacing(@Nullable Component problem) {
		if (Objects.equals(problem, placeProblem))
			return;
		placeProblem = problem;
		sendData();
	}

	@Nullable
	public Component placeProblem() {
		return placeProblem;
	}

	/** True if no waypoint is left to go to. Not if the route just isn't loaded. */
	public boolean hasNoRoute() {
		BlockPos next = nextNode();
		return next == null || level.isLoaded(next) && !(level.getBlockEntity(next) instanceof RouteNode);
	}

	/** True if this drive knows the build, or takes it in now. A second build on one drive is not taken. */
	public boolean attach(FreeformContraptionEntity entity) {
		if (build == entity)
			return true;
		if (buildId != null && !buildId.equals(entity.getUUID()))
			return false;
		build = entity;
		if (buildId == null)
			rejoin(entity.plan());
		buildId = entity.getUUID();
		notifyUpdate();
		return true;
	}

	/** A new drive in the place of a broken one: links up with what is left of the route its build is on. */
	private void rejoin(@Nullable RoutePlan old) {
		if (old == null || !links.isEmpty())
			return;
		for (int i = 1; i < old.size(); i++) {
			LinkedNode first = LinkedNode.at(level, old.entry(i)
				.pos());
			if (first == null || first == this || first.previousNode() != null
				|| LinkedNode.checkLink(this, first) != null)
				continue;
			LinkedNode.link(this, first);
			break;
		}
		LinkedNode last = LinkedNode.at(level, old.entry(old.size() - 1)
			.pos());
		if (old.isLoop() && last != null && last != this && last.nextNode() == null
			&& LinkedNode.checkLink(last, this) == null)
			LinkedNode.link(last, this);
	}

	/** True if this is an old copy of a build that stands as blocks by now, or moves on under another id. */
	public boolean isLeftover(FreeformContraptionEntity entity) {
		if (!entity.getUUID().equals(placedId))
			return false;
		if (buildId != null)
			return !buildId.equals(placedId);
		// Only if the blocks are really there. They could be the part that was not saved.
		RoutePlan plan = plan(false);
		int node = plan == null ? -1 : plan.indexOf(restNode);
		return node != -1 && hasCarriage(plan, node);
	}

	/** The build became blocks again, at a node or somewhere on the way (then {@code node} is -1). */
	public void buildPlaced(FreeformContraptionEntity entity, RouteBrain state, int node, boolean keepRunning) {
		if (buildId != null && !buildId.equals(entity.getUUID()))
			return;
		RoutePlan plan = entity.plan();
		brain.read(state.write());
		brain.placeRequested = false;
		brain.lost = false;
		placeProblem = null;
		build = null;
		buildId = null;
		placedId = entity.getUUID();
		if (plan != null)
			known = plan;
		stale = true;
		if (!keepRunning)
			brain.endTrip();
		if (plan != null && node != -1)
			restNode = plan.entry(node).pos();
		armed = keepRunning && node != -1;
		cooldown = 5;
		notifyUpdate();
	}

	/** The build is gone for another reason, for example a command. */
	public void buildLost(FreeformContraptionEntity entity) {
		if (!entity.getUUID().equals(buildId))
			return;
		build = null;
		buildId = null;
		placeProblem = null;
		armed = false;
		restNode = worldPosition;
		notifyUpdate();
	}

	@Override
	public void onSpeedChanged(float previous) {
		super.onSpeedChanged(previous);
		if (level == null || level.isClientSide)
			return;
		float speed = getSpeed();
		if (speed != 0) {
			armed = true;
			cooldown = 0;
			// Not from the speed before: a shaft that is turned around stands still in between.
			int way = speed > 0 ? 1 : -1;
			if (build == null)
				brain.faceForward(speed > 0);
			else if (lastWay != 0 && way != lastWay)
				build.reverse();
			lastWay = way;
		}
	}

	public void redstoneChanged() {
		boolean powered = level.hasNeighborSignal(worldPosition);
		if (powered == brain.powered)
			return;
		RouteBrain active = activeBrain();
		active.powered = powered;
		brain.powered = powered;
		armed = true;
		cooldown = 0;
		if (powered && active.mode == RunMode.STEP)
			active.requestStep();
		if (powered && active.mode == RunMode.ON_CALL)
			call(0);
		changed();
	}

	private void modeChanged() {
		if (level != null && !level.isClientSide)
			setChanged();
	}

	@Override
	public void destroy() {
		super.destroy();
		if (!level.isClientSide)
			LinkedNode.remove(this);
	}

	// What others ask

	/** The route as it is now. Null if there is none yet; then {@link #problem} says why. */
	@Nullable
	public RoutePlan plan(boolean fresh) {
		if (level == null)
			return plan;
		long now = level.getGameTime();
		if (fresh || stale || now - planTime > 20 || now < planTime) {
			planTime = now;
			stale = false;
			RouteReader.Result result = RouteReader.read(level, worldPosition, known);
			plan = result.plan();
			problem = result.problem();
			if (plan != null && !plan.equals(known)) {
				if (known != null && buildId == null)
					brain.remap(known, plan);
				known = plan;
			}
		}
		return plan;
	}

	@Override
	public int nodeAt(BlockPos nodePos) {
		RoutePlan plan = activePlan();
		return plan == null ? -1 : plan.indexOf(nodePos);
	}

	@Nullable
	private RoutePlan activePlan() {
		return build != null && build.plan() != null ? build.plan() : plan(false);
	}

	private RouteBrain activeBrain() {
		return build != null ? build.brain() : brain;
	}

	private void changed() {
		if (build != null)
			build.stateChanged();
		notifyUpdate();
	}

	@Override
	public RoutePhase phase() {
		if (build != null)
			return build.phase();
		if (buildId != null)
			return RoutePhase.AWAY;
		RoutePlan plan = plan(false);
		if (plan == null)
			return RoutePhase.NO_ROUTE;
		int node = Math.max(0, plan.indexOf(restNode));
		if (!hasCarriage(plan, node))
			return level.isLoaded(plan.entry(node).carriagePos()) ? RoutePhase.NO_ROUTE : RoutePhase.AWAY;
		if (brain.halted || getSpeed() == 0)
			return RoutePhase.HALTED;
		return RoutePhase.PLACED;
	}

	@Override
	public RunMode runMode() {
		return activeBrain().mode;
	}

	@Override
	public int nodeCount() {
		RoutePlan plan = activePlan();
		return plan == null ? 0 : plan.size();
	}

	@Override
	public int currentNode() {
		if (build != null)
			return build.currentNode();
		return Math.max(0, nodeAt(restNode));
	}

	@Override
	public int targetNode() {
		return activeBrain().target;
	}

	@Override
	public List<RouteStop> stops() {
		RoutePlan plan = activePlan();
		return plan == null ? List.of() : plan.stops();
	}

	@Override
	public boolean call(int node) {
		if (build == null && buildId != null)
			return false;
		RoutePhase phase = phase();
		if (node == currentNode() && phase != RoutePhase.MOVING && !activeBrain().isOnTrip())
			return false;
		if (!activeBrain().call(node, nodeCount()))
			return false;
		armed = true;
		changed();
		return true;
	}

	@Override
	public List<Integer> pendingCalls() {
		return activeBrain().calls();
	}

	@Override
	public void clearCalls() {
		activeBrain().clearCalls();
		changed();
	}

	@Override
	public void setHalted(boolean halted) {
		if (activeBrain().halted == halted)
			return;
		activeBrain().halted = halted;
		changed();
	}

	@Override
	public boolean isHalted() {
		return activeBrain().halted;
	}

	@Override
	public AssemblyException getLastAssemblyException() {
		return lastException;
	}

	// The drive as a node

	@Override
	public Links links() {
		return links;
	}

	@Override
	public void linksChanged() {
		stale = true;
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
		return getBlockState().getValue(RouteDriveBlock.FACING);
	}

	@Override
	public void lazyTick() {
		super.lazyTick();
		if (level.isClientSide && links.refreshRail(this))
			invalidateRenderBoundingBox();
		if (!level.isClientSide && !announced) {
			announced = true;
			brain.powered = level.hasNeighborSignal(worldPosition);
		}
		if (!level.isClientSide && buildId == null)
			lookForCarriage();
	}

	/** Someone may have put the carriage on another node by hand. */
	private void lookForCarriage() {
		RoutePlan plan = plan(false);
		if (plan == null)
			return;
		int node = findCarriage(plan);
		if (node == -1 || plan.entry(node).pos().equals(restNode)
			|| !level.isLoaded(plan.entry(Math.max(0, plan.indexOf(restNode))).carriagePos()))
			return;
		restNode = plan.entry(node).pos();
		setChanged();
	}

	@Override
	protected AABB createRenderBoundingBox() {
		return links.bounds(worldPosition);
	}

	@Override
	public void transform(BlockEntity blockEntity, StructureTransform transform) {
		links.transform(transform);
		restNode = worldPosition;
		buildId = null;
		placedId = null;
		known = null;
		stale = true;
		notifyUpdate();
	}

	@Override
	protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.write(tag, registries, clientPacket);
		links.write(tag);
		tag.put("Brain", brain.write());
		tag.putLong("RestNode", restNode.subtract(worldPosition).asLong());
		tag.putBoolean("Armed", armed);
		if (buildId != null)
			tag.putUUID("Build", buildId);
		if (placedId != null)
			tag.putUUID("Placed", placedId);
		tag.putByte("LastWay", (byte) lastWay);
		if (known != null)
			tag.put("Plan", known.write());
		AssemblyException.write(tag, registries, lastException);
		if (placeProblem != null)
			tag.putString("PlaceProblem", Component.Serializer.toJson(placeProblem, registries));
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
		brain.read(tag.getCompound("Brain"));
		restNode = worldPosition.offset(BlockPos.of(tag.getLong("RestNode")));
		armed = tag.getBoolean("Armed");
		buildId = tag.hasUUID("Build") ? tag.getUUID("Build") : null;
		placedId = tag.hasUUID("Placed") ? tag.getUUID("Placed") : null;
		lastWay = Integer.signum(tag.getByte("LastWay"));
		lastException = AssemblyException.read(tag, registries);
		placeProblem =
			tag.contains("PlaceProblem") ? Component.Serializer.fromJson(tag.getString("PlaceProblem"), registries) : null;
		known = RoutePlan.read(tag.getCompound("Plan"));
		stale = true;
		if (clientPacket && hasLevel() && links.refreshRail(this))
			invalidateRenderBoundingBox();
	}

	@Override
	public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
		boolean added = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
		RoutePlan plan = plan(false);
		tooltip.add(Component.literal("    ").append(plan == null ? problem.copy().withStyle(ChatFormatting.GOLD)
			: Freeform.text(plan.isLoop() ? "goggles.loop" : "goggles.route", plan.size(), plan.stops().size())
				.withStyle(ChatFormatting.GRAY)));
		if (placeProblem != null) {
			tooltip.add(Component.literal("    ")
				.append(Freeform.text("goggles.place_problem")
					.withStyle(ChatFormatting.GOLD)));
			tooltip.add(Component.literal("    ")
				.append(placeProblem.copy()
					.withStyle(ChatFormatting.GRAY)));
		}
		return added || plan != null || problem != null;
	}
}
