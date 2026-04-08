package net.shasankp000.util;

/**
 * Mathematical utilities for AC signal processing
 */
public class SignalMath {
    
    /**
     * Clamp a value between min and max
     */
    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
    
    /**
     * Clamp amplitude to valid range [0, 1]
     */
    public static double clampAmplitude(double amplitude) {
        return clamp(amplitude, ACConstants.MIN_AMPLITUDE, ACConstants.MAX_AMPLITUDE);
    }
    
    /**
     * Clamp frequency to valid range [MIN_FREQUENCY, MAX_FREQUENCY]
     */
    public static double clampFrequency(double frequency) {
        return clamp(frequency, ACConstants.MIN_FREQUENCY, ACConstants.MAX_FREQUENCY);
    }
    
    /**
     * Normalize phase to range [0, 2π)
     */
    public static double normalizePhase(double phase) {
        double normalized = phase % ACConstants.TWO_PI;
        return normalized < 0 ? normalized + ACConstants.TWO_PI : normalized;
    }
    
    /**
     * Convert phase from radians to degrees
     */
    public static int phaseToDegrees(double phaseRadians) {
        return (int) Math.toDegrees(phaseRadians);
    }
    
    /**
     * Convert phase from degrees to radians
     */
    public static double degreesToPhase(double degrees) {
        return Math.toRadians(degrees);
    }
    
    /**
     * Convert game time (ticks) to seconds
     */
    public static double ticksToSeconds(long ticks) {
        return ticks * ACConstants.SECONDS_PER_TICK;
    }
    
    /**
     * Map a value from one range to another
     */
    public static double mapRange(double value, double inMin, double inMax, double outMin, double outMax) {
        return outMin + (value - inMin) * (outMax - outMin) / (inMax - inMin);
    }
    
    /**
     * Convert amplitude (0-1) to percentage
     */
    public static int amplitudeToPercent(double amplitude) {
        return (int) (clampAmplitude(amplitude) * 100);
    }
    
    /**
     * Check if two frequencies are approximately equal (within threshold)
     */
    public static boolean frequenciesEqual(double freq1, double freq2, double threshold) {
        return Math.abs(freq1 - freq2) < threshold;
    }
    
    /**
     * Check if two frequencies are equal (default threshold of 0.01 Hz)
     */
    public static boolean frequenciesEqual(double freq1, double freq2) {
        return frequenciesEqual(freq1, freq2, 0.01);
    }
    
    private SignalMath() {
        // Prevent instantiation
    }
}
