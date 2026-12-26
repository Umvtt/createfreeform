package dev.freeform.client.render;

import org.joml.Matrix4f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.gui.AllIcons;

import dev.freeform.Freeform;
import net.createmod.catnip.gui.TextureSheetSegment;
import net.createmod.catnip.gui.UIRenderHelper;
import net.createmod.catnip.gui.element.ScreenElement;
import net.createmod.catnip.theme.Color;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** Pieces of Freeform's screens. Drawn by art/gui.py; where each piece and its text goes is in docs/SCREENS.md. */
public enum FreeformGuiTextures implements ScreenElement, TextureSheetSegment {

	ROUTE_SEQUENCER("route_sequencer", 0, 0, 228, 161),
	ROUTE_SEQUENCER_STEP("route_sequencer", 0, 162, 206, 22),
	ROUTE_SEQUENCER_STEP_NO_VALUE("route_sequencer", 0, 184, 206, 22),
	ROUTE_SEQUENCER_ADD("route_sequencer", 0, 206, 206, 22),
	ROUTE_SEQUENCER_RUNNING("route_sequencer", 0, 228, 206, 22),
	ROUTE_SEQUENCER_SELECTED("route_sequencer", 228, 162, 17, 16),
	ROUTE_SEQUENCER_THUMB("route_sequencer", 228, 184, 5, 17),

	STOP_PANEL("stop_panel", 0, 0, 184, 171),
	STOP_PANEL_ROW("stop_panel", 0, 172, 148, 18),
	STOP_PANEL_ROW_HOVER("stop_panel", 0, 191, 148, 18),
	STOP_PANEL_LAMP_DARK("stop_panel", 152, 172, 10, 10),
	STOP_PANEL_LAMP_CALLED("stop_panel", 164, 172, 10, 10),
	STOP_PANEL_LAMP_HERE("stop_panel", 176, 172, 10, 10),
	STOP_PANEL_THUMB("stop_panel", 192, 172, 5, 17),

	STOP_NAME("stop_name", 0, 0, 198, 73);

	/** Titles on brass and on andesite headers, drawn without shadow. */
	public static final int TITLE_BRASS = 0x592424, TITLE_ANDESITE = 0x2F3738;
	/** Text in fields and on rows, drawn with shadow. */
	public static final int TEXT = 0xFFFFEE;

	public final ResourceLocation location;
	private final int startX;
	private final int startY;
	private final int width;
	private final int height;

	FreeformGuiTextures(String sheet, int startX, int startY, int width, int height) {
		this.location = Freeform.id("textures/gui/" + sheet + ".png");
		this.startX = startX;
		this.startY = startY;
		this.width = width;
		this.height = height;
	}

	@Override
	public ResourceLocation getLocation() {
		return location;
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void render(GuiGraphics graphics, int x, int y) {
		graphics.blit(location, x, y, startX, startY, width, height);
	}

	@OnlyIn(Dist.CLIENT)
	public void render(GuiGraphics graphics, int x, int y, Color color) {
		bind();
		UIRenderHelper.drawColoredTexture(graphics, color, x, y, startX, startY, width, height);
	}

	@Override
	public int getStartX() {
		return startX;
	}

	@Override
	public int getStartY() {
		return startY;
	}

	@Override
	public int getWidth() {
		return width;
	}

	@Override
	public int getHeight() {
		return height;
	}

	/** Our icons as Create's own icon type, so they work in IconButton and in scroll boxes (INamedIconOptions). */
	public static class Icon extends AllIcons {
		public static final ResourceLocation ATLAS = Freeform.id("textures/gui/icons.png");

		public static final Icon
			RUN_BACK_AND_FORTH = new Icon(0, 0),
			RUN_STEP = new Icon(1, 0),
			RUN_ON_CALL = new Icon(2, 0),

			PLACE_EVERY_STOP = new Icon(0, 1),
			PLACE_AT_START = new Icon(1, 1),
			PLACE_NEVER = new Icon(2, 1),

			TURN_ON_THE_WAY = new Icon(0, 2),
			TURN_ON_THE_SPOT = new Icon(1, 2),
			REDSTONE_OUT = new Icon(2, 2),
			REDSTONE_HOLD = new Icon(3, 2),

			GO_TO_STOP = new Icon(0, 3),
			WAIT = new Icon(1, 3),
			REPEAT = new Icon(2, 3),
			TURN_SPEED = new Icon(3, 3),
			HALT = new Icon(4, 3),

			CLEAR_CALLS = new Icon(0, 4),
			ADD_STEP = new Icon(1, 4),
			REMOVE_STEP = new Icon(2, 4),
			MOVE_UP = new Icon(3, 4),
			MOVE_DOWN = new Icon(4, 4);

		private final int u;
		private final int v;

		private Icon(int column, int row) {
			super(column, row);
			u = column * 16;
			v = row * 16;
		}

		@Override
		@OnlyIn(Dist.CLIENT)
		public void bind() {
			RenderSystem.setShaderTexture(0, ATLAS);
		}

		@Override
		@OnlyIn(Dist.CLIENT)
		public void render(GuiGraphics graphics, int x, int y) {
			graphics.blit(ATLAS, x, y, 0, u, v, 16, 16, 256, 256);
		}

		@Override
		@OnlyIn(Dist.CLIENT)
		public void render(PoseStack ms, MultiBufferSource buffer, int color) {
			VertexConsumer builder = buffer.getBuffer(RenderType.text(ATLAS));
			Matrix4f pose = ms.last().pose();
			Color rgb = new Color(color);
			corner(builder, pose, 0, 0, rgb);
			corner(builder, pose, 0, 1, rgb);
			corner(builder, pose, 1, 1, rgb);
			corner(builder, pose, 1, 0, rgb);
		}

		@OnlyIn(Dist.CLIENT)
		private void corner(VertexConsumer builder, Matrix4f pose, int x, int y, Color rgb) {
			builder.addVertex(pose, x, y, 0)
				.setColor(rgb.getRed(), rgb.getGreen(), rgb.getBlue(), 255)
				.setUv((u + 16 * x) / 256f, (v + 16 * y) / 256f)
				.setLight(LightTexture.FULL_BRIGHT);
		}
	}
}
