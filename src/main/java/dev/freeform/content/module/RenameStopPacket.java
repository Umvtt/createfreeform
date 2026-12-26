package dev.freeform.content.module;

import com.simibubi.create.foundation.networking.BlockEntityConfigurationPacket;

import dev.freeform.content.controls.ControlsPackets;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

public class RenameStopPacket extends BlockEntityConfigurationPacket<StopModuleBlockEntity> {
	public static final StreamCodec<ByteBuf, RenameStopPacket> STREAM_CODEC = StreamCodec.composite(
		BlockPos.STREAM_CODEC, packet -> packet.pos,
		ByteBufCodecs.stringUtf8(StopModuleBlockEntity.MAX_NAME_LENGTH), packet -> packet.name,
		RenameStopPacket::new);

	private final String name;

	public RenameStopPacket(BlockPos pos, String name) {
		super(pos);
		this.name = name;
	}

	/** Create only checks that some block entity is there, so check that it is ours. */
	@Override
	public void handle(ServerPlayer player) {
		BlockEntity be = player.level()
			.isLoaded(pos) ? player.level()
				.getBlockEntity(pos) : null;
		if (be instanceof StopModuleBlockEntity)
			super.handle(player);
	}

	@Override
	protected void applySettings(ServerPlayer player, StopModuleBlockEntity be) {
		be.setName(name);
	}

	@Override
	public PacketTypeProvider getTypeProvider() {
		return ControlsPackets.RENAME_STOP;
	}
}
