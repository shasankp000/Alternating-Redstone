package net.shasankp000.registry;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.ItemGroups;
import net.shasankp000.AlternatingRedstone;

public class ModItemGroups {
    public static void registerAll() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.REDSTONE).register(entries -> {
            entries.add(ModBlocks.AC_WIRE);
            entries.add(ModItems.PWM);
            entries.add(ModItems.H_BRIDGE);
            entries.add(ModBlocks.INVERTER_BLOCK);
            entries.add(ModBlocks.OSCILLATOR_BLOCK);
            entries.add(ModBlocks.RECTIFIER_BLOCK);
            entries.add(ModBlocks.HYBRID_DYNAMO_BLOCK);
            entries.add(ModBlocks.COOLER_BLOCK);
            entries.add(ModItems.DAMAGED_DYNAMO);
            entries.add(ModItems.SIGNAL_PROBE);
        });

        AlternatingRedstone.LOGGER.info("Registered AC items in creative tabs");
    }
}
