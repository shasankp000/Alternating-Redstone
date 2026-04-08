package net.shasankp000.blocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.shasankp000.blockentity.RectifierBlockEntity;
import net.shasankp000.core.ACNetworkManager;
import net.shasankp000.core.ACNode;
import net.shasankp000.core.ACSignal;

public class RectifierBlock extends Block implements BlockEntityProvider {
    public static final MapCodec<RectifierBlock> CODEC = createCodec(RectifierBlock::new);
    public static final IntProperty POWER = Properties.POWER;

    public RectifierBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(POWER, 0));
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(POWER);
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new RectifierBlockEntity(pos, state);
    }

    @Override
    protected void neighborUpdate(BlockState state, World world, BlockPos pos, Block sourceBlock, BlockPos sourcePos, boolean notify) {
        super.neighborUpdate(state, world, pos, sourceBlock, sourcePos, notify);
        if (!world.isClient()) {
            updateRectifierOutput(world, pos, state);
        }
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, net.minecraft.entity.LivingEntity placer, net.minecraft.item.ItemStack itemStack) {
        super.onPlaced(world, pos, state, placer, itemStack);
        if (!world.isClient()) {
            updateRectifierOutput(world, pos, state);
        }
    }

    private void updateRectifierOutput(World world, BlockPos pos, BlockState state) {
        if (!(world instanceof net.minecraft.server.world.ServerWorld serverWorld)) {
            return;
        }

        updateAt(serverWorld, pos);
    }

    public static void updateAt(net.minecraft.server.world.ServerWorld serverWorld, BlockPos pos) {
        BlockState state = serverWorld.getBlockState(pos);
        if (!(state.getBlock() instanceof RectifierBlock)) {
            return;
        }

        ACNetworkManager manager = ACNetworkManager.getInstance(serverWorld);

        ACSignal bestSignal = null;
        for (Direction direction : Direction.values()) {
            ACNode neighborNode = manager.getNode(pos.offset(direction));
            if (neighborNode == null) {
                continue;
            }
            ACSignal signal = neighborNode.getSignal();
            if (bestSignal == null || signal.getAmplitude() > bestSignal.getAmplitude()) {
                bestSignal = signal;
            }
        }

        int outputPower = 0;
        double inputValue = 0.0;

        BlockEntity be = serverWorld.getBlockEntity(pos);
        if (be instanceof RectifierBlockEntity rectifierBe) {
            if (bestSignal == null || bestSignal.isZero()) {
                rectifierBe.setFilteredDc(0.0);
                rectifierBe.setHoldTicks(0);
                outputPower = 0;

                if (state.get(POWER) != 0) {
                    serverWorld.setBlockState(pos, state.with(POWER, 0), Block.NOTIFY_ALL);
                }

                rectifierBe.updateInput(0.0, 0.0, 0.0, 0.0, 0);
                return;
            }

            inputValue = bestSignal.getValue(serverWorld.getTime());
            int targetPower = mapAmplitudeToDcPower(bestSignal.getAmplitude());

            // Smooth power transitions by stepping one level per tick.
            int currentPower = state.get(POWER);
            if (targetPower > currentPower) {
                outputPower = currentPower + 1;
            } else if (targetPower < currentPower) {
                outputPower = currentPower - 1;
            } else {
                outputPower = currentPower;
            }

            outputPower = Math.max(0, Math.min(15, outputPower));
            rectifierBe.setFilteredDc(outputPower / 15.0);
            rectifierBe.setHoldTicks(0);

            if (state.get(POWER) != outputPower) {
                serverWorld.setBlockState(pos, state.with(POWER, outputPower), Block.NOTIFY_ALL);
            }

            rectifierBe.updateInput(
                bestSignal.getAmplitude(),
                bestSignal.getFrequency(),
                bestSignal.getPhase(),
                inputValue,
                outputPower
            );
        }
    }

    private static int mapAmplitudeToDcPower(double amplitude) {
        if (amplitude <= 0.0) {
            return 0;
        }

        if (amplitude <= 0.3) {
            return Math.max(1, (int) Math.ceil((amplitude / 0.3) * 5.0)); // 1..5
        }
        if (amplitude <= 0.6) {
            return 6 + (int) Math.floor(((amplitude - 0.3) / 0.3) * 4.0); // 6..10
        }
        if (amplitude <= 0.9) {
            return 11 + (int) Math.floor(((amplitude - 0.6) / 0.3) * 3.0); // 11..14
        }

        return 15;
    }

    @Override
    protected boolean emitsRedstonePower(BlockState state) {
        return true;
    }

    @Override
    protected int getWeakRedstonePower(BlockState state, net.minecraft.world.BlockView world, BlockPos pos, Direction direction) {
        return state.get(POWER);
    }

    @Override
    protected int getStrongRedstonePower(BlockState state, net.minecraft.world.BlockView world, BlockPos pos, Direction direction) {
        return state.get(POWER);
    }
}
