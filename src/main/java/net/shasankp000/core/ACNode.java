package net.shasankp000.core;


import net.minecraft.util.math.BlockPos;
import net.shasankp000.config.ACConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents a node in an AC network (typically a wire block or AC component).
 * Nodes store signal data and connect to neighbors to propagate signals.
 */
public class ACNode {
    private final BlockPos position;
    private final List<ACNode> neighbors;
    private ACSignal signal;
    private ACSignal nextSignal;
    private boolean isSource;
    private UUID networkId;
    
    /**
     * Create a new AC node
     * @param position Block position in world
     * @param isSource Whether this node generates signals (oscillator, inverter, etc.)
     */
    public ACNode(BlockPos position, boolean isSource) {
        this.position = position;
        this.neighbors = new ArrayList<>();
        this.signal = ACSignal.zero();
        this.nextSignal = ACSignal.zero();
        this.isSource = isSource;
        this.networkId = null;
    }
    
    /**
     * Add a neighbor to this node
     */
    public void addNeighbor(ACNode neighbor) {
        if (neighbor != null && !neighbors.contains(neighbor) && !neighbor.equals(this)) {
            neighbors.add(neighbor);
        }
    }
    
    /**
     * Remove a neighbor from this node
     */
    public void removeNeighbor(ACNode neighbor) {
        neighbors.remove(neighbor);
    }
    
    /**
     * Remove all neighbors
     */
    public void clearNeighbors() {
        neighbors.clear();
    }
    
    /**
     * Calculate the next signal state based on neighbors.
     * Uses phasor addition to combine signals from all neighbors.
     * Source nodes skip this calculation (they provide their own signal).
     */
    public void calculateNextSignal(ACConfig config) {
        if (isSource) {
            // Source nodes don't calculate, they provide their own signal
            nextSignal = signal;
            return;
        }
        
        if (neighbors.isEmpty()) {
            // No neighbors = no signal
            nextSignal = ACSignal.zero();
            return;
        }
        
        // Propagate strongest incoming signal for stable transmission.
        // This avoids phase-interference amplitude wobble in long wire chains.
        ACSignal strongestSignal = null;
        for (ACNode neighbor : neighbors) {
            ACSignal neighborSignal = neighbor.signal;
            if (!neighborSignal.isZero()) {
                if (strongestSignal == null || neighborSignal.getAmplitude() > strongestSignal.getAmplitude()) {
                    strongestSignal = neighborSignal;
                }
            }
        }

        if (strongestSignal == null) {
            nextSignal = ACSignal.zero();
            return;
        }

        nextSignal = new ACSignal(
            strongestSignal.getAmplitude(),
            strongestSignal.getPhase(),
            strongestSignal.getFrequency()
        );
    }
    
    /**
     * Apply the calculated next signal (call after all nodes have calculated)
     */
    public void applyNextSignal() {
        signal = nextSignal;
    }
    
    /**
     * Set the signal for this node (used for source nodes)
     */
    public void setSignal(ACSignal signal) {
        this.signal = signal;
        if (isSource) {
            this.nextSignal = signal;
        }
    }
    
    /**
     * Get current signal
     */
    public ACSignal getSignal() {
        return signal;
    }
    
    /**
     * Get block position
     */
    public BlockPos getPosition() {
        return position;
    }
    
    /**
     * Get all neighbors
     */
    public List<ACNode> getNeighbors() {
        return new ArrayList<>(neighbors);
    }
    
    /**
     * Get number of neighbors
     */
    public int getNeighborCount() {
        return neighbors.size();
    }
    
    /**
     * Check if this is a source node
     */
    public boolean isSource() {
        return isSource;
    }
    
    /**
     * Set source status
     */
    public void setSource(boolean source) {
        this.isSource = source;
    }
    
    /**
     * Get network ID this node belongs to
     */
    public UUID getNetworkId() {
        return networkId;
    }
    
    /**
     * Set network ID
     */
    public void setNetworkId(UUID id) {
        this.networkId = id;
    }
    
    /**
     * Check if this node belongs to a network
     */
    public boolean hasNetwork() {
        return networkId != null;
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ACNode)) return false;
        
        ACNode other = (ACNode) obj;
        return position.equals(other.position);
    }
    
    @Override
    public int hashCode() {
        return position.hashCode();
    }
    
    @Override
    public String toString() {
        return String.format("ACNode[pos=%s, source=%s, neighbors=%d, signal=%s]",
            position, isSource, neighbors.size(), signal);
    }
}
