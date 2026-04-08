package net.shasankp000.core;

import net.minecraft.nbt.NbtCompound;
import net.shasankp000.util.ACConstants;
import net.shasankp000.util.SignalMath;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Represents an AC (Alternating Current) signal with amplitude, phase, and frequency.
 * Signals follow the model: x(t) = A * sin(ωt + φ)
 * where A = amplitude, ω = 2πf (angular frequency), φ = phase
 */
public class ACSignal {
    private final double amplitude;    // 0.0 to 1.0
    private final double phase;        // 0 to 2π radians
    private final double frequency;    // 0.5 to 5 Hz
    
    /**
     * Create a new AC signal
     */
    public ACSignal(double amplitude, double phase, double frequency) {
        this.amplitude = SignalMath.clampAmplitude(amplitude);
        this.phase = SignalMath.normalizePhase(phase);
        this.frequency = SignalMath.clampFrequency(frequency);
    }
    
    /**
     * Create a zero signal (no amplitude)
     */
    public static ACSignal zero() {
        return new ACSignal(0, 0, ACConstants.DEFAULT_FREQUENCY);
    }
    
    /**
     * Calculate instantaneous value at current game time
     * @param gameTime Current world time in ticks
     * @return Instantaneous signal value (can be negative)
     */
    public double getValue(long gameTime) {
        double t = SignalMath.ticksToSeconds(gameTime);
        return amplitude * Math.sin(2 * Math.PI * frequency * t + phase);
    }
    
    /**
     * Get power level for blockstate (0-15)
     * Maps sine wave [-amplitude, +amplitude] to [0, 15]
     * @param gameTime Current world time in ticks
     * @return Power level from 0 to 15
     */
    public int getPowerLevel(long gameTime) {
        if (amplitude < 0.001) { // Essentially zero
            return 0;
        }
        
        double value = getValue(gameTime);
        // Map from [-amplitude, +amplitude] to [0, 15]
        double normalized = (value + amplitude) / (2 * amplitude);
        return (int) Math.round(normalized * ACConstants.MAX_POWER_LEVEL);
    }
    
    /**
     * Combine multiple signals using phasor addition.
     * Implementation follows the design rule: highest amplitude dominates frequency,
     * equal amplitudes add up (phasor addition).
     * 
     * @param signals List of signals to combine
     * @return Combined signal
     */
    public static ACSignal combine(List<ACSignal> signals) {
        if (signals == null || signals.isEmpty()) {
            return zero();
        }
        
        if (signals.size() == 1) {
            return signals.get(0);
        }
        
        // Find dominant frequency (from highest amplitude signal)
        ACSignal dominant = signals.stream()
            .max(Comparator.comparingDouble(s -> s.amplitude))
            .orElse(signals.get(0));
        
        double dominantFreq = dominant.frequency;
        
        // Separate signals by frequency (only combine signals at same frequency)
        List<ACSignal> sameFreqSignals = signals.stream()
            .filter(s -> SignalMath.frequenciesEqual(s.frequency, dominantFreq))
            .collect(Collectors.toList());
        
        if (sameFreqSignals.isEmpty()) {
            return zero();
        }
        
        // Phasor addition: sum complex components
        double sumSin = 0;
        double sumCos = 0;
        
        for (ACSignal signal : sameFreqSignals) {
            sumSin += signal.amplitude * Math.sin(signal.phase);
            sumCos += signal.amplitude * Math.cos(signal.phase);
        }
        
        // Convert back to polar form
        double resultAmplitude = Math.sqrt(sumSin * sumSin + sumCos * sumCos);
        double resultPhase = Math.atan2(sumSin, sumCos);
        
        return new ACSignal(resultAmplitude, resultPhase, dominantFreq);
    }
    
    /**
     * Apply damping to this signal (signal loss over distance)
     * @param dampingFactor Multiplier for amplitude (typically 0.98 for 2% loss)
     * @return New signal with reduced amplitude
     */
    public ACSignal applyDamping(double dampingFactor) {
        return new ACSignal(amplitude * dampingFactor, phase, frequency);
    }
    
    /**
     * Advance the phase by one tick
     * @return New signal with advanced phase
     */
    public ACSignal advancePhase() {
        double phaseIncrement = 2 * Math.PI * frequency * ACConstants.SECONDS_PER_TICK;
        return new ACSignal(amplitude, phase + phaseIncrement, frequency);
    }
    
    /**
     * Check if this signal is effectively zero (amplitude near zero)
     */
    public boolean isZero() {
        return amplitude < 0.001;
    }
    
    // Getters
    public double getAmplitude() {
        return amplitude;
    }
    
    public double getPhase() {
        return phase;
    }
    
    public double getFrequency() {
        return frequency;
    }
    
    // NBT Serialization
    
    /**
     * Serialize this signal to NBT
     */
    public NbtCompound toNbt() {
        NbtCompound tag = new NbtCompound();
        tag.putDouble(ACConstants.NBT_AMPLITUDE, amplitude);
        tag.putDouble(ACConstants.NBT_PHASE, phase);
        tag.putDouble(ACConstants.NBT_FREQUENCY, frequency);
        return tag;
    }
    
    /**
     * Deserialize signal from NBT
     */
    public static ACSignal fromNbt(NbtCompound tag) {
        if (tag == null) {
            return zero();
        }
        
        double amplitude = tag.getDouble(ACConstants.NBT_AMPLITUDE);
        double phase = tag.getDouble(ACConstants.NBT_PHASE);
        double frequency = tag.getDouble(ACConstants.NBT_FREQUENCY);
        
        // If frequency is missing or invalid, use default
        if (frequency < ACConstants.MIN_FREQUENCY || frequency > ACConstants.MAX_FREQUENCY) {
            frequency = ACConstants.DEFAULT_FREQUENCY;
        }
        
        return new ACSignal(amplitude, phase, frequency);
    }
    
    @Override
    public String toString() {
        return String.format("ACSignal[A=%.3f, f=%.2fHz, φ=%.2frad]", amplitude, frequency, phase);
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ACSignal)) return false;
        
        ACSignal other = (ACSignal) obj;
        return Math.abs(amplitude - other.amplitude) < 0.0001 &&
               Math.abs(phase - other.phase) < 0.0001 &&
               Math.abs(frequency - other.frequency) < 0.0001;
    }
    
    @Override
    public int hashCode() {
        int result = 17;
        result = 31 * result + Double.hashCode(amplitude);
        result = 31 * result + Double.hashCode(phase);
        result = 31 * result + Double.hashCode(frequency);
        return result;
    }
}
