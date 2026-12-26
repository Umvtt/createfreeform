package dev.freeform.client.controls;

import org.lwjgl.glfw.GLFW;

import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;

import dev.freeform.client.render.FreeformGuiTextures;
import dev.freeform.content.controls.ControlsLang;
import dev.freeform.content.controls.FreeformControls;
import dev.freeform.content.module.RenameStopPacket;
import dev.freeform.content.module.StopModuleBlockEntity;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;

/** One text field for the name of a stop. */
public class StopNameScreen extends AbstractSimiScreen {
	private static final FreeformGuiTextures BACKGROUND = FreeformGuiTextures.STOP_NAME;

	private final BlockPos pos;
	private String name;
	private EditBox nameInput;

	public StopNameScreen(StopModuleBlockEntity be) {
		super(ControlsLang.component("gui.stop_name.title"));
		pos = be.getBlockPos();
		name = be.getName();
	}

	@Override
	protected void init() {
		setWindowSize(BACKGROUND.getWidth(), BACKGROUND.getHeight());
		super.init();

		nameInput = new EditBox(font, guiLeft + 39, guiTop + 25, 134, 10, title);
		nameInput.setBordered(false);
		nameInput.setTextColor(FreeformGuiTextures.TEXT);
		nameInput.setMaxLength(StopModuleBlockEntity.MAX_NAME_LENGTH);
		nameInput.setValue(name);
		nameInput.setResponder(value -> name = value);
		addRenderableWidget(nameInput);
		setFocused(nameInput);
		nameInput.setFocused(true);
		nameInput.setHighlightPos(0);

		IconButton confirm = new IconButton(guiLeft + 165, guiTop + 49, AllIcons.I_CONFIRM);
		confirm.withCallback(this::confirm);
		addRenderableWidget(confirm);
	}

	@Override
	protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
		BACKGROUND.render(graphics, guiLeft, guiTop);
		graphics.drawString(font, title, guiLeft + 95 - font.width(title) / 2, guiTop + 4,
			FreeformGuiTextures.TITLE_ANDESITE, false);
		graphics.renderItem(FreeformControls.STOP_MODULE.asStack(), guiLeft + 10, guiTop + 21);
		GuiGameElement.of(FreeformControls.STOP_MODULE.asStack())
			.<GuiGameElement.GuiRenderBuilder>at(guiLeft + windowWidth + 6, guiTop + windowHeight - 56, -200)
			.scale(5)
			.render(graphics);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
			confirm();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	private void confirm() {
		CatnipServices.NETWORK.sendToServer(new RenameStopPacket(pos, name));
		onClose();
	}
}
