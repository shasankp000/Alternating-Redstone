package net.shasankp000.blockentity;

import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.shasankp000.blocks.CoolerBlock;
import net.shasankp000.blocks.DamagedDynamoBlock;
import net.shasankp000.blocks.HybridDynamoBlock;
import net.shasankp000.core.ACNetworkManager;
import net.shasankp000.core.ACNode;
import net.shasankp000.registry.ModBlockEntities;
import net.shasankp000.registry.ModBlocks;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyStorage;

public class HybridDynamoBlockEntity extends BlockEntity {
    public enum Mode {
        IDLE,
        DC_ONLY,
        AC_ONLY,
        HYBRID
    }

    public enum HeatZone {
        NORMAL,
        OVERHEATING,
        CRITICAL
    }

    private static final long CAPACITY = 10_000;
    private static final long MAX_EXTRACT = 240;
    private static final long MAX_INSERT = 240;
    private static final double MAX_DC_FE_PER_TICK = 80.0;
    private static final double MAX_AC_FE_PER_TICK = 120.0;
    private static final double HEAT_GAIN_DC_ONLY = 0.35;
    private static final double HEAT_GAIN_AC_ONLY = 0.45;
    private static final double HEAT_GAIN_HYBRID = 1.25;
    private static final double PASSIVE_COOLING = 0.30;
    private static final double COOLER_BONUS = 1.20;
    private static final double OVERHEAT_START = 65.0;
    private static final double CRITICAL_HEAT = 100.0;
    private static final double OVERHEAT_CONTACT_DAMAGE = 1.0;

    public final SimpleEnergyStorage energyStorage = new SimpleEnergyStorage(CAPACITY, MAX_INSERT, MAX_EXTRACT) {
        @Override
        protected void onFinalCommit() {
            markDirty();
        }
    };

    private Mode mode = Mode.IDLE;
    private HeatZone heatZone = HeatZone.NORMAL;
    private double heat = 0.0;
    private double acAmplitude = 0.0;
    private int dcPower = 0;
    private long lastGeneratedFePerTick = 0;
    private double efficiency = 1.0;
    private boolean coolerActive = false;
    private boolean coolingEffective = false;
    private long lastOverheatContactDamageTick = -20L;

    public HybridDynamoBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HYBRID_DYNAMO_BLOCK_ENTITY, pos, state);
    }

    public static void tick(ServerWorld world, BlockPos pos, BlockState state, HybridDynamoBlockEntity be) {
        if (!(state.getBlock() instanceof HybridDynamoBlock)) {
            return;
        }

        be.dcPower = Math.max(0, Math.min(15, world.getReceivedRedstonePower(pos)));
        be.acAmplitude = be.readStrongestAcAmplitude(world, pos);
        be.mode = be.resolveMode();

        be.coolerActive = be.hasValidCooler(world, pos);
        be.coolingEffective = be.coolerActive;

        be.applyHeatDelta();
        be.heatZone = be.resolveHeatZone();
        be.efficiency = be.computeEfficiency();

        if (be.heatZone == HeatZone.CRITICAL) {
            be.emitThermalWarningParticles(world, pos, true);
            be.triggerCriticalFailure(world, pos, state);
            return;
        }

        if (be.heatZone == HeatZone.OVERHEATING && !be.coolingEffective) {
            be.emitThermalWarningParticles(world, pos, false);
        }

        if (be.coolerActive) {
            be.emitCoolerParticles(world, pos);
        }

        be.lastGeneratedFePerTick = be.generateAndStoreEnergy();
        be.pushEnergyToNeighbors(world, pos);

        if (be.heatZone == HeatZone.OVERHEATING || be.heatZone == HeatZone.CRITICAL) {
            be.damageEntitiesStandingOnBlock(world, pos);
        }

        be.markDirty();
    }

    private Mode resolveMode() {
        boolean hasDc = dcPower > 0;
        boolean hasAc = acAmplitude > 0.001;
        if (hasDc && hasAc) {
            return Mode.HYBRID;
        }
        if (hasDc) {
            return Mode.DC_ONLY;
        }
        if (hasAc) {
            return Mode.AC_ONLY;
        }
        return Mode.IDLE;
    }

    private double readStrongestAcAmplitude(ServerWorld world, BlockPos pos) {
        double best = 0.0;
        ACNetworkManager manager = ACNetworkManager.getInstance(world);
        for (Direction direction : Direction.values()) {
            ACNode node = manager.getNode(pos.offset(direction));
            if (node != null) {
                best = Math.max(best, node.getSignal().getAmplitude());
            }
        }
        return Math.min(1.0, best);
    }

    private void applyHeatDelta() {
        double heatGain = switch (mode) {
            case DC_ONLY -> HEAT_GAIN_DC_ONLY;
            case AC_ONLY -> HEAT_GAIN_AC_ONLY;
            case HYBRID -> HEAT_GAIN_HYBRID;
            case IDLE -> 0.0;
        };

        double cooling = PASSIVE_COOLING + (coolerActive ? COOLER_BONUS : 0.0);
        heat = Math.max(0.0, heat + heatGain - cooling);
    }

    private HeatZone resolveHeatZone() {
        if (heat >= CRITICAL_HEAT) {
            return HeatZone.CRITICAL;
        }
        if (heat >= OVERHEAT_START) {
            return HeatZone.OVERHEATING;
        }
        return HeatZone.NORMAL;
    }

    private double computeEfficiency() {
        if (heatZone == HeatZone.NORMAL) {
            return 1.0;
        }

        if (heatZone == HeatZone.OVERHEATING) {
            double t = (heat - OVERHEAT_START) / Math.max(1.0, (CRITICAL_HEAT - OVERHEAT_START));
            double value = 1.0 - (0.7 * t);
            return Math.max(0.30, value);
        }

        return 0.0;
    }

    private long generateAndStoreEnergy() {
        double dcFe = (dcPower / 15.0) * MAX_DC_FE_PER_TICK;
        double acFe = acAmplitude * MAX_AC_FE_PER_TICK;
        double baseFe = dcFe + acFe;
        long toInsert = Math.max(0L, Math.round(baseFe * efficiency));

        if (toInsert <= 0) {
            return 0;
        }

        try (Transaction tx = Transaction.openOuter()) {
            long inserted = energyStorage.insert(toInsert, tx);
            tx.commit();
            return inserted;
        }
    }

    private void pushEnergyToNeighbors(ServerWorld world, BlockPos pos) {
        if (energyStorage.amount <= 0) {
            return;
        }

        for (Direction direction : Direction.values()) {
            if (energyStorage.amount <= 0) {
                break;
            }

            BlockPos targetPos = pos.offset(direction);
            EnergyStorage target = EnergyStorage.SIDED.find(world, targetPos, direction.getOpposite());
            if (target == null) {
                continue;
            }

            long maxMove = Math.min(MAX_EXTRACT, energyStorage.amount);
            if (maxMove <= 0) {
                continue;
            }

            try (Transaction tx = Transaction.openOuter()) {
                long extracted = energyStorage.extract(maxMove, tx);
                if (extracted <= 0) {
                    continue;
                }
                long inserted = target.insert(extracted, tx);
                if (inserted > 0) {
                    tx.commit();
                }
            }
        }
    }

    private boolean hasValidCooler(ServerWorld world, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos adjacent = pos.offset(direction);
            BlockState adjacentState = world.getBlockState(adjacent);
            if (!(adjacentState.getBlock() instanceof CoolerBlock)) {
                continue;
            }

            BlockPos belowCooler = adjacent.down();
            BlockState belowState = world.getBlockState(belowCooler);
            FluidState fluidState = world.getFluidState(belowCooler);
            if (belowState.isOf(Blocks.WATER) && fluidState.getFluid() == Fluids.WATER && fluidState.isStill()) {
                return true;
            }
        }
        return false;
    }

    private void emitCoolerParticles(ServerWorld world, BlockPos dynamoPos) {
        if (world.getTime() % 4 != 0) {
            return;
        }

        for (Direction direction : Direction.values()) {
            BlockPos adjacent = dynamoPos.offset(direction);
            if (!(world.getBlockState(adjacent).getBlock() instanceof CoolerBlock)) {
                continue;
            }

            BlockPos belowCooler = adjacent.down();
            FluidState fluidState = world.getFluidState(belowCooler);
            if (fluidState.getFluid() == Fluids.WATER && fluidState.isStill()) {
                double x = adjacent.getX() + 0.5;
                double y = adjacent.getY() + 1.02;
                double z = adjacent.getZ() + 0.5;
                world.spawnParticles(ParticleTypes.FALLING_WATER, x, y, z, 3, 0.22, 0.05, 0.22, 0.01);
                world.spawnParticles(ParticleTypes.SPLASH, x, y, z, 1, 0.16, 0.02, 0.16, 0.01);
            }
        }
    }

    private void emitThermalWarningParticles(ServerWorld world, BlockPos pos, boolean criticalRate) {
        long cadence = criticalRate ? 2 : 4;
        if (world.getTime() % cadence != 0) {
            return;
        }

        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.02;
        double z = pos.getZ() + 0.5;
        int count = criticalRate ? 3 : 2;
        world.spawnParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, x, y, z, count, 0.18, 0.05, 0.18, 0.003);
    }

    private void triggerCriticalFailure(ServerWorld world, BlockPos pos, BlockState oldState) {
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0.1, 0.1, 0.1, 0.0);
        world.playSound(null, pos, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 1.0f, 0.9f);

        Box damageBox = new Box(pos).expand(3.0);
        world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class, damageBox, entity -> true)
            .forEach(entity -> entity.damage(world.getDamageSources().explosion(null, null), 8.0f));

        energyStorage.amount = 0;
        heat = 0.0;
        lastGeneratedFePerTick = 0;
        mode = Mode.IDLE;
        heatZone = HeatZone.NORMAL;
        efficiency = 1.0;
        coolerActive = false;
        coolingEffective = false;

        Block replacement = ModBlocks.DAMAGED_DYNAMO_BLOCK;
        world.setBlockState(pos, replacement.getDefaultState(), Block.NOTIFY_ALL);
        markDirty();
    }

    private void damageEntitiesStandingOnBlock(ServerWorld world, BlockPos pos) {
        if (world.getTime() - lastOverheatContactDamageTick < 20) {
            return;
        }

        BlockState state = world.getBlockState(pos);
        if (!state.isOf(ModBlocks.HYBRID_DYNAMO_BLOCK) && !(state.getBlock() instanceof DamagedDynamoBlock)) {
            return;
        }

        if (state.contains(Properties.LIT) && !state.get(Properties.LIT)) {
            return;
        }

        Box contactBox = new Box(pos).stretch(0.0, 0.2, 0.0);
        boolean didDamage = world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class, contactBox, entity -> true)
            .stream()
            .anyMatch(entity -> entity.damage(world.getDamageSources().hotFloor(), (float) OVERHEAT_CONTACT_DAMAGE));
        if (didDamage) {
            lastOverheatContactDamageTick = world.getTime();
        }
    }

    public Mode getMode() {
        return mode;
    }

    public HeatZone getHeatZone() {
        return heatZone;
    }

    public double getHeat() {
        return heat;
    }

    public int getDcPower() {
        return dcPower;
    }

    public double getAcAmplitude() {
        return acAmplitude;
    }

    public long getStoredEnergy() {
        return energyStorage.amount;
    }

    public long getCapacity() {
        return CAPACITY;
    }

    public long getLastGeneratedFePerTick() {
        return lastGeneratedFePerTick;
    }

    public double getEfficiency() {
        return efficiency;
    }

    public boolean isCoolerActive() {
        return coolerActive;
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        nbt.putString("mode", mode.name());
        nbt.putString("heatZone", heatZone.name());
        nbt.putDouble("heat", heat);
        nbt.putDouble("acAmplitude", acAmplitude);
        nbt.putInt("dcPower", dcPower);
        nbt.putLong("storedFe", energyStorage.amount);
        nbt.putLong("lastGeneratedFe", lastGeneratedFePerTick);
        nbt.putDouble("efficiency", efficiency);
        nbt.putBoolean("coolerActive", coolerActive);
        nbt.putBoolean("coolingEffective", coolingEffective);
        nbt.putLong("lastOverheatContactDamageTick", lastOverheatContactDamageTick);
    }

    @Override
    public void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        if (nbt.contains("mode")) {
            mode = Mode.valueOf(nbt.getString("mode"));
        }
        if (nbt.contains("heatZone")) {
            heatZone = HeatZone.valueOf(nbt.getString("heatZone"));
        }
        heat = nbt.getDouble("heat");
        acAmplitude = nbt.getDouble("acAmplitude");
        dcPower = nbt.getInt("dcPower");
        energyStorage.amount = Math.max(0L, Math.min(CAPACITY, nbt.getLong("storedFe")));
        lastGeneratedFePerTick = nbt.getLong("lastGeneratedFe");
        efficiency = nbt.getDouble("efficiency");
        coolerActive = nbt.getBoolean("coolerActive");
        coolingEffective = nbt.getBoolean("coolingEffective");
        lastOverheatContactDamageTick = nbt.getLong("lastOverheatContactDamageTick");
    }
}
