package dev.freeform.client.render;

import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.engine_room.flywheel.lib.util.ShadersModHelper;
import dev.freeform.Freeform;
import dev.freeform.api.RouteNode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Draws the rail from a node to the next one. The pose must stand on the lower corner of the node's block. */
public final class RouteRailRenderer {
	public static final ResourceLocation TEXTURE = Freeform.id("block/route_rail");
	/** Blocks from the camera beyond which a piece of rail is left out. */
	public static final int VIEW_DISTANCE = 192;

	/** Compares lists by identity: a node hands out the same list until its path changes. Forgets lists nobody holds. */
	private static final Map<List<Vec3>, RailPath> PATHS = new MapMaker().weakKeys()
		.makeMap();

	private RouteRailRenderer() {}

	public static void render(RouteNode node, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light) {
		List<Vec3> points = node.railPoints();
		if (points == null || points.size() < 2)
			return;
		RailPath path = PATHS.computeIfAbsent(points, RailPath::of);
		if (path.pieceCount() == 0)
			return;

		Minecraft mc = Minecraft.getInstance();
		// A ponder scene has a level of its own.
		Level level = node instanceof BlockEntity be && be.getLevel() != null ? be.getLevel() : mc.level;
		BlockPos origin = node.nodePos();
		boolean inWorld = level != null && level == mc.level;
		Vec3 camera = mc.gameRenderer.getMainCamera()
			.getPosition();
		double cameraX = camera.x - origin.getX(), cameraY = camera.y - origin.getY(), cameraZ = camera.z - origin.getZ();

		// Asked for each time: resource packs may be reloaded.
		TextureAtlasSprite sprite = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
			.apply(TEXTURE);
		float u0 = sprite.getU0(), v0 = sprite.getV0();
		float uPixel = (sprite.getU1() - u0) / 16, vPixel = (sprite.getV1() - v0) / 16;

		// Shader packs do the shading themselves.
		boolean shaded = !ShadersModHelper.isShaderPackInUse();
		boolean evenLight = level instanceof ClientLevel client && client.effects()
			.constantAmbientLight();

		VertexConsumer vc = buffer.getBuffer(RenderType.solid());
		PoseStack.Pose pose = ms.last();
		Matrix4f matrix = pose.pose();
		Vector3f normal = new Vector3f();
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		float[] corners = path.corners();
		float[] normals = path.normals();

		int quad = 0;
		int pieceLight = light;
		for (int piece = 0; piece < path.pieceCount(); piece++) {
			int end = path.pieceEnd(piece);
			float x = path.pieceX(piece), y = path.pieceY(piece), z = path.pieceZ(piece);
			if (inWorld) {
				double dx = x - cameraX, dy = y - cameraY, dz = z - cameraZ;
				if (dx * dx + dy * dy + dz * dz > VIEW_DISTANCE * VIEW_DISTANCE) {
					quad = end;
					continue;
				}
			}
			if (level != null) {
				at.set(origin.getX() + Mth.floor(x), origin.getY() + Mth.floor(y), origin.getZ() + Mth.floor(z));
				BlockState state = level.getBlockState(at);
				// Inside a solid block it is dark; a rail that grazes one keeps the light it had.
				if (!state.isSolidRender(level, at))
					pieceLight = LevelRenderer.getLightColor(level, state, at);
			}

			for (; quad < end; quad++) {
				normal.set(normals[quad * 3], normals[quad * 3 + 1], normals[quad * 3 + 2])
					.mul(pose.normal());
				float shade = shaded ? shade(normal.x(), normal.y(), normal.z(), evenLight) : 1;
				for (int i = quad * RailPath.FLOATS_PER_QUAD, last = i + RailPath.FLOATS_PER_QUAD; i < last; i += 5)
					vc.addVertex(matrix, corners[i], corners[i + 1], corners[i + 2])
						.setColor(shade, shade, shade, 1f)
						.setUv(u0 + corners[i + 3] * uPixel, v0 + corners[i + 4] * vPixel)
						.setOverlay(OverlayTexture.NO_OVERLAY)
						.setLight(pieceLight)
						.setNormal(normal.x(), normal.y(), normal.z());
			}
		}
	}

	/**
	 * How bright a face is that looks this way: 1 for up, 0.8 for north and south, 0.6 for east and west, 0.5 for down,
	 * and in between for the rest. The same as the shading of placed blocks and of Create's moving parts.
	 *
	 * @param even true in dimensions such as the Nether, where up and down get the same light
	 */
	static float shade(float x, float y, float z, boolean even) {
		float vertical = even ? .9f : .25f * (3 + y);
		return Math.min(1, x * x * .6f + y * y * vertical + z * z * .8f);
	}
}
