package dev.freeform.content.controls.panel;

import com.simibubi.create.AllSoundEvents;

import dev.freeform.api.RouteHandle;
import dev.freeform.api.RunMode;
import dev.freeform.client.controls.StopPanelScreen;
import dev.freeform.content.controls.ControlsLang;
import dev.freeform.content.controls.ControlsPackets;
import dev.freeform.content.controls.RouteLinks;
import io.netty.buffer.ByteBuf;
import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;

/**
 * A press on a stop panel. Addressed like {@link StopListRequestPacket}.
 *
 * @param node the stop to go to, or {@link #TOGGLE_PAUSE} or {@link #CLEAR_CALLS}
 */
public record StopPanelCommandPacket(int entityId, BlockPos pos, int node) implements ServerboundPacketPayload {
	public static final int TOGGLE_PAUSE = -1;
	public static final int CLEAR_CALLS = -2;

	public static final StreamCodec<ByteBuf, StopPanelCommandPacket> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.INT, StopPanelCommandPacket::entityId,
		BlockPos.STREAM_CODEC, StopPanelCommandPacket::pos,
		ByteBufCodecs.INT, StopPanelCommandPacket::node,
		StopPanelCommandPacket::new);

	/** Client side. A click goes to the picked stop, a sneaking one opens the list. */
	static void click(StopSelection selection, int entityId, BlockPos pos, boolean sneaking) {
		if (sneaking)
			CatnipServices.PLATFORM.executeOnClientOnly(() -> () -> StopPanelScreen.open(selection, entityId, pos));
		else if (selection.getStopCount() > 0)
			CatnipServices.NETWORK
				.sendToServer(new StopPanelCommandPacket(entityId, pos, selection.getPickedNode()));
	}

	/** Allowed in adventure mode, like Create's elevator controls. */
	@Override
	public void handle(ServerPlayer player) {
		if (player.isSpectator())
			return;
		StopListRequestPacket.Panel panel = StopListRequestPacket.Panel.find(player, entityId, pos);
		if (panel == null || panel.route() == null)
			return;
		RouteHandle route = panel.route();

		if (node == TOGGLE_PAUSE)
			route.setHalted(!route.isHalted());
		else if (node == CLEAR_CALLS)
			route.clearCalls();
		else if (route.stops()
			.stream()
			.anyMatch(stop -> stop.node() == node)) {
			boolean onCall = route.runMode() == RunMode.ON_CALL;
			if (!onCall || !RouteLinks.call(route, node)) {
				AllSoundEvents.DENY.play(player.level(), null, panel.centre(), 1, 1);
				player.displayClientMessage(
					ControlsLang.component(onCall ? "call_button.build_far_away" : "call_button.not_on_call")
						.withStyle(ChatFormatting.RED),
					true);
				return;
			}
		} else
			return;

		AllSoundEvents.CONTROLLER_CLICK.play(player.level(), null, panel.centre(), 1, route.isHalted() ? 0.8f : 1.5f);
		// Show the result at once instead of at the next request
		CatnipServices.NETWORK.sendToClient(player, StopListPacket.of(entityId, pos, route));
	}

	@Override
	public PacketTypeProvider getTypeProvider() {
		return ControlsPackets.STOP_PANEL_COMMAND;
	}
}
