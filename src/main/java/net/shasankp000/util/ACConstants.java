package net.shasankp000.util;

/**
 * Constants for the AC Redstone system
 */
public class ACConstants {
    // Frequency limits (in Hz)
    public static final double MIN_FREQUENCY = 0.5;
    public static final double MAX_FREQUENCY = 5.0;
    public static final double DEFAULT_FREQUENCY = 1.0;
    
    // Amplitude limits
    public static final double MIN_AMPLITUDE = 0.0;
    public static final double MAX_AMPLITUDE = 1.0;
    
    // Phase limits (in radians)
    public static final double TWO_PI = 2 * Math.PI;
    
    // Damping
    public static final double DAMPING_FACTOR = 0.98; // 2% loss per connection
    
    // Network limits
    public static final int DEFAULT_MAX_NODES_PER_NETWORK = 1000;
    public static final int DEFAULT_MAX_NETWORKS_PER_PLAYER = 10;
    
    // Performance
    public static final int DEFAULT_TICK_BUDGET_MS = 45;
    public static final boolean DEFAULT_PARALLEL_PROCESSING = true;
    
    // Minecraft constants
    public static final int TICKS_PER_SECOND = 20;
    public static final double SECONDS_PER_TICK = 1.0 / TICKS_PER_SECOND;
    
    // Blockstate power levels (matching vanilla redstone)
    public static final int MIN_POWER_LEVEL = 0;
    public static final int MAX_POWER_LEVEL = 15;
    
    // NBT tags
    public static final String NBT_AMPLITUDE = "amplitude";
    public static final String NBT_PHASE = "phase";
    public static final String NBT_FREQUENCY = "frequency";
    public static final String NBT_INPUT_POWER = "inputPower";
    public static final String NBT_OUTPUT_POWER = "outputPower";
    public static final String NBT_ENABLED = "enabled";
    public static final String NBT_DUTY_CYCLE = "dutyCycle";
    public static final String NBT_PULSE_FREQUENCY = "pulseFrequency";
    
    private ACConstants() {
        // Prevent instantiation
    }
}
