package dev.freeform.content.module;

import com.mojang.serialization.MapCodec;

import dev.freeform.content.controls.FreeformControls;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class TurnModuleBlock extends RouteModuleBlock<TurnModuleBlockEntity> {
	public static final MapCodec<TurnModuleBlock> CODEC = simpleCodec(TurnModuleBlock::new);

	public TurnModuleBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends DirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	public Class<TurnModuleBlockEntity> getBlockEntityClass() {
		return TurnModuleBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends TurnModuleBlockEntity> getBlockEntityType() {
		return FreeformControls.TURN_MODULE_BE.get();
	}
}
