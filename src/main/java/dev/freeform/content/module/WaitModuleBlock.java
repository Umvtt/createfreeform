package dev.freeform.content.module;

import com.mojang.serialization.MapCodec;

import dev.freeform.content.controls.FreeformControls;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class WaitModuleBlock extends RouteModuleBlock<WaitModuleBlockEntity> {
	public static final MapCodec<WaitModuleBlock> CODEC = simpleCodec(WaitModuleBlock::new);

	public WaitModuleBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends DirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	public Class<WaitModuleBlockEntity> getBlockEntityClass() {
		return WaitModuleBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends WaitModuleBlockEntity> getBlockEntityType() {
		return FreeformControls.WAIT_MODULE_BE.get();
	}
}
