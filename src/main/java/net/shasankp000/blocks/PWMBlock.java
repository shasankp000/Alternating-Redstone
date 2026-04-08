package net.shasankp000.blocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.shasankp000.blockentity.PWMBlockEntity;

public class PWMBlock extends Block implements BlockEntityProvider {
    public static final MapCodec<PWMBlock> CODEC = createCodec(PWMBlock::new);

    public PWMBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new PWMBlockEntity(pos, state);
    }

    @Override
    protected void neighborUpdate(BlockState state, World world, BlockPos pos, net.minecraft.block.Block sourceBlock, BlockPos sourcePos, boolean notify) {
        super.neighborUpdate(state, world, pos, sourceBlock, sourcePos, notify);
        if (world.isClient()) {
            return;
        }

        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof PWMBlockEntity pwm) {
            int power = world.getReceivedRedstonePower(pos);
            pwm.setInputPower(power);
        }
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient()) {
            return ActionResult.SUCCESS;
        }
        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof PWMBlockEntity pwm) {
            player.sendMessage(net.minecraft.text.Text.literal(
                String.format("PWM | Input: %d | Duty: %.2f", pwm.getInputPower(), pwm.getDutyCycle())
            ).formatted(net.minecraft.util.Formatting.AQUA), true);
        }
        return ActionResult.SUCCESS;
    }
}
