package dev.freeform.client.controls;

import java.util.List;

import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;

import dev.freeform.client.render.FreeformGuiTextures;
import dev.freeform.client.render.FreeformGuiTextures.Icon;
import dev.freeform.content.controls.ControlsLang;
import dev.freeform.content.controls.FreeformControls;
import dev.freeform.content.controls.panel.StopPanelCommandPacket;
import dev.freeform.content.controls.panel.StopSelection;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** All stops of the route. A click on one sends the build there. The panel itself keeps the list up to date. */
public class StopPanelScreen extends AbstractSimiScreen {
	private static final FreeformGuiTextures BACKGROUND = FreeformGuiTextures.STOP_PANEL;
	private static final int ROWS = 6;
	private static final int ROW_HEIGHT = 20;

	private final StopSelection selection;
	private final int entityId;
	private final BlockPos pos;
	private int firstRow;
	private IconButton pause;

	private StopPanelScreen(StopSelection selection, int entityId, BlockPos pos) {
		super(FreeformControls.STOP_PANEL.get()
			.getName());
		this.selection = selection;
		this.entityId = entityId;
		this.pos = pos;
	}

	public static void open(StopSelection selection, int entityId, BlockPos pos) {
		ScreenOpener.open(new StopPanelScreen(selection, entityId, pos));
	}

	@Override
	protected void init() {
		setWindowSize(BACKGROUND.getWidth(), BACKGROUND.getHeight());
		setWindowOffset(-20, 0);
		super.init();

		IconButton clear = new IconButton(guiLeft + 10, guiTop + 147, Icon.CLEAR_CALLS);
		clear.withCallback(() -> send(StopPanelCommandPacket.CLEAR_CALLS));
		clear.setToolTip(ControlsLang.component("gui.stop_panel.clear_calls"));
		addRenderableWidget(clear);

		pause = new IconButton(guiLeft + 30, guiTop + 147, Icon.HALT);
		pause.withCallback(() -> send(StopPanelCommandPacket.TOGGLE_PAUSE));
		addRenderableWidget(pause);
		updatePause();

		IconButton confirm = new IconButton(guiLeft + 151, guiTop + 147, AllIcons.I_CONFIRM);
		confirm.withCallback(this::onClose);
		addRenderableWidget(confirm);
	}

	private void updatePause() {
		pause.green = selection.isPaused();
		pause.setToolTip(ControlsLang.component("gui.stop_panel." + (selection.isPaused() ? "go_on" : "pause")));
	}

	@Override
	public void tick() {
		super.tick();
		updatePause();
		scrollTo(firstRow);
	}

	private void send(int command) {
		CatnipServices.NETWORK.sendToServer(new StopPanelCommandPacket(entityId, pos, command));
	}

	private void scrollTo(int row) {
		firstRow = Mth.clamp(row, 0, Math.max(0, selection.getStopCount() - ROWS));
	}

	/** Index of the stop under the mouse, or -1. */
	private int stopAt(double mouseX, double mouseY) {
		double x = mouseX - guiLeft - 8;
		double y = mouseY - guiTop - 19;
		if (x < 0 || x >= FreeformGuiTextures.STOP_PANEL_ROW.getWidth() || y < 0 || y >= ROWS * ROW_HEIGHT
			|| y % ROW_HEIGHT >= FreeformGuiTextures.STOP_PANEL_ROW.getHeight())
			return -1;
		int index = firstRow + (int) (y / ROW_HEIGHT);
		return index < selection.getStopCount() ? index : -1;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		int index = stopAt(mouseX, mouseY);
		if (index == -1)
			return super.mouseClicked(mouseX, mouseY, button);
		minecraft.getSoundManager()
			.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
		send(selection.getStops()
			.get(index)
			.node());
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		scrollTo(firstRow - (int) Math.signum(scrollY));
		return true;
	}

	@Override
	protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
		BACKGROUND.render(graphics, guiLeft, guiTop);
		graphics.drawString(font, title, guiLeft + 88 - font.width(title) / 2, guiTop + 4,
			FreeformGuiTextures.TITLE_BRASS, false);

		List<StopSelection.Entry> stops = selection.getStops();
		int hovered = stopAt(mouseX, mouseY);
		for (int row = 0; row < ROWS && firstRow + row < stops.size(); row++) {
			StopSelection.Entry stop = stops.get(firstRow + row);
			int y = guiTop + 19 + ROW_HEIGHT * row;
			(firstRow + row == hovered ? FreeformGuiTextures.STOP_PANEL_ROW_HOVER : FreeformGuiTextures.STOP_PANEL_ROW)
				.render(graphics, guiLeft + 8, y);
			(switch (stop.lamp()) {
			case DARK -> FreeformGuiTextures.STOP_PANEL_LAMP_DARK;
			case CALLED -> FreeformGuiTextures.STOP_PANEL_LAMP_CALLED;
			case HERE -> FreeformGuiTextures.STOP_PANEL_LAMP_HERE;
			}).render(graphics, guiLeft + 13, y + 4);
			graphics.drawString(font, ScreenText.fit(font, stop.name(), 118), guiLeft + 34, y + 5,
				FreeformGuiTextures.TEXT);
		}
		if (stops.isEmpty()) {
			Component none = ControlsLang.component("stop_panel.no_stops");
			graphics.drawString(font, none, guiLeft + 82 - font.width(none) / 2, guiTop + 24, FreeformGuiTextures.TEXT);
		}
		if (stops.size() > ROWS)
			FreeformGuiTextures.STOP_PANEL_THUMB.render(graphics, guiLeft + 162,
				guiTop + 20 + 99 * firstRow / (stops.size() - ROWS));

		String display = selection.isPaused() ? ControlsLang.component("stop_panel.paused")
			.getString() : selection.getHeadingName();
		graphics.drawString(font, ScreenText.fit(font, display, 76), guiLeft + 59, guiTop + 152, 0xFFD75A, false);

		GuiGameElement.of(FreeformControls.STOP_PANEL.asStack())
			.<GuiGameElement.GuiRenderBuilder>at(guiLeft + windowWidth + 6, guiTop + windowHeight - 56, 100)
			.scale(5)
			.render(graphics);
	}
}
