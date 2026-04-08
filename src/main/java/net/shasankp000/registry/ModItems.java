package net.shasankp000.registry;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.shasankp000.AlternatingRedstone;
import net.shasankp000.items.DamagedDynamoItem;
import net.shasankp000.items.HBridgeItem;
import net.shasankp000.items.SignalProbeItem;

public class ModItems {
    public static final Item PWM = register(
        "pwm",
        new Item(new Item.Settings())
    );

    public static final Item H_BRIDGE = register(
        "h_bridge",
        new HBridgeItem(new Item.Settings())
    );

    public static final Item SIGNAL_PROBE = register(
        "signal_probe",
        new SignalProbeItem(new Item.Settings().maxCount(1))
    );

    public static final Item DAMAGED_DYNAMO = register(
        "damaged_dynamo",
        new DamagedDynamoItem(new Item.Settings().maxCount(1).maxDamage(5))
    );

    private static Item register(String path, Item item) {
        return Registry.register(Registries.ITEM, Identifier.of(AlternatingRedstone.MOD_ID, path), item);
    }

    public static void registerAll() {
        AlternatingRedstone.LOGGER.info("Registered AC items");
    }
}
