package net.shasankp000.config;

import net.shasankp000.util.ACConstants;

/**
 * Configuration for the AC Redstone system.
 * In Phase 1, this uses hardcoded defaults.
 * Future: Load from config file (JSON/TOML)
 */
public class ACConfig {
    // Network limits
    public int maxNodesPerNetwork = ACConstants.DEFAULT_MAX_NODES_PER_NETWORK;
    public int maxNetworksPerPlayer = ACConstants.DEFAULT_MAX_NETWORKS_PER_PLAYER;
    
    // Performance
    public boolean enableParallelProcessing = ACConstants.DEFAULT_PARALLEL_PROCESSING;
    public int targetTickBudgetMs = ACConstants.DEFAULT_TICK_BUDGET_MS;
    
    // Signal parameters
    public double minFrequency = ACConstants.MIN_FREQUENCY;
    public double maxFrequency = ACConstants.MAX_FREQUENCY;
    public double dampingFactor = ACConstants.DAMPING_FACTOR;

    // Blocks
    // false = noCollision wire (walk through), true = solid collision wire
    public boolean acWireCollision = false;
    
    /**
     * Load configuration from file (not implemented in Phase 1)
     */
    public static ACConfig load() {
        // TODO: Implement file-based config loading in future phase
        return new ACConfig();
    }
    
    /**
     * Get the default configuration
     */
    public static ACConfig getDefault() {
        return new ACConfig();
    }
}
