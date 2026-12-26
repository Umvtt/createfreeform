package dev.freeform.content.module;

import com.mojang.serialization.MapCodec;

import dev.freeform.client.controls.StopNameScreen;
import dev.freeform.content.controls.FreeformControls;
import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class StopModuleBlock extends RouteModuleBlock<StopModuleBlockEntity> {
	public static final MapCodec<StopModuleBlock> CODEC = simpleCodec(StopModuleBlock::new);

	/** The build is resting here. */
	public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

	public StopModuleBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
	}

	@Override
	protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder.add(ACTIVE));
	}

	@Override
	protected MapCodec<? extends DirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
		BlockHitResult hitResult) {
		if (player.isShiftKeyDown())
			return InteractionResult.PASS;
		CatnipServices.PLATFORM
			.executeOnClientOnly(() -> () -> withBlockEntityDo(level, pos, be -> openScreen(be, player)));
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@OnlyIn(Dist.CLIENT)
	private static void openScreen(StopModuleBlockEntity be, Player player) {
		if (player instanceof LocalPlayer)
			ScreenOpener.open(new StopNameScreen(be));
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
		return state.getValue(ACTIVE) ? 15 : 0;
	}

	@Override
	public Class<StopModuleBlockEntity> getBlockEntityClass() {
		return StopModuleBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends StopModuleBlockEntity> getBlockEntityType() {
		return FreeformControls.STOP_MODULE_BE.get();
	}
}
