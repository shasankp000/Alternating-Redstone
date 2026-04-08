package net.shasankp000.blockentity;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.shasankp000.registry.ModBlockEntities;
import net.shasankp000.util.ACConstants;

public class OscillatorBlockEntity extends BlockEntity {
    public enum ModulationTier {
        LOW(0.25),
        BASE(0.50),
        FAST(0.75),
        TURBO(1.00);

        private final double multiplier;

        ModulationTier(double multiplier) {
            this.multiplier = multiplier;
        }

        public double getMultiplier() {
            return multiplier;
        }

        public ModulationTier next() {
            ModulationTier[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    private double amplitude;
    private double frequency;
    private double phase;
    private int inputPower;
    private ModulationTier modulationTier;

    public OscillatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.OSCILLATOR_BLOCK_ENTITY, pos, state);
        this.amplitude = 1.0;
        this.frequency = ACConstants.DEFAULT_FREQUENCY;
        this.phase = 0.0;
        this.inputPower = 0;
        this.modulationTier = ModulationTier.BASE;
    }

    public double getAmplitude() {
        return amplitude;
    }

    public void setAmplitude(double amplitude) {
        this.amplitude = Math.max(0.0, Math.min(1.0, amplitude));
        markDirty();
    }

    public double getFrequency() {
        return frequency;
    }

    public void setFrequency(double frequency) {
        this.frequency = Math.max(ACConstants.MIN_FREQUENCY, Math.min(ACConstants.MAX_FREQUENCY, frequency));
        markDirty();
    }

    public double getPhase() {
        return phase;
    }

    public int getInputPower() {
        return inputPower;
    }

    public ModulationTier getModulationTier() {
        return modulationTier;
    }

    public void cycleModulationTier() {
        modulationTier = modulationTier.next();
        markDirty();
    }

    public double getEffectiveMultiplier() {
        return modulationTier.getMultiplier();
    }

    public String getVisualMode() {
        if (amplitude <= 0.0) {
            return "off";
        }
        if (amplitude <= 0.3) {
            return "slow";
        }
        if (amplitude <= 0.6) {
            return "base";
        }
        if (amplitude <= 0.9) {
            return "fast";
        }
        return "turbo";
    }

    public void updateFromDcInput(int dcPower) {
        inputPower = Math.max(0, Math.min(15, dcPower));

        if (inputPower > 0) {
            amplitude = (inputPower / 15.0) * modulationTier.getMultiplier();
        } else {
            amplitude *= ACConstants.DAMPING_FACTOR;
            if (amplitude < 0.001) {
                amplitude = 0.0;
            }
        }

        // Couple frequency to amplitude so lower-power modes oscillate slower.
        // This keeps modulation behavior coherent across animation + signal physics.
        if (amplitude > 0.0) {
            frequency = ACConstants.MIN_FREQUENCY
                + amplitude * (ACConstants.MAX_FREQUENCY - ACConstants.MIN_FREQUENCY);
        } else {
            frequency = ACConstants.MIN_FREQUENCY;
        }

        markDirty();
    }

    public void advancePhase() {
        if (amplitude <= 0.0) {
            return;
        }
        phase += 2.0 * Math.PI * frequency * ACConstants.SECONDS_PER_TICK;
        phase %= ACConstants.TWO_PI;
        markDirty();
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        nbt.putDouble(ACConstants.NBT_AMPLITUDE, amplitude);
        nbt.putDouble(ACConstants.NBT_FREQUENCY, frequency);
        nbt.putDouble(ACConstants.NBT_PHASE, phase);
        nbt.putInt(ACConstants.NBT_INPUT_POWER, inputPower);
        nbt.putString("modulationTier", modulationTier.name());
    }

    @Override
    public void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        amplitude = nbt.getDouble(ACConstants.NBT_AMPLITUDE);
        frequency = nbt.getDouble(ACConstants.NBT_FREQUENCY);
        phase = nbt.getDouble(ACConstants.NBT_PHASE);
        inputPower = nbt.getInt(ACConstants.NBT_INPUT_POWER);
        if (nbt.contains("modulationTier")) {
            try {
                modulationTier = ModulationTier.valueOf(nbt.getString("modulationTier"));
            } catch (IllegalArgumentException ex) {
                modulationTier = ModulationTier.BASE;
            }
        } else {
            modulationTier = ModulationTier.BASE;
        }
    }
}
