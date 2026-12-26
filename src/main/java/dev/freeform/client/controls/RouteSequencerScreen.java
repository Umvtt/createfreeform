package dev.freeform.client.controls;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import com.simibubi.create.foundation.gui.widget.SelectionScrollInput;

import dev.freeform.api.RouteStop;
import dev.freeform.content.controls.ControlsLang;
import dev.freeform.content.controls.FreeformControls;
import dev.freeform.content.controls.sequencer.ConfigureRouteSequencerPacket;
import dev.freeform.content.controls.sequencer.RouteSequencerBlockEntity;
import dev.freeform.content.controls.sequencer.SequenceStep;
import dev.freeform.content.controls.sequencer.StartMode;
import dev.freeform.content.controls.sequencer.StepType;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Follows Create's sequenced gearshift screen, with more steps than fit on one page. */
public class RouteSequencerScreen extends AbstractSimiScreen {
	private static final AllGuiTextures BACKGROUND = AllGuiTextures.SEQUENCER;
	private static final int ROWS = 5;
	private static final int ROW_HEIGHT = 22;
	private static final int TEXT_COLOR = 0xFFFFEE;
	private static final int MISSING_COLOR = 0xFF9C8C;

	private final RouteSequencerBlockEntity be;

	private final List<SequenceStep> stepsBefore;
	private final StartMode startModeBefore;
	/** A copy. The block only changes when the server gets the packet. */
	private final List<SequenceStep> steps;
	private StartMode startMode;

	/** Index of the step in the top row. */
	private int firstStep;
	private final ScrollInput[] typeInputs = new ScrollInput[ROWS];
	private final ScrollInput[] valueInputs = new ScrollInput[ROWS];
	private IconButton pageUp;
	private IconButton pageDown;

	public RouteSequencerScreen(RouteSequencerBlockEntity be) {
		super(FreeformControls.ROUTE_SEQUENCER.get()
			.getName());
		this.be = be;
		stepsBefore = be.getSteps();
		startModeBefore = be.getStartMode();
		steps = new ArrayList<>(stepsBefore);
		startMode = startModeBefore;
	}

	@Override
	protected void init() {
		setWindowSize(BACKGROUND.getWidth(), BACKGROUND.getHeight());
		setWindowOffset(-20, 0);
		super.init();

		// Resizing the window has already removed the old widgets.
		Arrays.fill(typeInputs, null);
		Arrays.fill(valueInputs, null);

		int footerY = guiTop + BACKGROUND.getHeight() - 24;
		pageUp = new IconButton(guiLeft + 8, footerY, AllIcons.I_PRIORITY_HIGH);
		pageUp.withCallback(() -> turnPage(-ROWS));
		pageUp.setToolTip(ControlsLang.component("gui.sequencer.page_up"));
		addRenderableWidget(pageUp);
		pageDown = new IconButton(guiLeft + 28, footerY, AllIcons.I_PRIORITY_LOW);
		pageDown.withCallback(() -> turnPage(ROWS));
		pageDown.setToolTip(ControlsLang.component("gui.sequencer.page_down"));
		addRenderableWidget(pageDown);

		addRenderableWidget(new SelectionScrollInput(guiLeft + 50, footerY, 80, 18)
			.forOptions(Arrays.stream(StartMode.values())
				.map(mode -> ControlsLang.component("gui.sequencer.start." + mode.id() + ".long"))
				.toList())
			.calling(state -> startMode = StartMode.values()[state])
			.titled(ControlsLang.component("gui.sequencer.start"))
			.setState(startMode.ordinal()));

		IconButton confirm =
			new IconButton(guiLeft + BACKGROUND.getWidth() - 33, footerY, AllIcons.I_CONFIRM);
		confirm.withCallback(this::onClose);
		addRenderableWidget(confirm);

		initRows();
	}

	private void turnPage(int by) {
		firstStep = Math.max(0, Math.min(steps.size() - ROWS, firstStep + by));
		initRows();
	}

	private void initRows() {
		for (int row = 0; row < ROWS; row++)
			initRow(row);
		updatePageButtons();
	}

	private void updatePageButtons() {
		pageUp.visible = pageDown.visible = firstStep > 0 || steps.size() > ROWS;
		pageUp.active = firstStep > 0;
		pageDown.active = firstStep + ROWS < steps.size();
	}

	private void initRow(int row) {
		removeInput(typeInputs, row);
		int index = firstStep + row;
		if (index < steps.size())
			typeInputs[row] = addRenderableWidget(
				new SelectionScrollInput(guiLeft + 30, guiTop + 20 + ROW_HEIGHT * row, 50, 18)
					.forOptions(Arrays.stream(StepType.values())
						.map(type -> ControlsLang.component("gui.sequencer.step." + type.id() + ".long"))
						.toList())
					.calling(state -> changeType(row, StepType.values()[state]))
					.titled(ControlsLang.component("gui.sequencer.step"))
					.setState(steps.get(index)
						.type()
						.ordinal()));
		initValue(row);
	}

	private void initValue(int row) {
		removeInput(valueInputs, row);
		int index = firstStep + row;
		if (index >= steps.size())
			return;
		SequenceStep step = steps.get(index);
		int x = guiLeft + 88;
		int y = guiTop + 20 + ROW_HEIGHT * row;
		if (step.type() == StepType.GO_TO)
			valueInputs[row] = addRenderableWidget(stopInput(index, step, x, y));
		else if (step.type().hasValue)
			valueInputs[row] = addRenderableWidget(valueInput(index, step, x, y));
	}

	private ScrollInput valueInput(int index, SequenceStep step, int x, int y) {
		StepType type = step.type();
		ScrollInput input = new ScrollInput(x, y, 28, 18).withRange(type.minValue, type.maxValue + 1)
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

		ScrollInput input = new SelectionScrollInput(x, y, 58, 18).forOptions(options)
			.calling(state -> steps.set(index,
				state < stops.size() ? SequenceStep.goTo(stops.get(state), be.getBlockPos()) : step))
			.titled(ControlsLang.component("gui.sequencer.step.go_to.value"))
			.setState(current == null ? stops.size() : stops.indexOf(current));
		if (stops.isEmpty())
			input.addHint(ControlsLang.component("gui.sequencer.no_stops.hint"));
		return input;
	}

	private static Component missingStop(List<RouteStop> stops) {
		return ControlsLang.component(stops.isEmpty() ? "gui.sequencer.no_stops" : "gui.sequencer.pick_stop");
	}

	private void removeInput(ScrollInput[] inputs, int row) {
		if (inputs[row] != null)
			removeWidget(inputs[row]);
		inputs[row] = null;
	}

	/** Leaves the scrolled widget itself alone. */
	private void changeType(int row, StepType type) {
		int index = firstStep + row;
		List<RouteStop> stops = be.getStops();
		steps.set(index, type == StepType.GO_TO && !stops.isEmpty() ? SequenceStep.goTo(stops.get(0), be.getBlockPos())
			: SequenceStep.of(type));
		initValue(row);

		if (type == StepType.END)
			steps.subList(index + 1, steps.size())
				.clear();
		else if (index + 1 == steps.size() && steps.size() < SequenceStep.MAX_STEPS)
			steps.add(SequenceStep.of(StepType.END));
		else
			return;
		for (int below = row + 1; below < ROWS; below++)
			initRow(below);
		updatePageButtons();
	}

	@Override
	protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
		BACKGROUND.render(graphics, guiLeft, guiTop);
		for (int row = 0; row < ROWS; row++)
			renderRow(graphics, row);
		renderStartMode(graphics);

		graphics.drawString(font, title, guiLeft + (BACKGROUND.getWidth() - 8) / 2 - font.width(title) / 2, guiTop + 4,
			0x592424, false);
		GuiGameElement.of(FreeformControls.ROUTE_SEQUENCER.asStack())
			.<GuiGameElement.GuiRenderBuilder>at(guiLeft + BACKGROUND.getWidth() + 6,
				guiTop + BACKGROUND.getHeight() - 56, 100)
			.scale(5)
			.render(graphics);
	}

	private void renderRow(GuiGraphics graphics, int row) {
		int index = firstStep + row;
		int y = guiTop + 16 + ROW_HEIGHT * row;
		if (index >= steps.size()) {
			AllGuiTextures.SEQUENCER_EMPTY.render(graphics, guiLeft, y);
			return;
		}

		SequenceStep step = steps.get(index);
		StepType type = step.type();
		AllGuiTextures texture = switch (type) {
		case GO_TO -> AllGuiTextures.SEQUENCER_INSTRUCTION;
		case WAIT, REPEAT -> AllGuiTextures.SEQUENCER_DELAY;
		case AWAIT_REDSTONE -> AllGuiTextures.SEQUENCER_AWAIT;
		case NEXT_STOP, PREVIOUS_STOP, END -> AllGuiTextures.SEQUENCER_END;
		};
		texture.render(graphics, guiLeft, y);
		// Create has no row with one or two cells and an arrow, so put the arrow over the other symbol.
		if (type == StepType.NEXT_STOP || type == StepType.PREVIOUS_STOP || type == StepType.REPEAT) {
			AllGuiTextures arrow = AllGuiTextures.SEQUENCER_INSTRUCTION;
			graphics.blit(arrow.getLocation(), guiLeft + 12, y, arrow.getStartX() + 12, arrow.getStartY(), 8,
				arrow.getHeight());
		}

		int textY = y + 9;
		graphics.drawString(font, ControlsLang.component("gui.sequencer.step." + type.id()), guiLeft + 36, textY,
			TEXT_COLOR);
		graphics.drawString(font, String.valueOf(index + 1), guiLeft + 149, textY, 0x9C8468, false);

		if (type == StepType.GO_TO) {
			RouteStop stop = step.findStop(be.getStops(), be.getBlockPos());
			String name = stop != null ? stop.name()
				: step.stopName()
					.isEmpty() ? missingStop(be.getStops()).getString() : step.stopName();
			graphics.drawString(font, fit(name, 52), guiLeft + 92, textY, stop != null ? TEXT_COLOR : MISSING_COLOR);
		} else if (type.hasValue) {
			String text = type.formatValue(step.value());
			graphics.drawString(font, text, guiLeft + 102 - font.width(text) / 2, textY, TEXT_COLOR);
		}
	}

	/** A cell like those of the rows. */
	private void renderStartMode(GuiGraphics graphics) {
		int left = guiLeft + 50;
		int top = guiTop + BACKGROUND.getHeight() - 24;
		int right = left + 80;
		int bottom = top + 18;
		graphics.fill(left, top, right, bottom, 0xFFFFFFFF);
		graphics.fill(left, top, right - 1, bottom - 1, 0xFF373737);
		graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF8B8B8B);
		String text = fit(ControlsLang.component("gui.sequencer.start." + startMode.id())
			.getString(), 74);
		graphics.drawString(font, text, left + 4, top + 5, TEXT_COLOR);
	}

	private String fit(String text, int width) {
		if (font.width(text) <= width)
			return text;
		return font.plainSubstrByWidth(text, width - font.width("...")) + "...";
	}

	@Override
	public void removed() {
		super.removed();
		if (!steps.equals(stepsBefore) || startMode != startModeBefore)
			CatnipServices.NETWORK
				.sendToServer(new ConfigureRouteSequencerPacket(be.getBlockPos(), List.copyOf(steps), startMode));
	}
}
