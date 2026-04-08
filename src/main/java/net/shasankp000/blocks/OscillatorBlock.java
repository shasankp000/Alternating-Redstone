package net.shasankp000.blocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.shasankp000.blockentity.OscillatorBlockEntity;
import net.shasankp000.core.ACNetworkManager;
import net.shasankp000.core.ACSignal;
import net.shasankp000.registry.ModItems;

public class OscillatorBlock extends Block implements BlockEntityProvider {
    public enum VisualMode implements net.minecraft.util.StringIdentifiable {
        OFF("off"),
        SLOW("slow"),
        BASE("base"),
        FAST("fast"),
        TURBO("turbo");

        private final String name;

        VisualMode(String name) {
            this.name = name;
        }

        @Override
        public String asString() {
            return name;
        }

        public static VisualMode fromKey(String key) {
            return switch (key) {
                case "slow" -> SLOW;
                case "base" -> BASE;
                case "fast" -> FAST;
                case "turbo" -> TURBO;
                default -> OFF;
            };
        }
    }

    public static final EnumProperty<VisualMode> VISUAL_MODE = EnumProperty.of("visual_mode", VisualMode.class);

    public OscillatorBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(VISUAL_MODE, VisualMode.OFF));
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new OscillatorBlockEntity(pos, state);
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(VISUAL_MODE);
    }

    @Override
    public void neighborUpdate(BlockState state, World world, BlockPos pos, Block sourceBlock, BlockPos sourcePos, boolean notify) {
        super.neighborUpdate(state, world, pos, sourceBlock, sourcePos, notify);
        if (world.isClient()) {
            return;
        }

        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof OscillatorBlockEntity oscillator) {
            oscillator.updateFromDcInput(world.getReceivedRedstonePower(pos));
            syncVisualMode(world, pos, oscillator);
            if (world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
                ACNetworkManager.getInstance(serverWorld).updateSourceSignal(
                    serverWorld,
                    pos,
                    new ACSignal(oscillator.getAmplitude(), oscillator.getPhase(), oscillator.getFrequency())
                );
            }
        }
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, net.minecraft.entity.LivingEntity placer, net.minecraft.item.ItemStack itemStack) {
        super.onPlaced(world, pos, state, placer, itemStack);
        if (!world.isClient() && world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof OscillatorBlockEntity oscillator) {
                ACNetworkManager.getInstance(serverWorld).registerNode(serverWorld, pos, true);
                oscillator.updateFromDcInput(world.getReceivedRedstonePower(pos));
                syncVisualMode(world, pos, oscillator);
                ACNetworkManager.getInstance(serverWorld).updateSourceSignal(
                    serverWorld,
                    pos,
                    new ACSignal(oscillator.getAmplitude(), oscillator.getPhase(), oscillator.getFrequency())
                );
            }
        }
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && !world.isClient() && world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
            ACNetworkManager.getInstance(serverWorld).removeNode(pos);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    public ActionResult onUse(BlockState state, World world, BlockPos pos, net.minecraft.entity.player.PlayerEntity player, BlockHitResult hit) {
        return onUse(state, world, pos, player, Hand.MAIN_HAND, hit);
    }

    public ActionResult onUse(BlockState state, World world, BlockPos pos, net.minecraft.entity.player.PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (world.isClient()) {
            return ActionResult.SUCCESS;
        }

        ItemStack held = player.getMainHandStack();
        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof OscillatorBlockEntity oscillator) {
            if (held.isOf(ModItems.PWM)) {
                oscillator.cycleModulationTier();
                oscillator.updateFromDcInput(world.getReceivedRedstonePower(pos));
                syncVisualMode(world, pos, oscillator);

                if (world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
                    ACNetworkManager.getInstance(serverWorld).updateSourceSignal(
                        serverWorld,
                        pos,
                        new ACSignal(oscillator.getAmplitude(), oscillator.getPhase(), oscillator.getFrequency())
                    );
                }

                player.sendMessage(net.minecraft.text.Text.literal(
                    String.format(
                        "Oscillator PWM -> %s (x%.2f) | DC: %d | A: %.2f",
                        oscillator.getModulationTier().name(),
                        oscillator.getEffectiveMultiplier(),
                        oscillator.getInputPower(),
                        oscillator.getAmplitude()
                    )
                ).formatted(Formatting.AQUA), true);
                return ActionResult.SUCCESS;
            }

            player.sendMessage(net.minecraft.text.Text.literal(
                String.format(
                    "Oscillator | PWM: %s x%.2f | DC: %d | A: %.2f | f: %.2fHz | phi: %.2f",
                    oscillator.getModulationTier().name(),
                    oscillator.getEffectiveMultiplier(),
                    oscillator.getInputPower(),
                    oscillator.getAmplitude(),
                    oscillator.getFrequency(),
                    oscillator.getPhase()
                )
            ).formatted(Formatting.AQUA), true);
        }
        return ActionResult.SUCCESS;
    }

    public void syncVisualMode(World world, BlockPos pos, OscillatorBlockEntity oscillator) {
        BlockState state = world.getBlockState(pos);
        if (!state.isOf(this)) {
            return;
        }
        VisualMode target = VisualMode.fromKey(oscillator.getVisualMode());
        if (state.get(VISUAL_MODE) != target) {
            world.setBlockState(pos, state.with(VISUAL_MODE, target), Block.NOTIFY_LISTENERS);
        }
    }
}
