package net.shasankp000.blockentity;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.shasankp000.registry.ModBlockEntities;
import net.shasankp000.util.ACConstants;

public class InverterBlockEntity extends BlockEntity {
    private int inputPower;
    private double frequency;
    private double phase;
    private double flickerPhase;

    public InverterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INVERTER_BLOCK_ENTITY, pos, state);
        this.inputPower = 0;
        this.frequency = ACConstants.DEFAULT_FREQUENCY;
        this.phase = 0.0;
        this.flickerPhase = 0.0;
    }

    public void setInputPower(int inputPower) {
        this.inputPower = Math.max(0, Math.min(15, inputPower));
        markDirty();
    }

    public int getInputPower() {
        return inputPower;
    }

    public double getAmplitude() {
        double base = inputPower / 15.0;
        if (base <= 0.0) {
            return 0.0;
        }

        // Inverter quality is intentionally noisy/unstable compared to Oscillator.
        // This introduces uneven AC amplitude flicker so oscillator remains an upgrade.
        double wave1 = Math.sin(flickerPhase);
        double wave2 = Math.sin(flickerPhase * 2.11 + 1.7);
        double wave3 = Math.sin(flickerPhase * 0.47 + 0.4);
        double combined = (wave1 * 0.50) + (wave2 * 0.30) + (wave3 * 0.20);

        // Convert to a modulation factor in [0.45, 1.00].
        // This is intentionally more unstable than before, but still bounded
        // so rectified DC output is usable and not pure noise.
        double factor = 0.72 + 0.28 * combined;
        if (factor < 0.45) {
            factor = 0.45;
        }
        if (factor > 1.00) {
            factor = 1.00;
        }

        double flickered = base * factor;
        return Math.max(0.0, Math.min(1.0, flickered));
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

    public void advancePhase() {
        phase += 2.0 * Math.PI * frequency * ACConstants.SECONDS_PER_TICK;
        phase %= ACConstants.TWO_PI;

        // Separate phasor used to drive jitter amplitude profile.
        // Slightly non-integer speed to avoid obvious periodic repetition.
        flickerPhase += 0.53;
        flickerPhase %= ACConstants.TWO_PI;

        markDirty();
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        nbt.putInt(ACConstants.NBT_INPUT_POWER, inputPower);
        nbt.putDouble(ACConstants.NBT_FREQUENCY, frequency);
        nbt.putDouble(ACConstants.NBT_PHASE, phase);
        nbt.putDouble("flickerPhase", flickerPhase);
    }

    @Override
    public void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        inputPower = nbt.getInt(ACConstants.NBT_INPUT_POWER);
        frequency = nbt.getDouble(ACConstants.NBT_FREQUENCY);
        phase = nbt.getDouble(ACConstants.NBT_PHASE);
        flickerPhase = nbt.getDouble("flickerPhase");
    }
}
