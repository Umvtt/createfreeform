package dev.freeform.content.controls.sequencer;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import dev.freeform.Freeform;
import dev.freeform.api.RouteController;
import dev.freeform.api.RouteHandle;
import dev.freeform.api.RoutePhase;
import dev.freeform.api.RouteStop;
import dev.freeform.content.controls.ControlsLang;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.createmod.catnip.nbt.NBTHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class RouteSequencerBlockEntity extends SmartBlockEntity implements RouteController, IHaveGoggleInformation {
	private static final ResourceLocation DRIVE_ID = Freeform.id("route_drive");
	/** A pulse is forgotten if the route doesn't ask for it soon, so that it can't start something much later. */
	private static final int PULSE_TICKS = 3;
	private static final int DRUM_DEGREES_PER_STEP = 45;

	private List<SequenceStep> steps = SequenceStep.tidy(List.of());
	private StartMode startMode = StartMode.ON_PULSE;

	/** Server only. */
	private final SequenceRunner runner = new SequenceRunner();
	private int pulseTicks;

	/** Known on both sides: 1 to 12, or 0 when idle. */
	private int currentStep;
	private boolean blocked;
	private List<RouteStop> stops = List.of();
	/** Client only: how far the drum has rolled, in degrees. */
	private final LerpedFloat drum = LerpedFloat.linear();

	public RouteSequencerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
		setLazyTickRate(20);
		loadRunner();
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

	public List<SequenceStep> getSteps() {
		return steps;
	}

	public StartMode getStartMode() {
		return startMode;
	}

	/** The stops of the route as of the last second. */
	public List<RouteStop> getStops() {
		return stops;
	}

	public int getCurrentStep() {
		return currentStep;
	}

	public void setProgram(List<SequenceStep> newSteps, StartMode newStartMode) {
		List<SequenceStep> tidy = SequenceStep.tidy(newSteps);
		if (tidy.equals(steps) && newStartMode == startMode)
			return;
		steps = tidy;
		startMode = newStartMode;
		loadRunner();
		currentStep = 0;
		blocked = false;
		sendChange();
	}

	private void loadRunner() {
		runner.setProgram(steps.stream()
			.map(step -> new SequenceRunner.Step(step.type(), step.value()))
			.toList(), startMode);
	}

	void onPulse() {
		pulseTicks = PULSE_TICKS;
	}

	@Override
	public BlockPos attachedDrive() {
		return worldPosition.relative(getBlockState().getValue(RouteSequencerBlock.FACING)
			.getOpposite());
	}

	private boolean isNextToDrive() {
		return level != null && BuiltInRegistries.BLOCK.getKey(level.getBlockState(attachedDrive())
			.getBlock())
			.equals(DRIVE_ID);
	}

	/** A printed schematic brings POWERED along as it was when it was saved. */
	@Override
	public void initialize() {
		super.initialize();
		if (level.isClientSide)
			return;
		boolean powered = level.hasNeighborSignal(worldPosition);
		if (getBlockState().getValue(RouteSequencerBlock.POWERED) != powered)
			level.setBlock(worldPosition, getBlockState().setValue(RouteSequencerBlock.POWERED, powered),
				Block.UPDATE_CLIENTS);
	}

	@Override
	public void tick() {
		super.tick();
		if (pulseTicks > 0)
			pulseTicks--;
		if (level != null && level.isClientSide)
			drum.tickChaser();
	}

	public float drum(float partialTicks) {
		return drum.getValue(partialTicks);
	}

	@Override
	public void controlTick(RouteHandle route) {
		if (level == null || level.isClientSide)
			return;
		boolean pulsed = pulseTicks > 0;
		pulseTicks = 0;
		runner.tick(new RunnerRoute(route), getBlockState().getValue(RouteSequencerBlock.POWERED), pulsed);
		showRunner();
	}

	/** Passes a new step or program on to players and comparators, and saves it. */
	private void sendChange() {
		if (level == null)
			return;
		level.blockEntityChanged(worldPosition);
		level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		sendData();
	}

	private void showRunner() {
		int step = runner.currentStep() + 1;
		if (step == currentStep && runner.isBlocked() == blocked)
			return;
		currentStep = step;
		blocked = runner.isBlocked();
		sendChange();
	}

	@Override
	public void lazyTick() {
		super.lazyTick();
		if (level == null || level.isClientSide || !level.isLoaded(attachedDrive()))
			return;

		if (!isNextToDrive()) {
			runner.stop();
			showRunner();
			updateStops(List.of());
			return;
		}

		// The runner's timer has to be saved now and then.
		if (currentStep > 0)
			level.blockEntityChanged(worldPosition);
		RouteHandle route = RouteHandle.ofNode(level, attachedDrive());
		if (route != null)
			updateStops(List.copyOf(route.stops()));
	}

	private void updateStops(List<RouteStop> newStops) {
		if (newStops.equals(stops))
			return;
		stops = newStops;
		sendData();
	}

	/** The route as the runner sees it. */
	private class RunnerRoute implements SequenceRunner.Route {
		private final RouteHandle route;

		RunnerRoute(RouteHandle route) {
			this.route = route;
		}

		@Override
		public int currentNode() {
			return route.currentNode();
		}

		@Override
		public boolean isResting() {
			RoutePhase phase = route.phase();
			return phase == RoutePhase.RESTING || phase == RoutePhase.PLACED;
		}

		@Override
		public boolean isCalled(int node) {
			return route.pendingCalls()
				.contains(node) || !isResting() && route.targetNode() == node;
		}

		@Override
		public boolean call(int node) {
			return route.call(node);
		}

		@Override
		public int nodeOf(int step) {
			RouteStop stop = steps.get(step)
				.findStop(route.stops(), worldPosition);
			return stop == null ? -1 : stop.node();
		}

		@Override
		public List<Integer> stopNodes() {
			return route.stops()
				.stream()
				.map(RouteStop::node)
				.sorted()
				.toList();
		}
	}

	@Override
	public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
		ControlsLang.builder()
			.add(getBlockState().getBlock()
				.getName())
			.forGoggles(tooltip);

		if (!isNextToDrive()) {
			ControlsLang.translate("sequencer.no_drive")
				.style(ChatFormatting.RED)
				.forGoggles(tooltip, 1);
			return true;
		}

		if (currentStep > 0 && currentStep <= steps.size()) {
			ControlsLang.translate("sequencer.current_step", currentStep, describe(steps.get(currentStep - 1)))
				.style(ChatFormatting.GRAY)
				.forGoggles(tooltip, 1);
			if (blocked)
				ControlsLang.translate("sequencer.blocked")
					.style(ChatFormatting.GOLD)
					.forGoggles(tooltip, 1);
			return true;
		}

		boolean empty = steps.get(0)
			.type() == StepType.END;
		ControlsLang.translate(empty ? "sequencer.empty" : "sequencer.idle." + startMode.id())
			.style(ChatFormatting.GRAY)
			.forGoggles(tooltip, 1);
		return true;
	}

	/** What a step is doing, in words. */
	private Component describe(SequenceStep step) {
		String key = "sequencer.doing." + step.type()
			.id();
		return switch (step.type()) {
		case GO_TO -> {
			RouteStop stop = step.findStop(stops, worldPosition);
			String name = stop == null ? step.stopName() : stop.name();
			yield name.isEmpty() ? ControlsLang.component("sequencer.no_stop_picked") : ControlsLang.component(key, name);
		}
		case WAIT -> ControlsLang.component(key, StepType.WAIT.formatValue(step.value()));
		default -> ControlsLang.component(key);
		};
	}

	private void writeProgram(CompoundTag tag) {
		tag.put("Steps", SequenceStep.writeAll(steps));
		NBTHelper.writeEnum(tag, "StartMode", startMode);
	}

	@Override
	public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
		super.writeSafe(tag, registries);
		writeProgram(tag);
	}

	@Override
	protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.write(tag, registries, clientPacket);
		writeProgram(tag);
		if (clientPacket) {
			tag.putInt("CurrentStep", currentStep);
			tag.putBoolean("Blocked", blocked);
			tag.put("Stops", writeStops());
			return;
		}

		SequenceRunner.State state = runner.getState();
		if (!state.running())
			return;
		CompoundTag runnerTag = new CompoundTag();
		runnerTag.putInt("Step", state.step());
		runnerTag.putBoolean("Begun", state.begun());
		runnerTag.putInt("Timer", state.timer());
		runnerTag.putBoolean("CallSent", state.callSent());
		runnerTag.putInt("Target", state.target());
		runnerTag.putIntArray("Repeats", state.repeats());
		tag.put("Runner", runnerTag);
	}

	@Override
	protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
		super.read(tag, registries, clientPacket);
		steps = SequenceStep.readAll(tag.getList("Steps", Tag.TAG_COMPOUND));
		startMode = NBTHelper.readEnum(tag, "StartMode", StartMode.class);
		if (clientPacket) {
			int step = tag.getInt("CurrentStep");
			if (step != currentStep)
				drum.chase(drum.getChaseTarget() + DRUM_DEGREES_PER_STEP, .2f, Chaser.EXP);
			currentStep = step;
			blocked = tag.getBoolean("Blocked");
			stops = readStops(tag.getList("Stops", Tag.TAG_COMPOUND));
			return;
		}

		loadRunner();
		if (tag.contains("Runner", Tag.TAG_COMPOUND)) {
			CompoundTag runnerTag = tag.getCompound("Runner");
			runner.restore(new SequenceRunner.State(true, runnerTag.getInt("Step"), runnerTag.getBoolean("Begun"),
				runnerTag.getInt("Timer"), runnerTag.getBoolean("CallSent"), runnerTag.getInt("Target"),
				runnerTag.getIntArray("Repeats")));
		}
		currentStep = runner.currentStep() + 1;
		blocked = false;
	}

	private ListTag writeStops() {
		ListTag list = new ListTag();
		for (RouteStop stop : stops) {
			CompoundTag stopTag = new CompoundTag();
			stopTag.putInt("Node", stop.node());
			stopTag.putString("Name", stop.name());
			stopTag.put("Pos", NbtUtils.writeBlockPos(stop.pos()));
			list.add(stopTag);
		}
		return list;
	}

	private static List<RouteStop> readStops(ListTag list) {
		List<RouteStop> stops = new ArrayList<>();
		for (int i = 0; i < list.size(); i++) {
			CompoundTag stopTag = list.getCompound(i);
			NbtUtils.readBlockPos(stopTag, "Pos")
				.ifPresent(pos -> stops.add(new RouteStop(stopTag.getInt("Node"), stopTag.getString("Name"), pos)));
		}
		return stops;
	}
}
