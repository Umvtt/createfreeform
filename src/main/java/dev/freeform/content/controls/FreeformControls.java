package dev.freeform.content.controls;

import static com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour.interactionBehaviour;
import static com.simibubi.create.api.behaviour.movement.MovementBehaviour.movementBehaviour;
import static dev.freeform.Freeform.REGISTRATE;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;
import com.simibubi.create.foundation.data.SharedProperties;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.nullness.NonNullFunction;

import dev.freeform.client.controls.RouteModuleRenderer;
import dev.freeform.client.controls.RouteSequencerRenderer;
import dev.freeform.client.controls.StopPanelRenderer;
import dev.freeform.client.controls.StopPanelScrollHandler;
import dev.freeform.content.controls.button.CallButtonBlock;
import dev.freeform.content.controls.button.CallButtonBlockEntity;
import dev.freeform.content.controls.panel.StopPanelBlock;
import dev.freeform.content.controls.panel.StopPanelBlockEntity;
import dev.freeform.content.controls.panel.StopPanelInteraction;
import dev.freeform.content.controls.panel.StopPanelMovement;
import dev.freeform.content.controls.sequencer.RouteSequencerBlock;
import dev.freeform.content.controls.sequencer.RouteSequencerBlockEntity;
import dev.freeform.content.module.CurveModuleBlock;
import dev.freeform.content.module.CurveModuleBlockEntity;
import dev.freeform.content.module.RouteModuleBlock;
import dev.freeform.content.module.SignalModuleBlock;
import dev.freeform.content.module.SignalModuleBlockEntity;
import dev.freeform.content.module.SpeedModuleBlock;
import dev.freeform.content.module.SpeedModuleBlockEntity;
import dev.freeform.content.module.StopModuleBlock;
import dev.freeform.content.module.StopModuleBlockEntity;
import dev.freeform.content.module.TurnModuleBlock;
import dev.freeform.content.module.TurnModuleBlockEntity;
import dev.freeform.content.module.WaitModuleBlock;
import dev.freeform.content.module.WaitModuleBlockEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

/** Everything the controls part registers. */
public class FreeformControls {

	public static final BlockEntry<TurnModuleBlock> TURN_MODULE = module("turn_module", TurnModuleBlock::new);
	public static final BlockEntry<WaitModuleBlock> WAIT_MODULE = module("wait_module", WaitModuleBlock::new);
	public static final BlockEntry<SpeedModuleBlock> SPEED_MODULE = module("speed_module", SpeedModuleBlock::new);
	public static final BlockEntry<CurveModuleBlock> CURVE_MODULE = module("curve_module", CurveModuleBlock::new);
	public static final BlockEntry<StopModuleBlock> STOP_MODULE = module("stop_module", StopModuleBlock::new);
	public static final BlockEntry<SignalModuleBlock> SIGNAL_MODULE = module("signal_module", SignalModuleBlock::new);

	public static final BlockEntry<CallButtonBlock> CALL_BUTTON =
		REGISTRATE.block("call_button", CallButtonBlock::new)
			.initialProperties(SharedProperties::softMetal)
			.properties(p -> p.mapColor(MapColor.TERRACOTTA_YELLOW)
				.noOcclusion()
				.noCollission()
				.lightLevel(state -> state.getValue(CallButtonBlock.LIT) ? 7 : 0))
			.addLayer(() -> RenderType::cutoutMipped)
			.item(RouteLinkBlockItem::new)
			.build()
			.register();

	public static final BlockEntry<StopPanelBlock> STOP_PANEL =
		REGISTRATE.block("stop_panel", StopPanelBlock::new)
			.initialProperties(SharedProperties::softMetal)
			.properties(p -> p.mapColor(MapColor.PODZOL)
				.noOcclusion())
			.addLayer(() -> RenderType::cutoutMipped)
			.onRegister(movementBehaviour(new StopPanelMovement()))
			.onRegister(interactionBehaviour(new StopPanelInteraction()))
			.item(RouteLinkBlockItem::new)
			.build()
			.register();

	public static final BlockEntry<RouteSequencerBlock> ROUTE_SEQUENCER =
		REGISTRATE.block("route_sequencer", RouteSequencerBlock::new)
			.initialProperties(SharedProperties::softMetal)
			.properties(p -> p.mapColor(MapColor.TERRACOTTA_BROWN)
				.noOcclusion())
			.addLayer(() -> RenderType::cutoutMipped)
			.simpleItem()
			.register();

	public static final BlockEntityEntry<TurnModuleBlockEntity> TURN_MODULE_BE =
		REGISTRATE.blockEntity("turn_module", TurnModuleBlockEntity::new)
			.validBlocks(TURN_MODULE)
			.renderer(() -> RouteModuleRenderer::new)
			.register();
	public static final BlockEntityEntry<WaitModuleBlockEntity> WAIT_MODULE_BE =
		REGISTRATE.blockEntity("wait_module", WaitModuleBlockEntity::new)
			.validBlocks(WAIT_MODULE)
			.renderer(() -> RouteModuleRenderer::new)
			.register();
	public static final BlockEntityEntry<SpeedModuleBlockEntity> SPEED_MODULE_BE =
		REGISTRATE.blockEntity("speed_module", SpeedModuleBlockEntity::new)
			.validBlocks(SPEED_MODULE)
			.renderer(() -> RouteModuleRenderer::new)
			.register();
	public static final BlockEntityEntry<CurveModuleBlockEntity> CURVE_MODULE_BE =
		REGISTRATE.blockEntity("curve_module", CurveModuleBlockEntity::new)
			.validBlocks(CURVE_MODULE)
			.renderer(() -> RouteModuleRenderer::new)
			.register();
	public static final BlockEntityEntry<StopModuleBlockEntity> STOP_MODULE_BE =
		REGISTRATE.blockEntity("stop_module", StopModuleBlockEntity::new)
			.validBlocks(STOP_MODULE)
			.register();
	public static final BlockEntityEntry<SignalModuleBlockEntity> SIGNAL_MODULE_BE =
		REGISTRATE.blockEntity("signal_module", SignalModuleBlockEntity::new)
			.validBlocks(SIGNAL_MODULE)
			.register();
	public static final BlockEntityEntry<CallButtonBlockEntity> CALL_BUTTON_BE =
		REGISTRATE.blockEntity("call_button", CallButtonBlockEntity::new)
			.validBlocks(CALL_BUTTON)
			.register();
	public static final BlockEntityEntry<StopPanelBlockEntity> STOP_PANEL_BE =
		REGISTRATE.blockEntity("stop_panel", StopPanelBlockEntity::new)
			.validBlocks(STOP_PANEL)
			.renderer(() -> StopPanelRenderer::new)
			.register();
	public static final BlockEntityEntry<RouteSequencerBlockEntity> ROUTE_SEQUENCER_BE =
		REGISTRATE.blockEntity("route_sequencer", RouteSequencerBlockEntity::new)
			.validBlocks(ROUTE_SEQUENCER)
			.renderer(() -> RouteSequencerRenderer::new)
			.register();

	private static <T extends RouteModuleBlock<?>> BlockEntry<T> module(String name,
		NonNullFunction<BlockBehaviour.Properties, T> factory) {
		return REGISTRATE.block(name, factory)
			.initialProperties(SharedProperties::softMetal)
			.properties(p -> p.mapColor(MapColor.PODZOL)
				.noOcclusion())
			.addLayer(() -> RenderType::cutoutMipped)
			.simpleItem()
			.register();
	}

	/** Called from the mod's constructor, after the creative tab is set. */
	public static void register() {
		ControlsPackets.register();

		// Modules and buttons need their support block first, both on a moving build and from a schematic.
		BlockMovementChecks.registerBrittleCheck(state -> state.getBlock() instanceof RouteModuleBlock
			|| state.getBlock() instanceof CallButtonBlock ? CheckResult.SUCCESS : CheckResult.PASS);
		BlockMovementChecks.registerAttachedCheck((state, level, pos, direction) -> {
			if (state.getBlock() instanceof RouteModuleBlock)
				return CheckResult.of(direction == state.getValue(RouteModuleBlock.FACING)
					.getOpposite());
			if (state.getBlock() instanceof CallButtonBlock)
				return CheckResult.of(direction == CallButtonBlock.supportSide(state));
			return CheckResult.PASS;
		});
	}

	/** Called on the client only. */
	public static void registerClient() {
		// Low, so that Create's own scrolling (schematics, tools) goes first.
		NeoForge.EVENT_BUS.addListener(EventPriority.LOW, StopPanelScrollHandler::onMouseScrolled);
	}
}
