package dev.freeform.content.module;

import com.mojang.serialization.MapCodec;

import dev.freeform.content.controls.FreeformControls;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class SpeedModuleBlock extends RouteModuleBlock<SpeedModuleBlockEntity> {
	public static final MapCodec<SpeedModuleBlock> CODEC = simpleCodec(SpeedModuleBlock::new);

	public SpeedModuleBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends DirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	public Class<SpeedModuleBlockEntity> getBlockEntityClass() {
		return SpeedModuleBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends SpeedModuleBlockEntity> getBlockEntityType() {
		return FreeformControls.SPEED_MODULE_BE.get();
	}
}
