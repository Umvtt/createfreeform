package dev.freeform.content.controls;

import java.util.Locale;

import dev.freeform.Freeform;
import dev.freeform.content.controls.panel.StopListPacket;
import dev.freeform.content.controls.panel.StopListRequestPacket;
import dev.freeform.content.controls.panel.StopPanelCommandPacket;
import dev.freeform.content.controls.sequencer.ConfigureRouteSequencerPacket;
import dev.freeform.content.module.RenameStopPacket;
import net.createmod.catnip.net.base.BasePacketPayload;
import net.createmod.catnip.net.base.CatnipPacketRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public enum ControlsPackets implements BasePacketPayload.PacketTypeProvider {
	// To the server
	RENAME_STOP(RenameStopPacket.class, RenameStopPacket.STREAM_CODEC),
	STOP_LIST_REQUEST(StopListRequestPacket.class, StopListRequestPacket.STREAM_CODEC),
	STOP_PANEL_COMMAND(StopPanelCommandPacket.class, StopPanelCommandPacket.STREAM_CODEC),
	CONFIGURE_ROUTE_SEQUENCER(ConfigureRouteSequencerPacket.class, ConfigureRouteSequencerPacket.STREAM_CODEC),
	// To the client
	STOP_LIST(StopListPacket.class, StopListPacket.STREAM_CODEC);

	private final CatnipPacketRegistry.PacketType<?> type;

	<T extends BasePacketPayload> ControlsPackets(Class<T> clazz,
		StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
		String name = name().toLowerCase(Locale.ROOT);
		type = new CatnipPacketRegistry.PacketType<>(new CustomPacketPayload.Type<>(Freeform.id(name)), clazz, codec);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends CustomPacketPayload> CustomPacketPayload.Type<T> getType() {
		return (CustomPacketPayload.Type<T>) type.type();
	}

	public static void register() {
		CatnipPacketRegistry registry = new CatnipPacketRegistry(Freeform.ID, 1);
		for (ControlsPackets packet : values())
			registry.registerPacket(packet.type);
		registry.registerAllPackets();
	}
}
