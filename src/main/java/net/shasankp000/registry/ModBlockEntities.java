package net.shasankp000.registry;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.shasankp000.AlternatingRedstone;
import net.shasankp000.blockentity.HybridDynamoBlockEntity;
import net.shasankp000.blockentity.InverterBlockEntity;
import net.shasankp000.blockentity.OscillatorBlockEntity;
import net.shasankp000.blockentity.PWMBlockEntity;
import net.shasankp000.blockentity.RectifierBlockEntity;
import team.reborn.energy.api.EnergyStorage;

public class ModBlockEntities {
    public static final BlockEntityType<PWMBlockEntity> PWM_BLOCK_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE,
        Identifier.of(AlternatingRedstone.MOD_ID, "pwm_block_entity"),
        FabricBlockEntityTypeBuilder.create(PWMBlockEntity::new, ModBlocks.PWM_BLOCK).build()
    );

    public static final BlockEntityType<InverterBlockEntity> INVERTER_BLOCK_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE,
        Identifier.of(AlternatingRedstone.MOD_ID, "inverter_block_entity"),
        FabricBlockEntityTypeBuilder.create(InverterBlockEntity::new, ModBlocks.INVERTER_BLOCK).build()
    );

    public static final BlockEntityType<OscillatorBlockEntity> OSCILLATOR_BLOCK_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE,
        Identifier.of(AlternatingRedstone.MOD_ID, "oscillator_block_entity"),
        FabricBlockEntityTypeBuilder.create(OscillatorBlockEntity::new, ModBlocks.OSCILLATOR_BLOCK).build()
    );

    public static final BlockEntityType<RectifierBlockEntity> RECTIFIER_BLOCK_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE,
        Identifier.of(AlternatingRedstone.MOD_ID, "rectifier_block_entity"),
        FabricBlockEntityTypeBuilder.create(RectifierBlockEntity::new, ModBlocks.RECTIFIER_BLOCK).build()
    );

    public static final BlockEntityType<HybridDynamoBlockEntity> HYBRID_DYNAMO_BLOCK_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE,
        Identifier.of(AlternatingRedstone.MOD_ID, "hybrid_dynamo_block_entity"),
        FabricBlockEntityTypeBuilder.create(HybridDynamoBlockEntity::new, ModBlocks.HYBRID_DYNAMO_BLOCK).build()
    );

    public static void registerAll() {
        EnergyStorage.SIDED.registerForBlockEntity((be, direction) -> be.energyStorage, HYBRID_DYNAMO_BLOCK_ENTITY);
        AlternatingRedstone.LOGGER.info("Registered AC block entities");
    }
}
