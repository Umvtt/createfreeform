package dev.freeform.content.controls.panel;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;

import dev.freeform.api.RouteHandle;
import dev.freeform.content.controls.ControlsPackets;
import io.netty.buffer.ByteBuf;
import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Asks for the stops of a panel's route.
 *
 * @param entityId the moving build the panel is on, or {@link #NO_ENTITY} for a placed panel
 * @param pos      position in the build, or in the world for a placed panel
 */
public record StopListRequestPacket(int entityId, BlockPos pos) implements ServerboundPacketPayload {
	public static final int NO_ENTITY = -1;
	private static final double CLIENT_RANGE = 16;
	private static final double SERVER_RANGE = 24;

	public static final StreamCodec<ByteBuf, StopListRequestPacket> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.INT, StopListRequestPacket::entityId,
		BlockPos.STREAM_CODEC, StopListRequestPacket::pos,
		StopListRequestPacket::new);

	/** @param centre where the panel is in the world right now */
	@OnlyIn(Dist.CLIENT)
	static void sendIfNeeded(StopSelection selection, int entityId, BlockPos pos, Vec3 centre) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !centre.closerThan(player.getEyePosition(), CLIENT_RANGE))
			return;
		if (selection.shouldRequest(player.level()
			.getGameTime()))
			CatnipServices.NETWORK.sendToServer(new StopListRequestPacket(entityId, pos));
	}

	@Override
	public void handle(ServerPlayer player) {
		Panel panel = Panel.find(player, entityId, pos);
		if (panel != null)
			CatnipServices.NETWORK.sendToClient(player, StopListPacket.of(entityId, pos, panel.route()));
	}

	@Override
	public PacketTypeProvider getTypeProvider() {
		return ControlsPackets.STOP_LIST_REQUEST;
	}

	/** A stop panel that really exists, with its place in the world. */
	record Panel(Vec3 centre, @Nullable RouteHandle route) {

		/** Null unless there is a loaded stop panel close to the player. Everything a client sends goes through here. */
		@Nullable
		static Panel find(ServerPlayer player, int entityId, BlockPos pos) {
			Level level = player.level();
			Vec3 eyes = player.getEyePosition();

			if (entityId == NO_ENTITY) {
				Vec3 centre = Vec3.atCenterOf(pos);
				if (!centre.closerThan(eyes, SERVER_RANGE) || !level.isLoaded(pos))
					return null;
				return level.getBlockEntity(pos) instanceof StopPanelBlockEntity be ? new Panel(centre, be.getRoute())
					: null;
			}

			if (!(level.getEntity(entityId) instanceof AbstractContraptionEntity entity)
				|| entity.getContraption() == null)
				return null;
			StructureBlockInfo info = entity.getContraption()
				.getBlocks()
				.get(pos);
			if (info == null || !(info.state()
				.getBlock() instanceof StopPanelBlock))
				return null;
			Vec3 centre = entity.toGlobalVector(Vec3.atCenterOf(pos), 1);
			return centre.closerThan(eyes, SERVER_RANGE) ? new Panel(centre, RouteHandle.ofEntity(entity)) : null;
		}
	}
}
