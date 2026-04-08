package net.shasankp000.blockentity;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.shasankp000.registry.ModBlockEntities;
import net.shasankp000.util.ACConstants;

public class RectifierBlockEntity extends BlockEntity {
    private double inputAmplitude;
    private double inputFrequency;
    private double inputPhase;
    private double inputValue;
    private int outputPower;
    private double filteredDc;
    private int holdTicks;

    public RectifierBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RECTIFIER_BLOCK_ENTITY, pos, state);
    }

    public void updateInput(double amplitude, double frequency, double phase, double value, int power) {
        this.inputAmplitude = amplitude;
        this.inputFrequency = frequency;
        this.inputPhase = phase;
        this.inputValue = value;
        this.outputPower = power;
        markDirty();
    }

    public double getFilteredDc() {
        return filteredDc;
    }

    public void setFilteredDc(double filteredDc) {
        this.filteredDc = Math.max(0.0, Math.min(1.0, filteredDc));
        markDirty();
    }

    public int getHoldTicks() {
        return holdTicks;
    }

    public void setHoldTicks(int holdTicks) {
        this.holdTicks = Math.max(0, holdTicks);
        markDirty();
    }

    public double getInputAmplitude() {
        return inputAmplitude;
    }

    public double getInputFrequency() {
        return inputFrequency;
    }

    public double getInputPhase() {
        return inputPhase;
    }

    public double getInputValue() {
        return inputValue;
    }

    public int getOutputPower() {
        return outputPower;
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        nbt.putDouble(ACConstants.NBT_AMPLITUDE, inputAmplitude);
        nbt.putDouble(ACConstants.NBT_FREQUENCY, inputFrequency);
        nbt.putDouble(ACConstants.NBT_PHASE, inputPhase);
        nbt.putDouble("inputValue", inputValue);
        nbt.putInt(ACConstants.NBT_OUTPUT_POWER, outputPower);
        nbt.putDouble("filteredDc", filteredDc);
        nbt.putInt("holdTicks", holdTicks);
    }

    @Override
    public void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        inputAmplitude = nbt.getDouble(ACConstants.NBT_AMPLITUDE);
        inputFrequency = nbt.getDouble(ACConstants.NBT_FREQUENCY);
        inputPhase = nbt.getDouble(ACConstants.NBT_PHASE);
        inputValue = nbt.getDouble("inputValue");
        outputPower = nbt.getInt(ACConstants.NBT_OUTPUT_POWER);
        filteredDc = nbt.getDouble("filteredDc");
        holdTicks = nbt.getInt("holdTicks");
    }
}
