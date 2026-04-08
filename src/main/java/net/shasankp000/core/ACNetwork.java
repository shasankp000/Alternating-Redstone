package net.shasankp000.core;


import net.minecraft.util.math.BlockPos;
import net.shasankp000.config.ACConfig;

import java.util.*;

/**
 * Represents a network of connected AC nodes.
 * Networks have a size limit and update all their nodes each tick.
 */
public class ACNetwork {
    private final UUID id;
    private final Set<ACNode> nodes;
    private final Set<BlockPos> sourcePositions;
    private boolean isDirty;
    private final int maxNodes;
    private final ACConfig config;
    
    /**
     * Create a new AC network
     * @param config Configuration for network behavior
     */
    public ACNetwork(ACConfig config) {
        this.id = UUID.randomUUID();
        this.nodes = new HashSet<>();
        this.sourcePositions = new HashSet<>();
        this.isDirty = false;
        this.maxNodes = config.maxNodesPerNetwork;
        this.config = config;
    }
    
    /**
     * Try to add a node to this network
     * @return true if added successfully, false if network is full
     */
    public boolean addNode(ACNode node) {
        if (nodes.size() >= maxNodes) {
            return false; // Network full
        }
        
        boolean added = nodes.add(node);
        if (added) {
            node.setNetworkId(id);
            if (node.isSource()) {
                sourcePositions.add(node.getPosition());
            }
            isDirty = true;
        }
        return added;
    }
    
    /**
     * Remove a node from this network
     */
    public void removeNode(ACNode node) {
        if (nodes.remove(node)) {
            node.setNetworkId(null);
            sourcePositions.remove(node.getPosition());
            isDirty = true;
        }
    }
    
    /**
     * Update all nodes in the network (called each tick)
     * This is the core signal propagation algorithm.
     */
    public void update() {
        ACSignal strongestDrivenSource = null;
        for (ACNode node : nodes) {
            if (!node.isSource()) {
                continue;
            }
            ACSignal sourceSignal = node.getSignal();
            if (sourceSignal.isZero()) {
                continue;
            }
            if (strongestDrivenSource == null || sourceSignal.getAmplitude() > strongestDrivenSource.getAmplitude()) {
                strongestDrivenSource = sourceSignal;
            }
        }

        if (strongestDrivenSource != null) {
            // Driven mode: propagate strongest source signal across this connected network.
            // This avoids stale floating amplitudes while keeping long-distance lossless behavior.
            for (ACNode node : nodes) {
                if (!node.isSource()) {
                    node.setSignal(new ACSignal(
                        strongestDrivenSource.getAmplitude(),
                        strongestDrivenSource.getPhase(),
                        strongestDrivenSource.getFrequency()
                    ));
                }
            }
        } else {
            // Undriven mode: discharge all non-source nodes over time.
            boolean hasResidualSignal = false;
            for (ACNode node : nodes) {
                if (!node.isSource()) {
                    ACSignal discharged = node.getSignal().applyDamping(config.dampingFactor);
                    node.setSignal(discharged);
                    if (!discharged.isZero()) {
                        hasResidualSignal = true;
                    }
                }
            }

            if (!hasResidualSignal && !isDirty && sourcePositions.isEmpty()) {
                return;
            }
        }
        
        isDirty = false;
    }
    
    /**
     * Mark a position as a source (generates signals)
     */
    public void markSource(BlockPos pos) {
        sourcePositions.add(pos);
        isDirty = true;
    }
    
    /**
     * Unmark a position as a source
     */
    public void unmarkSource(BlockPos pos) {
        sourcePositions.remove(pos);
        isDirty = true;
    }
    
    /**
     * Check if this network has active signal sources
     */
    public boolean hasActiveSources() {
        return !sourcePositions.isEmpty();
    }
    
    /**
     * Mark the network as needing an update
     */
    public void markDirty() {
        this.isDirty = true;
    }
    
    /**
     * Get a node at a specific position
     */
    public ACNode getNodeAt(BlockPos pos) {
        return nodes.stream()
            .filter(n -> n.getPosition().equals(pos))
            .findFirst()
            .orElse(null);
    }
    
    /**
     * Check if this network contains a position
     */
    public boolean containsPosition(BlockPos pos) {
        return nodes.stream().anyMatch(n -> n.getPosition().equals(pos));
    }
    
    /**
     * Create an immutable snapshot for parallel processing
     */
    public NetworkSnapshot createSnapshot() {
        return new NetworkSnapshot(id, new HashSet<>(nodes), new HashSet<>(sourcePositions), config);
    }
    
    /**
     * Apply results from a snapshot back to this network
     */
    public void applySnapshot(NetworkSnapshot snapshot) {
        if (!snapshot.getId().equals(this.id)) {
            throw new IllegalArgumentException("Snapshot ID doesn't match network ID");
        }
        
        for (ACNode node : nodes) {
            ACNode snapshotNode = snapshot.getNode(node.getPosition());
            if (snapshotNode != null) {
                node.setSignal(snapshotNode.getSignal());
            }
        }
    }
    
    // Getters
    
    public UUID getId() {
        return id;
    }
    
    public Set<ACNode> getNodes() {
        return Collections.unmodifiableSet(nodes);
    }
    
    public int getSize() {
        return nodes.size();
    }
    
    public boolean isFull() {
        return nodes.size() >= maxNodes;
    }
    
    public int getMaxNodes() {
        return maxNodes;
    }
    
    public Set<BlockPos> getSourcePositions() {
        return Collections.unmodifiableSet(sourcePositions);
    }
    
    public boolean isDirty() {
        return isDirty;
    }
    
    @Override
    public String toString() {
        return String.format("ACNetwork[id=%s, nodes=%d/%d, sources=%d]",
            id.toString().substring(0, 8), nodes.size(), maxNodes, sourcePositions.size());
    }
}

/**
 * Immutable snapshot of a network for parallel processing.
 * Used to safely process network updates on worker threads.
 */
class NetworkSnapshot {
    private final UUID id;
    private final Set<ACNode> nodes;
    private final Set<BlockPos> sources;
    private final ACConfig config;
    
    public NetworkSnapshot(UUID id, Set<ACNode> nodes, Set<BlockPos> sources, ACConfig config) {
        this.id = id;
        this.nodes = nodes;
        this.sources = sources;
        this.config = config;
    }
    
    /**
     * Process this snapshot (calculate signal updates)
     * This runs on a worker thread, so it must not modify world state.
     */
    public void process() {
        ACSignal strongestDrivenSource = null;
        for (ACNode node : nodes) {
            if (!node.isSource()) {
                continue;
            }
            ACSignal sourceSignal = node.getSignal();
            if (sourceSignal.isZero()) {
                continue;
            }
            if (strongestDrivenSource == null || sourceSignal.getAmplitude() > strongestDrivenSource.getAmplitude()) {
                strongestDrivenSource = sourceSignal;
            }
        }

        if (strongestDrivenSource != null) {
            for (ACNode node : nodes) {
                if (!node.isSource()) {
                    node.setSignal(new ACSignal(
                        strongestDrivenSource.getAmplitude(),
                        strongestDrivenSource.getPhase(),
                        strongestDrivenSource.getFrequency()
                    ));
                }
            }
            return;
        }

        for (ACNode node : nodes) {
            if (!node.isSource()) {
                node.setSignal(node.getSignal().applyDamping(config.dampingFactor));
            }
        }
    }
    
    public ACNode getNode(BlockPos pos) {
        return nodes.stream()
            .filter(n -> n.getPosition().equals(pos))
            .findFirst()
            .orElse(null);
    }
    
    public UUID getId() {
        return id;
    }
    
    public Set<ACNode> getNodes() {
        return nodes;
    }
}
