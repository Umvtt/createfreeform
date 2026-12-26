package dev.freeform.content.controls.sequencer;

import java.util.List;

import com.simibubi.create.foundation.networking.BlockEntityConfigurationPacket;

import dev.freeform.content.controls.ControlsPackets;
import io.netty.buffer.ByteBuf;
import net.createmod.catnip.codecs.stream.CatnipStreamCodecBuilders;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

public class ConfigureRouteSequencerPacket extends BlockEntityConfigurationPacket<RouteSequencerBlockEntity> {
	private static final StreamCodec<ByteBuf, List<SequenceStep>> STEPS_CODEC =
		SequenceStep.STREAM_CODEC.apply(ByteBufCodecs.list(SequenceStep.MAX_STEPS));
	private static final StreamCodec<ByteBuf, StartMode> START_MODE_CODEC =
		CatnipStreamCodecBuilders.ofEnum(StartMode.class);

	public static final StreamCodec<ByteBuf, ConfigureRouteSequencerPacket> STREAM_CODEC = StreamCodec.composite(
		BlockPos.STREAM_CODEC, packet -> packet.pos,
		STEPS_CODEC, packet -> packet.steps,
		START_MODE_CODEC, packet -> packet.startMode,
		ConfigureRouteSequencerPacket::new);

	private final List<SequenceStep> steps;
	private final StartMode startMode;

	public ConfigureRouteSequencerPacket(BlockPos pos, List<SequenceStep> steps, StartMode startMode) {
		super(pos);
		this.steps = steps;
		this.startMode = startMode;
	}

	/** Create only checks that some block entity is there, so check that it is ours. */
	@Override
	public void handle(ServerPlayer player) {
		BlockEntity be = player.level()
			.isLoaded(pos) ? player.level()
				.getBlockEntity(pos) : null;
		if (be instanceof RouteSequencerBlockEntity)
			super.handle(player);
	}

	@Override
	protected void applySettings(ServerPlayer player, RouteSequencerBlockEntity be) {
		be.setProgram(steps, startMode);
	}

	/** {@link RouteSequencerBlockEntity#setProgram} already sends the change. */
	@Override
	protected boolean causeUpdate() {
		return false;
	}

	@Override
	public PacketTypeProvider getTypeProvider() {
		return ControlsPackets.CONFIGURE_ROUTE_SEQUENCER;
	}
}
