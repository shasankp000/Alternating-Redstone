package net.shasankp000.blocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class DamagedDynamoBlock extends Block {
    public static final MapCodec<DamagedDynamoBlock> CODEC = createCodec(DamagedDynamoBlock::new);

    public DamagedDynamoBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    public void onSteppedOn(World world, BlockPos pos, BlockState state, Entity entity) {
        super.onSteppedOn(world, pos, state, entity);
        if (!(world instanceof ServerWorld serverWorld) || !(entity instanceof LivingEntity living)) {
            return;
        }

        long time = serverWorld.getTime();
        if (time % 20 != 0) {
            return;
        }

        living.damage(serverWorld.getDamageSources().hotFloor(), 2.0f);
    }
}
