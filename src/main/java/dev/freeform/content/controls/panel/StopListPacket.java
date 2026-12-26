package dev.freeform.content.controls.panel;

import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;

import dev.freeform.api.RouteHandle;
import dev.freeform.content.controls.ControlsPackets;
import dev.freeform.content.controls.RouteLinks;
import io.netty.buffer.ByteBuf;
import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The answer to {@link StopListRequestPacket}, with the same address. {@code heading} is a node index. */
public record StopListPacket(int entityId, BlockPos pos, List<StopSelection.Entry> stops, int heading, boolean paused)
	implements ClientboundPacketPayload {
	private static final int MAX_STOPS = 256;

	public static final StreamCodec<ByteBuf, StopListPacket> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.INT, StopListPacket::entityId,
		BlockPos.STREAM_CODEC, StopListPacket::pos,
		StopSelection.Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_STOPS)), StopListPacket::stops,
		ByteBufCodecs.INT, StopListPacket::heading,
		ByteBufCodecs.BOOL, StopListPacket::paused,
		StopListPacket::new);

	static StopListPacket of(int entityId, BlockPos pos, @Nullable RouteHandle route) {
		if (route == null)
			return new StopListPacket(entityId, pos, List.of(), -1, false);
		List<StopSelection.Entry> stops = route.stops()
			.stream()
			.limit(MAX_STOPS)
			.map(stop -> new StopSelection.Entry(stop.node(),
				StringUtils.left(stop.name(), StopSelection.Entry.MAX_NAME_LENGTH), lampOf(route, stop.node())))
			.toList();
		return new StopListPacket(entityId, pos, stops, headingOf(route), route.isHalted());
	}

	private static StopSelection.Lamp lampOf(RouteHandle route, int node) {
		if (RouteLinks.restsAt(route, node))
			return StopSelection.Lamp.HERE;
		return route.targetNode() == node || route.pendingCalls()
			.contains(node) ? StopSelection.Lamp.CALLED : StopSelection.Lamp.DARK;
	}

	/** Where the build is going, else where it will go next, else where it is. */
	private static int headingOf(RouteHandle route) {
		if (route.targetNode() != -1)
			return route.targetNode();
		List<Integer> calls = route.pendingCalls();
		return calls.isEmpty() ? route.currentNode() : calls.get(0);
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void handle(LocalPlayer player) {
		StopSelection selection = null;
		if (entityId == StopListRequestPacket.NO_ENTITY) {
			if (player.clientLevel.getBlockEntity(pos) instanceof StopPanelBlockEntity be)
				selection = be.getSelection();
		} else if (player.clientLevel.getEntity(entityId) instanceof AbstractContraptionEntity entity)
			selection = StopPanelMovement.selectionAt(entity, pos);

		if (selection != null)
			selection.update(stops, heading, paused);
	}

	@Override
	public PacketTypeProvider getTypeProvider() {
		return ControlsPackets.STOP_LIST;
	}
}
