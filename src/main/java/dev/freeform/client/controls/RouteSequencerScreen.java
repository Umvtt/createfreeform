package dev.freeform.client.controls;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import com.simibubi.create.foundation.gui.widget.SelectionScrollInput;

import dev.freeform.api.RouteStop;
import dev.freeform.client.render.FreeformGuiTextures;
import dev.freeform.client.render.FreeformGuiTextures.Icon;
import dev.freeform.content.controls.ControlsLang;
import dev.freeform.content.controls.FreeformControls;
import dev.freeform.content.controls.sequencer.ConfigureRouteSequencerPacket;
import dev.freeform.content.controls.sequencer.RouteSequencerBlockEntity;
import dev.freeform.content.controls.sequencer.SequenceStep;
import dev.freeform.content.controls.sequencer.StartMode;
import dev.freeform.content.controls.sequencer.StepType;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.createmod.catnip.gui.element.ScreenElement;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** The list of steps. The buttons below work on the selected step; a click on a number selects one. */
public class RouteSequencerScreen extends AbstractSimiScreen {
	private static final FreeformGuiTextures BACKGROUND = FreeformGuiTextures.ROUTE_SEQUENCER;
	private static final int ROWS = 5;
	private static final int ROW_HEIGHT = 22;
	private static final int FOOTER_Y = 137;
	private static final int TEXT = FreeformGuiTextures.TEXT;
	private static final int MISSING_COLOR = 0xFF9C8C;
	/** END is not shown: the list just stops. */
	private static final List<StepType> TYPES = Arrays.stream(StepType.values())
		.filter(type -> type != StepType.END)
		.toList();

	private final RouteSequencerBlockEntity be;

	private final List<SequenceStep> stepsBefore;
	private final StartMode startModeBefore;
	/** A copy without the END. The block only changes when the server gets the packet. */
	private final List<SequenceStep> steps;
	private StartMode startMode;

	/** Index of the step in the top row. */
	private int firstStep;
	private int selected;
	private final ScrollInput[] typeInputs = new ScrollInput[ROWS];
	private final ScrollInput[] valueInputs = new ScrollInput[ROWS];
	private IconButton add;
	private IconButton remove;
	private IconButton up;
	private IconButton down;

	public RouteSequencerScreen(RouteSequencerBlockEntity be) {
		super(FreeformControls.ROUTE_SEQUENCER.get()
			.getName());
		this.be = be;
		stepsBefore = be.getSteps()
			.stream()
			.filter(step -> step.type() != StepType.END)
			.toList();
		startModeBefore = be.getStartMode();
		steps = new ArrayList<>(stepsBefore);
		startMode = startModeBefore;
		selected = steps.size() - 1;
	}

	@Override
	protected void init() {
		setWindowSize(BACKGROUND.getWidth(), BACKGROUND.getHeight());
		setWindowOffset(-20, 0);
		super.init();

		// Resizing the window has already removed the old widgets.
		Arrays.fill(typeInputs, null);
		Arrays.fill(valueInputs, null);

		add = button(10, Icon.ADD_STEP, "add", this::addStep);
		remove = button(30, Icon.REMOVE_STEP, "remove", this::removeStep);
		up = button(50, Icon.MOVE_UP, "up", () -> moveStep(-1));
		down = button(70, Icon.MOVE_DOWN, "down", () -> moveStep(1));

		addRenderableWidget(new SelectionScrollInput(guiLeft + 94, guiTop + FOOTER_Y, 92, 18)
			.forOptions(Arrays.stream(StartMode.values())
				.map(mode -> ControlsLang.component("gui.sequencer.start." + mode.id() + ".long"))
				.toList())
			.calling(state -> startMode = StartMode.values()[state])
			.titled(ControlsLang.component("gui.sequencer.start"))
			.setState(startMode.ordinal()));

		IconButton confirm = new IconButton(guiLeft + 195, guiTop + FOOTER_Y, AllIcons.I_CONFIRM);
		confirm.withCallback(this::onClose);
		addRenderableWidget(confirm);

		initRows();
	}

	private IconButton button(int x, ScreenElement icon, String key, Runnable action) {
		IconButton button = new IconButton(guiLeft + x, guiTop + FOOTER_Y, icon);
		button.withCallback(action);
		button.setToolTip(ControlsLang.component("gui.sequencer." + key));
		return addRenderableWidget(button);
	}

	// Editing

	private boolean isFull() {
		return steps.size() >= SequenceStep.MAX_STEPS;
	}

	/** Adds a step after the selected one. */
	private void addStep() {
		if (isFull())
			return;
		List<RouteStop> stops = be.getStops();
		steps.add(selected + 1,
			stops.isEmpty() ? SequenceStep.of(StepType.WAIT) : SequenceStep.goTo(stops.get(0), stops, be.getBlockPos()));
		select(selected + 1);
	}

	private void removeStep() {
		if (selected == -1)
			return;
		steps.remove(selected);
		select(selected == 0 && !steps.isEmpty() ? 0 : selected - 1);
	}

	private void moveStep(int by) {
		int to = selected + by;
		if (selected == -1 || to < 0 || to >= steps.size())
			return;
		Collections.swap(steps, selected, to);
		select(to);
	}

	/** Also scrolls to it. */
	private void select(int index) {
		selected = index;
		scrollTo(Mth.clamp(firstStep, index - ROWS + 1, Math.max(0, index)));
	}

	/** One row more than there are steps, for "Add step". */
	private int rowCount() {
		return steps.size() + (isFull() ? 0 : 1);
	}

	private void scrollTo(int index) {
		firstStep = Mth.clamp(index, 0, Math.max(0, rowCount() - ROWS));
		initRows();
	}

	// Rows

	private void initRows() {
		for (int row = 0; row < ROWS; row++)
			initRow(row);
		add.active = !isFull();
		remove.active = selected != -1;
		up.active = selected > 0;
		down.active = selected != -1 && selected < steps.size() - 1;
	}

	private int rowY(int row) {
		return guiTop + 18 + ROW_HEIGHT * row;
	}

	private void initRow(int row) {
		removeInput(typeInputs, row);
		int index = firstStep + row;
		if (index < steps.size())
			typeInputs[row] = addRenderableWidget(new SelectionScrollInput(guiLeft + 33, rowY(row) + 2, 72, 18)
				.forOptions(TYPES.stream()
					.map(type -> ControlsLang.component("gui.sequencer.step." + type.id() + ".long"))
					.toList())
				.calling(state -> changeType(row, TYPES.get(state)))
				.titled(ControlsLang.component("gui.sequencer.step"))
				.setState(TYPES.indexOf(steps.get(index)
					.type())));
		initValue(row);
	}

	private void initValue(int row) {
		removeInput(valueInputs, row);
		int index = firstStep + row;
		if (index >= steps.size())
			return;
		SequenceStep step = steps.get(index);
		int x = guiLeft + 108;
		int y = rowY(row) + 2;
		if (step.type() == StepType.GO_TO)
			valueInputs[row] = addRenderableWidget(stopInput(index, step, x, y));
		else if (step.type().hasValue)
			valueInputs[row] = addRenderableWidget(valueInput(index, step, x, y));
	}

	private void removeInput(ScrollInput[] inputs, int row) {
		if (inputs[row] != null)
			removeWidget(inputs[row]);
		inputs[row] = null;
	}

	private ScrollInput valueInput(int index, SequenceStep step, int x, int y) {
		StepType type = step.type();
		ScrollInput input = new ScrollInput(x, y, 94, 18).withRange(type.minValue, type.maxValue + 1)
			.withShiftStep(type.shiftStep)
			.withStepFunction(context -> type.scrollStep(context.currentValue, context.forward, context.shift))
			.calling(state -> steps.set(index, step.withValue(state)))
			.titled(ControlsLang.component("gui.sequencer.step." + type.id() + ".value"))
			.setState(step.value());
		if (type == StepType.REPEAT)
			input.addHint(ControlsLang.component("gui.sequencer.step.repeat.hint"));
		return input;
	}

	/** The stop that is set stays in the list when it is missing, so that opening the screen doesn't change it. */
	private ScrollInput stopInput(int index, SequenceStep step, int x, int y) {
		List<RouteStop> stops = List.copyOf(be.getStops());
		List<Component> options = new ArrayList<>();
		for (RouteStop stop : stops)
			options.add(Component.literal(stop.name()));

		RouteStop current = step.findStop(stops, be.getBlockPos());
		if (current == null)
			options.add(step.stopName()
				.isEmpty() ? missingStop(stops)
					: ControlsLang.component("gui.sequencer.stop_gone", step.stopName()));

		ScrollInput input = new SelectionScrollInput(x, y, 94, 18).forOptions(options)
			.calling(state -> steps.set(index,
				state < stops.size() ? SequenceStep.goTo(stops.get(state), stops, be.getBlockPos()) : step))
			.titled(ControlsLang.component("gui.sequencer.step.go_to.value"))
			.setState(current == null ? stops.size() : stops.indexOf(current));
		if (stops.isEmpty())
			input.addHint(ControlsLang.component("gui.sequencer.no_stops.hint"));
		return input;
	}

	private static Component missingStop(List<RouteStop> stops) {
		return ControlsLang.component(stops.isEmpty() ? "gui.sequencer.no_stops" : "gui.sequencer.pick_stop");
	}

	/** Leaves the scrolled widget itself alone. */
	private void changeType(int row, StepType type) {
		List<RouteStop> stops = be.getStops();
		steps.set(firstStep + row,
			type == StepType.GO_TO && !stops.isEmpty() ? SequenceStep.goTo(stops.get(0), stops, be.getBlockPos())
				: SequenceStep.of(type));
		initValue(row);
	}

	// Mouse

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		double x = mouseX - guiLeft;
		double y = mouseY - guiTop - 18;
		if (x < 7 || x >= 202 || y < 0 || y >= ROWS * ROW_HEIGHT)
			return super.mouseClicked(mouseX, mouseY, button);
		int index = firstStep + (int) (y / ROW_HEIGHT);
		if (index == steps.size() && !isFull() && x < 105) {
			playClick();
			selected = steps.size() - 1;
			addStep();
			return true;
		}
		if (index < steps.size() && index != selected) {
			playClick();
			select(index);
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	private void playClick() {
		minecraft.getSoundManager()
			.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
	}

	/** Over a field it changes the field, anywhere else it scrolls the list. */
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (getChildAt(mouseX, mouseY).isPresent())
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		scrollTo(firstStep - (int) Math.signum(scrollY));
		return true;
	}

	// Drawing

	@Override
	protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
		BACKGROUND.render(graphics, guiLeft, guiTop);
		for (int row = 0; row < ROWS; row++)
			renderRow(graphics, row);
		if (rowCount() > ROWS)
			FreeformGuiTextures.ROUTE_SEQUENCER_THUMB.render(graphics, guiLeft + 208,
				guiTop + 21 + 87 * firstStep / (rowCount() - ROWS));
		renderStartMode(graphics);

		graphics.drawString(font, title, guiLeft + 110 - font.width(title) / 2, guiTop + 4,
			FreeformGuiTextures.TITLE_BRASS, false);
		GuiGameElement.of(FreeformControls.ROUTE_SEQUENCER.asStack())
			.<GuiGameElement.GuiRenderBuilder>at(guiLeft + windowWidth + 6, guiTop + windowHeight - 56, 100)
			.scale(5)
			.render(graphics);
	}

	private void renderRow(GuiGraphics graphics, int row) {
		int index = firstStep + row;
		int y = rowY(row);
		if (index == steps.size() && !isFull()) {
			FreeformGuiTextures.ROUTE_SEQUENCER_ADD.render(graphics, guiLeft, y);
			graphics.drawString(font, ControlsLang.component("gui.sequencer.add_step"), guiLeft + 39, y + 7, 0xE3B562);
		}
		if (index >= steps.size())
			return;

		SequenceStep step = steps.get(index);
		StepType type = step.type();
		boolean hasField = type == StepType.GO_TO || type.hasValue;
		(hasField ? FreeformGuiTextures.ROUTE_SEQUENCER_STEP : FreeformGuiTextures.ROUTE_SEQUENCER_STEP_NO_VALUE)
			.render(graphics, guiLeft, y);

		int numberColor = 0xFFE98B;
		// The running step only means something as long as the list is the one that runs
		if (index == be.getCurrentStep() - 1 && steps.equals(stepsBefore)) {
			FreeformGuiTextures.ROUTE_SEQUENCER_RUNNING.render(graphics, guiLeft, y);
			numberColor = 0x5A2F22;
		} else if (index == selected) {
			FreeformGuiTextures.ROUTE_SEQUENCER_SELECTED.render(graphics, guiLeft + 7, y + 3);
			numberColor = 0xFFFFFF;
		}
		String number = String.valueOf(index + 1);
		graphics.drawString(font, number, guiLeft + 16 - font.width(number) / 2, y + 7, numberColor, false);

		graphics.drawString(font, ScreenText.fit(font, ControlsLang.component("gui.sequencer.step." + type.id())
			.getString(), 62), guiLeft + 39, y + 7, TEXT);
		if (type == StepType.GO_TO) {
			RouteStop stop = step.findStop(be.getStops(), be.getBlockPos());
			String name = stop != null ? stop.name()
				: step.stopName()
					.isEmpty() ? missingStop(be.getStops()).getString() : step.stopName();
			graphics.drawString(font, ScreenText.fit(font, name, 84), guiLeft + 114, y + 7,
				stop != null ? TEXT : MISSING_COLOR);
		} else if (hasField)
			graphics.drawString(font, type.formatValue(step.value()), guiLeft + 114, y + 7, TEXT);
	}

	/** A field like those of the rows, in the free part of the footer. */
	private void renderStartMode(GuiGraphics graphics) {
		int left = guiLeft + 94;
		int top = guiTop + FOOTER_Y;
		int right = left + 92;
		int bottom = top + 18;
		graphics.fill(left, top, right, bottom, 0xFFFFFFFF);
		graphics.fill(left, top, right - 1, bottom - 1, 0xFF373737);
		graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF8B8B8B);
		String text = ScreenText.fit(font, ControlsLang.component("gui.sequencer.start." + startMode.id())
			.getString(), 84);
		graphics.drawString(font, text, left + 5, top + 5, TEXT);
	}

	@Override
	public void removed() {
		super.removed();
		if (!steps.equals(stepsBefore) || startMode != startModeBefore)
			CatnipServices.NETWORK
				.sendToServer(new ConfigureRouteSequencerPacket(be.getBlockPos(), List.copyOf(steps), startMode));
	}
}
