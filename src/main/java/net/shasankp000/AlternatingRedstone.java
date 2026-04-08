package net.shasankp000;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.shasankp000.core.ACNetworkManager;
import net.shasankp000.gameplay.RepairHandlers;
import net.shasankp000.registry.ModBlockEntities;
import net.shasankp000.registry.ModBlocks;
import net.shasankp000.registry.ModItemGroups;
import net.shasankp000.registry.ModItems;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AlternatingRedstone implements ModInitializer {
	public static final String MOD_ID = "alternating-redstone";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Initializing Alternating Redstone mod...");

		ModBlocks.registerAll();
		ModItems.registerAll();
		ModBlockEntities.registerAll();
		ModItemGroups.registerAll();
		RepairHandlers.register();
		
		// Register server tick event for network updates
		ServerTickEvents.END_WORLD_TICK.register(world -> {
			ACNetworkManager.getInstance(world).tick(world);
		});
		
		// Register server stop event for cleanup
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			LOGGER.info("Server stopping, cleaning up AC networks...");
			server.getWorlds().forEach(world -> {
				ACNetworkManager.removeInstance(world);
			});
		});
		
		LOGGER.info("Alternating Redstone mod initialized successfully!");
	}
}
