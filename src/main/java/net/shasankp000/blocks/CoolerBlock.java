package net.shasankp000.blocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;

public class CoolerBlock extends Block {
    public static final MapCodec<CoolerBlock> CODEC = createCodec(CoolerBlock::new);

    public CoolerBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }
}
