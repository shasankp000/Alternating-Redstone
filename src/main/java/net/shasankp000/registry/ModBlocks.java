package net.shasankp000.registry;

import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.shasankp000.AlternatingRedstone;
import net.shasankp000.blocks.ACWireBlock;
import net.shasankp000.blocks.CoolerBlock;
import net.shasankp000.blocks.DamagedDynamoBlock;
import net.shasankp000.blocks.HybridDynamoBlock;
import net.shasankp000.blocks.InverterBlock;
import net.shasankp000.blocks.OscillatorBlock;
import net.shasankp000.blocks.PWMBlock;
import net.shasankp000.blocks.RectifierBlock;

public class ModBlocks {
    public static final Block PWM_BLOCK = registerWithItem(
        "pwm_block",
        new PWMBlock(Block.Settings.create().strength(1.5f).mapColor(MapColor.IRON_GRAY))
    );

    public static final Block INVERTER_BLOCK = registerWithItem(
        "inverter_block",
        new InverterBlock(Block.Settings.create().strength(2.0f).mapColor(MapColor.IRON_GRAY))
    );

    public static final Block OSCILLATOR_BLOCK = registerWithItem(
        "oscillator_block",
        new OscillatorBlock(Block.Settings.create().strength(2.0f).mapColor(MapColor.RED))
    );

    public static final Block AC_WIRE = registerWithItem(
        "ac_wire",
        new ACWireBlock(Block.Settings.create().strength(0.2f).mapColor(MapColor.RED))
    );

    public static final Block RECTIFIER_BLOCK = registerWithItem(
        "rectifier_block",
        new RectifierBlock(Block.Settings.create().strength(2.0f).mapColor(MapColor.IRON_GRAY))
    );

    public static final Block HYBRID_DYNAMO_BLOCK = registerWithItem(
        "hybrid_dynamo_block",
        new HybridDynamoBlock(Block.Settings.create().strength(3.0f).mapColor(MapColor.IRON_GRAY))
    );

    public static final Block COOLER_BLOCK = registerWithItem(
        "cooler_block",
        new CoolerBlock(Block.Settings.create().strength(2.0f).mapColor(MapColor.IRON_GRAY))
    );

    public static final Block DAMAGED_DYNAMO_BLOCK = registerNoItem(
        "damaged_dynamo_block",
        new DamagedDynamoBlock(Block.Settings.create().strength(3.0f).mapColor(MapColor.RED))
    );

    private static Block registerWithItem(String path, Block block) {
        Identifier id = Identifier.of(AlternatingRedstone.MOD_ID, path);
        Registry.register(Registries.BLOCK, id, block);
        Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
        return block;
    }

    private static Block registerNoItem(String path, Block block) {
        Identifier id = Identifier.of(AlternatingRedstone.MOD_ID, path);
        Registry.register(Registries.BLOCK, id, block);
        return block;
    }

    public static void registerAll() {
        AlternatingRedstone.LOGGER.info("Registered AC blocks");
    }
}
