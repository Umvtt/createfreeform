package dev.freeform.client.controls;

import org.lwjgl.glfw.GLFW;

import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;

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

/** One text field for the name of a stop. Built from the parts of Create's category name screen. */
public class StopNameScreen extends AbstractSimiScreen {
	private static final AllGuiTextures HEADER = AllGuiTextures.STOCK_KEEPER_CATEGORY_HEADER;
	private static final AllGuiTextures FIELD = AllGuiTextures.STOCK_KEEPER_CATEGORY_EDIT;
	private static final AllGuiTextures FOOTER = AllGuiTextures.STOCK_KEEPER_CATEGORY_FOOTER;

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
		setWindowSize(HEADER.getWidth(), HEADER.getHeight() + FIELD.getHeight() + FOOTER.getHeight());
		super.init();

		nameInput = new EditBox(font, guiLeft + 47, guiTop + 33, 124, 10, title);
		nameInput.setBordered(false);
		nameInput.setTextColor(0xffeeeeee);
		nameInput.setMaxLength(StopModuleBlockEntity.MAX_NAME_LENGTH);
		nameInput.setValue(name);
		nameInput.setResponder(value -> name = value);
		addRenderableWidget(nameInput);
		setFocused(nameInput);
		nameInput.setFocused(true);
		nameInput.setHighlightPos(0);

		IconButton confirm = new IconButton(guiLeft + 167, guiTop + 64, AllIcons.I_CONFIRM);
		confirm.withCallback(this::confirm);
		addRenderableWidget(confirm);
	}

	@Override
	protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
		int y = guiTop;
		HEADER.render(graphics, guiLeft, y);
		y += HEADER.getHeight();
		FIELD.render(graphics, guiLeft, y);
		y += FIELD.getHeight();
		FOOTER.render(graphics, guiLeft, y);

		graphics.drawString(font, title, guiLeft + HEADER.getWidth() / 2 - font.width(title) / 2, guiTop + 4, 0x3D3C48,
			false);
		graphics.renderItem(FreeformControls.STOP_MODULE.asStack(), guiLeft + 16, guiTop + 29);
		GuiGameElement.of(FreeformControls.STOP_MODULE.asStack())
			.<GuiGameElement.GuiRenderBuilder>at(guiLeft + HEADER.getWidth() + 12, guiTop + windowHeight - 50, -200)
			.scale(4)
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
