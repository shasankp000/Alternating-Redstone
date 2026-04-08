package net.shasankp000.core;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.shasankp000.blocks.ACWireBlock;
import net.shasankp000.blocks.InverterBlock;
import net.shasankp000.blocks.OscillatorBlock;
import net.shasankp000.blocks.RectifierBlock;
import net.shasankp000.AlternatingRedstone;
import net.shasankp000.blockentity.InverterBlockEntity;
import net.shasankp000.blockentity.OscillatorBlockEntity;
import net.shasankp000.config.ACConfig;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * Global manager for all AC networks.
 * Handles network creation, updates, and parallel processing.
 * This is a singleton that exists per server.
 */
public class ACNetworkManager {
    private static final Map<ServerWorld, ACNetworkManager> INSTANCES = new HashMap<>();
    
    private final ConcurrentHashMap<UUID, ACNetwork> networks;
    private final ConcurrentHashMap<BlockPos, ACNode> nodeRegistry;
    private final ExecutorService asyncExecutor;
    private final ACConfig config;
    
    private long lastTickTime = 0;
    private double averageTickTime = 0;
    private long totalUpdates = 0;
    
    private ACNetworkManager(ACConfig config) {
        this.networks = new ConcurrentHashMap<>();
        this.nodeRegistry = new ConcurrentHashMap<>();
        this.config = config;
        
        // Create thread pool for parallel processing
        int threadCount = Math.max(2, Runtime.getRuntime().availableProcessors() - 1);
        this.asyncExecutor = Executors.newFixedThreadPool(
            threadCount,
            r -> {
                Thread thread = new Thread(r, "AC-Network-Worker");
                thread.setDaemon(true);
                return thread;
            }
        );
        
        AlternatingRedstone.LOGGER.info("AC Network Manager initialized with {} worker threads", threadCount);
    }
    
    /**
     * Get the manager instance for a world
     */
    public static ACNetworkManager getInstance(ServerWorld world) {
        return INSTANCES.computeIfAbsent(world, w -> new ACNetworkManager(ACConfig.getDefault()));
    }
    
    /**
     * Get the manager instance with custom config
     */
    public static ACNetworkManager getInstance(ServerWorld world, ACConfig config) {
        return INSTANCES.computeIfAbsent(world, w -> new ACNetworkManager(config));
    }
    
    /**
     * Called every server tick to update all networks
     */
    public void tick(ServerWorld world) {
        long startTime = System.nanoTime();

        refreshSourceSignals(world);
        
        // Get networks that need updating.
        // Include source-less networks that still carry residual signal so they can discharge.
        List<ACNetwork> activeNetworks = networks.values().stream()
            .filter(net -> net.hasActiveSources() || net.isDirty() || hasResidualSignals(net))
            .collect(Collectors.toList());
        
        if (activeNetworks.isEmpty()) {
            return;
        }
        
        // Process networks (parallel or sequential based on config)
        if (activeNetworks.size() > 1 && config.enableParallelProcessing) {
            processNetworksParallel(activeNetworks, world);
        } else {
            processNetworksSequential(activeNetworks, world);
        }
        
        // Update performance metrics
        long endTime = System.nanoTime();
        lastTickTime = (endTime - startTime) / 1_000_000; // Convert to ms
        averageTickTime = averageTickTime * 0.9 + lastTickTime * 0.1; // Exponential moving average
        totalUpdates++;
        
        // Warn if over budget (every 100 ticks to avoid spam)
        if (totalUpdates % 100 == 0 && averageTickTime > config.targetTickBudgetMs) {
            AlternatingRedstone.LOGGER.warn(
                "AC network processing exceeding budget: {}ms average (target: {}ms) - {} active networks",
                String.format("%.2f", averageTickTime), config.targetTickBudgetMs, activeNetworks.size()
            );
        }
    }

    private void refreshSourceSignals(ServerWorld world) {
        for (ACNetwork network : networks.values()) {
            for (BlockPos sourcePos : network.getSourcePositions()) {
                ACNode node = nodeRegistry.get(sourcePos);
                if (node == null) {
                    continue;
                }

                if (world.getBlockEntity(sourcePos) instanceof InverterBlockEntity inverter) {
                    updateSourceSignal(world, sourcePos, new ACSignal(inverter.getAmplitude(), inverter.getPhase(), inverter.getFrequency()));
                    inverter.advancePhase();
                } else if (world.getBlockEntity(sourcePos) instanceof OscillatorBlockEntity oscillator) {
                    int dcPower = world.getReceivedRedstonePower(sourcePos);
                    oscillator.updateFromDcInput(dcPower);
                    if (world.getBlockState(sourcePos).getBlock() instanceof net.shasankp000.blocks.OscillatorBlock oscillatorBlock) {
                        oscillatorBlock.syncVisualMode(world, sourcePos, oscillator);
                    }
                    double amplitude = oscillator.getAmplitude();
                    updateSourceSignal(world, sourcePos, new ACSignal(amplitude, oscillator.getPhase(), oscillator.getFrequency()));
                    oscillator.advancePhase();
                }
            }
        }
    }

    private boolean hasResidualSignals(ACNetwork network) {
        for (ACNode node : network.getNodes()) {
            if (!node.getSignal().isZero()) {
                return true;
            }
        }
        return false;
    }
    
    /**
     * Process networks sequentially on main thread
     */
    private void processNetworksSequential(List<ACNetwork> networks, ServerWorld world) {
        for (ACNetwork network : networks) {
            network.update();
            syncNetworkToWorld(network, world);
        }
    }
    
    /**
     * Process networks in parallel on worker threads
     */
    private void processNetworksParallel(List<ACNetwork> networks, ServerWorld world) {
        // Create snapshots (fast, on main thread)
        List<NetworkSnapshot> snapshots = networks.stream()
            .map(ACNetwork::createSnapshot)
            .collect(Collectors.toList());
        
        // Process snapshots in parallel (on worker threads)
        List<CompletableFuture<NetworkSnapshot>> futures = snapshots.stream()
            .map(snapshot -> CompletableFuture.supplyAsync(() -> {
                snapshot.process();
                return snapshot;
            }, asyncExecutor))
            .collect(Collectors.toList());
        
        // Wait for all to complete
        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get(50, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            AlternatingRedstone.LOGGER.error("AC network parallel processing timeout!");
            return; // Skip this tick
        } catch (Exception e) {
            AlternatingRedstone.LOGGER.error("Error in parallel network processing", e);
            return;
        }
        
        // Apply results back to networks (on main thread)
        for (int i = 0; i < networks.size(); i++) {
            ACNetwork network = networks.get(i);
            try {
                NetworkSnapshot snapshot = futures.get(i).get();
                network.applySnapshot(snapshot);
                syncNetworkToWorld(network, world);
            } catch (Exception e) {
                AlternatingRedstone.LOGGER.error("Error applying network snapshot", e);
            }
        }
    }
    
    /**
     * Sync network node states to world blocks
     * This updates block power levels based on signal values
     */
    private void syncNetworkToWorld(ACNetwork network, ServerWorld world) {
        long gameTime = world.getTime();
        
        for (ACNode node : network.getNodes()) {
            BlockPos pos = node.getPosition();

            if (world.getBlockState(pos).getBlock() instanceof ACWireBlock) {
                BlockState wireState = world.getBlockState(pos);
                int newPower = node.getSignal().getPowerLevel(gameTime);
                int currentPower = wireState.get(ACWireBlock.POWER);
                boolean newLit = newPower > 0;
                boolean currentLit = wireState.get(ACWireBlock.LIT);

                boolean newNorth = isWireRenderableConnection(world, pos.offset(Direction.NORTH));
                boolean newEast = isWireRenderableConnection(world, pos.offset(Direction.EAST));
                boolean newSouth = isWireRenderableConnection(world, pos.offset(Direction.SOUTH));
                boolean newWest = isWireRenderableConnection(world, pos.offset(Direction.WEST));
                boolean newUp = isWireRenderableConnection(world, pos.offset(Direction.UP));
                boolean newDown = isWireRenderableConnection(world, pos.offset(Direction.DOWN));
                boolean newVertical = isWireRenderableConnection(world, pos.offset(Direction.UP))
                    || isWireRenderableConnection(world, pos.offset(Direction.DOWN));

                boolean currentNorth = wireState.get(ACWireBlock.NORTH);
                boolean currentEast = wireState.get(ACWireBlock.EAST);
                boolean currentSouth = wireState.get(ACWireBlock.SOUTH);
                boolean currentWest = wireState.get(ACWireBlock.WEST);
                boolean currentUp = wireState.get(ACWireBlock.UP);
                boolean currentDown = wireState.get(ACWireBlock.DOWN);
                boolean currentVertical = wireState.get(ACWireBlock.VERTICAL);

                if (newPower != currentPower || newLit != currentLit
                    || newNorth != currentNorth || newEast != currentEast
                    || newSouth != currentSouth || newWest != currentWest
                    || newUp != currentUp || newDown != currentDown
                    || newVertical != currentVertical) {
                    world.setBlockState(
                        pos,
                        wireState
                            .with(ACWireBlock.POWER, newPower)
                            .with(ACWireBlock.LIT, newLit)
                            .with(ACWireBlock.NORTH, newNorth)
                            .with(ACWireBlock.EAST, newEast)
                            .with(ACWireBlock.SOUTH, newSouth)
                            .with(ACWireBlock.WEST, newWest)
                            .with(ACWireBlock.UP, newUp)
                            .with(ACWireBlock.DOWN, newDown)
                            .with(ACWireBlock.VERTICAL, newVertical),
                        Block.NOTIFY_LISTENERS
                    );
                }

                for (Direction direction : Direction.values()) {
                    BlockPos neighborPos = pos.offset(direction);
                    if (world.getBlockState(neighborPos).getBlock() instanceof RectifierBlock) {
                        RectifierBlock.updateAt(world, neighborPos);
                    }
                }
            }
        }
    }

    private boolean isWireRenderableConnection(ServerWorld world, BlockPos pos) {
        if (nodeRegistry.containsKey(pos)) {
            return true;
        }

        Block block = world.getBlockState(pos).getBlock();
        return block instanceof ACWireBlock
            || block instanceof InverterBlock
            || block instanceof OscillatorBlock
            || block instanceof RectifierBlock;
    }
    
    // Network Management
    
    /**
     * Create a new network
     */
    public ACNetwork createNetwork() {
        ACNetwork network = new ACNetwork(config);
        networks.put(network.getId(), network);
        AlternatingRedstone.LOGGER.debug("Created network {}", network.getId());
        return network;
    }
    
    /**
     * Remove a network
     */
    public void removeNetwork(UUID id) {
        ACNetwork network = networks.remove(id);
        if (network != null) {
            // Clean up all nodes in this network
            for (ACNode node : network.getNodes()) {
                nodeRegistry.remove(node.getPosition());
            }
            AlternatingRedstone.LOGGER.debug("Removed network {}", id);
        }
    }
    
    /**
     * Get or create a node at a position
     */
    public ACNode getOrCreateNode(BlockPos pos, boolean isSource) {
        return nodeRegistry.computeIfAbsent(pos, p -> new ACNode(p, isSource));
    }
    
    /**
     * Get a node at a position (returns null if doesn't exist)
     */
    public ACNode getNode(BlockPos pos) {
        return nodeRegistry.get(pos);
    }
    
    /**
     * Remove a node
     */
    public void removeNode(BlockPos pos) {
        ACNode node = nodeRegistry.remove(pos);
        if (node != null && node.getNetworkId() != null) {
            for (ACNode neighbor : node.getNeighbors()) {
                neighbor.removeNeighbor(node);
                if (neighbor.getNetworkId() != null) {
                    ACNetwork neighborNetwork = networks.get(neighbor.getNetworkId());
                    if (neighborNetwork != null) {
                        neighborNetwork.markDirty();
                    }
                }
            }

            ACNetwork network = networks.get(node.getNetworkId());
            if (network != null) {
                if (node.isSource()) {
                    network.unmarkSource(pos);
                }
                network.removeNode(node);

                // If network is now empty, remove it
                if (network.getSize() == 0) {
                    removeNetwork(network.getId());
                } else {
                    repartitionNetwork(network);
                }
            }
        }
    }

    private void repartitionNetwork(ACNetwork network) {
        Set<ACNode> remaining = new HashSet<>(network.getNodes());
        if (remaining.isEmpty()) {
            return;
        }

        List<Set<ACNode>> components = new ArrayList<>();
        Set<ACNode> visited = new HashSet<>();

        for (ACNode start : remaining) {
            if (visited.contains(start)) {
                continue;
            }

            Set<ACNode> component = new HashSet<>();
            ArrayDeque<ACNode> queue = new ArrayDeque<>();
            queue.add(start);
            visited.add(start);

            while (!queue.isEmpty()) {
                ACNode current = queue.poll();
                component.add(current);

                for (ACNode neighbor : current.getNeighbors()) {
                    if (!remaining.contains(neighbor) || visited.contains(neighbor)) {
                        continue;
                    }
                    visited.add(neighbor);
                    queue.add(neighbor);
                }
            }

            components.add(component);
        }

        if (components.size() <= 1) {
            network.markDirty();
            return;
        }

        // Remove old network and rebuild each connected component as a separate network.
        networks.remove(network.getId());

        for (Set<ACNode> component : components) {
            ACNetwork newNetwork = new ACNetwork(config);
            networks.put(newNetwork.getId(), newNetwork);

            for (ACNode componentNode : component) {
                componentNode.setNetworkId(null);
                newNetwork.addNode(componentNode);
            }

            newNetwork.markDirty();
        }
    }

    public void registerNode(ServerWorld world, BlockPos pos, boolean isSource) {
        ACNode node = getOrCreateNode(pos, isSource);
        node.setSource(isSource);

        // Remove stale reverse links before rebuilding adjacency.
        for (ACNode oldNeighbor : node.getNeighbors()) {
            oldNeighbor.removeNeighbor(node);
        }
        node.clearNeighbors();

        Set<ACNetwork> neighboringNetworks = new LinkedHashSet<>();

        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = pos.offset(direction);
            ACNode neighbor = nodeRegistry.get(neighborPos);
            if (neighbor == null) {
                continue;
            }

            if (!canNodesConnect(world, pos, neighborPos, direction)) {
                continue;
            }

            node.addNeighbor(neighbor);
            neighbor.addNeighbor(node);

            if (neighbor.getNetworkId() != null) {
                ACNetwork network = networks.get(neighbor.getNetworkId());
                if (network != null) {
                    neighboringNetworks.add(network);
                }
            }
        }

        ACNetwork assignedNetwork = null;

        if (node.getNetworkId() != null) {
            assignedNetwork = networks.get(node.getNetworkId());
        }

        if (assignedNetwork == null) {
            if (!neighboringNetworks.isEmpty()) {
                assignedNetwork = neighboringNetworks.iterator().next();
            } else {
                assignedNetwork = createNetwork();
            }
        }

        if (assignedNetwork.getNodeAt(pos) == null) {
            if (!assignedNetwork.addNode(node)) {
                AlternatingRedstone.LOGGER.warn("Failed to add AC node at {}. Network {} reached max size {}", pos, assignedNetwork.getId(), assignedNetwork.getMaxNodes());
                return;
            }
        }

        if (isSource) {
            assignedNetwork.markSource(pos);
        }

        // If this node bridges multiple previously separate networks,
        // merge them so signals propagate across the new connection.
        if (neighboringNetworks.size() > 1) {
            mergeNetworks(assignedNetwork, neighboringNetworks);
        }

        assignedNetwork.markDirty();

        for (ACNetwork neighboringNetwork : neighboringNetworks) {
            neighboringNetwork.markDirty();
        }
    }

    private boolean canNodesConnect(ServerWorld world, BlockPos a, BlockPos b, Direction direction) {
        if (direction.getAxis() != Direction.Axis.Y) {
            return true;
        }

        BlockState aState = world.getBlockState(a);
        if (aState.getBlock() instanceof ACWireBlock && aState.get(ACWireBlock.STACK_ISOLATED)) {
            return false;
        }

        BlockState bState = world.getBlockState(b);
        if (bState.getBlock() instanceof ACWireBlock && bState.get(ACWireBlock.STACK_ISOLATED)) {
            return false;
        }

        return true;
    }

    private void mergeNetworks(ACNetwork target, Set<ACNetwork> candidates) {
        for (ACNetwork candidate : candidates) {
            if (candidate == target) {
                continue;
            }

            Set<ACNode> movingNodes = new HashSet<>(candidate.getNodes());
            for (ACNode movingNode : movingNodes) {
                candidate.removeNode(movingNode);
                if (target.getNodeAt(movingNode.getPosition()) == null) {
                    if (!target.addNode(movingNode)) {
                        AlternatingRedstone.LOGGER.warn(
                            "Unable to merge node {} into network {} due to size cap {}",
                            movingNode.getPosition(),
                            target.getId(),
                            target.getMaxNodes()
                        );
                        continue;
                    }
                }

                if (movingNode.isSource()) {
                    target.markSource(movingNode.getPosition());
                }
            }

            networks.remove(candidate.getId());
        }
    }

    public void updateSourceSignal(ServerWorld world, BlockPos pos, ACSignal signal) {
        rebuildConnectedFromPosition(world, pos);

        ACNode node = getOrCreateNode(pos, true);
        node.setSource(true);
        node.setSignal(signal);

        if (node.getNetworkId() == null) {
            registerNode(world, pos, true);
            return;
        }

        ACNetwork network = networks.get(node.getNetworkId());
        if (network != null) {
            network.markSource(pos);
            network.markDirty();
        }
    }

    public void rebuildConnectedFromPosition(ServerWorld world, BlockPos sourcePos) {
        // Purge stale node entries for broken wires/sources before rebuilding.
        Iterator<Map.Entry<BlockPos, ACNode>> it = nodeRegistry.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, ACNode> entry = it.next();
            Block block = world.getBlockState(entry.getKey()).getBlock();
            boolean isValidNodeBlock = block instanceof ACWireBlock
                || block instanceof InverterBlock
                || block instanceof OscillatorBlock;
            if (!isValidNodeBlock) {
                ACNode staleNode = entry.getValue();
                if (staleNode.getNetworkId() != null) {
                    ACNetwork oldNetwork = networks.get(staleNode.getNetworkId());
                    if (oldNetwork != null) {
                        oldNetwork.removeNode(staleNode);
                    }
                }
                for (ACNode neighbor : staleNode.getNeighbors()) {
                    neighbor.removeNeighbor(staleNode);
                }
                it.remove();
            }
        }

        int maxScan = Math.max(config.maxNodesPerNetwork * 4, 4096);
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(sourcePos);

        while (!queue.isEmpty() && visited.size() < maxScan) {
            BlockPos current = queue.poll();
            if (!visited.add(current)) {
                continue;
            }

            Block currentBlock = world.getBlockState(current).getBlock();
            boolean isWire = currentBlock instanceof ACWireBlock;
            boolean isSource = currentBlock instanceof InverterBlock || currentBlock instanceof OscillatorBlock;

            if (isWire || isSource) {
                registerNode(world, current, isSource);

                for (Direction direction : Direction.values()) {
                    BlockPos neighborPos = current.offset(direction);
                    Block neighborBlock = world.getBlockState(neighborPos).getBlock();
                    if (neighborBlock instanceof ACWireBlock || neighborBlock instanceof InverterBlock || neighborBlock instanceof OscillatorBlock) {
                        queue.add(neighborPos);
                    }
                }
            }
        }

        // Ensure vertical stack-isolation flags are reflected immediately after rebuild.
        for (BlockPos rebuiltPos : visited) {
            BlockState state = world.getBlockState(rebuiltPos);
            if (!(state.getBlock() instanceof ACWireBlock)) {
                continue;
            }

            boolean isolated = state.get(ACWireBlock.STACK_ISOLATED);
            if (isolated) {
                continue;
            }

            // If a non-isolated wire sits directly above/below another wire, rebuild once more to link vertically.
            if (world.getBlockState(rebuiltPos.up()).getBlock() instanceof ACWireBlock
                || world.getBlockState(rebuiltPos.down()).getBlock() instanceof ACWireBlock) {
                registerNode(world, rebuiltPos, false);
            }
        }
    }
    
    /**
     * Get the network a position belongs to
     */
    public ACNetwork getNetworkForPosition(BlockPos pos) {
        ACNode node = nodeRegistry.get(pos);
        if (node != null && node.getNetworkId() != null) {
            return networks.get(node.getNetworkId());
        }
        return null;
    }
    
    /**
     * Find all networks connected to a list of positions
     */
    public Set<ACNetwork> getConnectedNetworks(Collection<BlockPos> positions) {
        Set<ACNetwork> connectedNetworks = new HashSet<>();
        for (BlockPos pos : positions) {
            ACNetwork network = getNetworkForPosition(pos);
            if (network != null) {
                connectedNetworks.add(network);
            }
        }
        return connectedNetworks;
    }
    
    // Statistics
    
    public int getNetworkCount() {
        return networks.size();
    }
    
    public int getNodeCount() {
        return nodeRegistry.size();
    }
    
    public long getLastTickTime() {
        return lastTickTime;
    }
    
    public double getAverageTickTime() {
        return averageTickTime;
    }
    
    public ACConfig getConfig() {
        return config;
    }
    
    /**
     * Cleanup when server stops
     */
    public void shutdown() {
        AlternatingRedstone.LOGGER.info("Shutting down AC Network Manager...");
        
        asyncExecutor.shutdown();
        try {
            if (!asyncExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                asyncExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            asyncExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        
        networks.clear();
        nodeRegistry.clear();
        
        AlternatingRedstone.LOGGER.info("AC Network Manager shutdown complete");
    }
    
    /**
     * Remove manager instance for a world (called on world unload)
     */
    public static void removeInstance(ServerWorld world) {
        ACNetworkManager manager = INSTANCES.remove(world);
        if (manager != null) {
            manager.shutdown();
        }
    }
}
