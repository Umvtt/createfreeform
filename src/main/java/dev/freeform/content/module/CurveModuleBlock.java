package dev.freeform.content.module;

import com.mojang.serialization.MapCodec;

import dev.freeform.content.controls.FreeformControls;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class CurveModuleBlock extends RouteModuleBlock<CurveModuleBlockEntity> {
	public static final MapCodec<CurveModuleBlock> CODEC = simpleCodec(CurveModuleBlock::new);

	public CurveModuleBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends DirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	public Class<CurveModuleBlockEntity> getBlockEntityClass() {
		return CurveModuleBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends CurveModuleBlockEntity> getBlockEntityType() {
		return FreeformControls.CURVE_MODULE_BE.get();
	}
}
