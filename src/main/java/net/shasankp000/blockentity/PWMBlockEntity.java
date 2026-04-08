package net.shasankp000.blockentity;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.shasankp000.registry.ModBlockEntities;
import net.shasankp000.util.ACConstants;

public class PWMBlockEntity extends BlockEntity {
    private int inputPower;
    private double dutyCycle;

    public PWMBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PWM_BLOCK_ENTITY, pos, state);
        this.inputPower = 0;
        this.dutyCycle = 0.0;
    }

    public void setInputPower(int inputPower) {
        this.inputPower = Math.max(0, Math.min(15, inputPower));
        this.dutyCycle = this.inputPower / 15.0;
        markDirty();
    }

    public int getInputPower() {
        return inputPower;
    }

    public double getDutyCycle() {
        return dutyCycle;
    }

    @Override
    protected void writeNbt(NbtCompound nbt) {
        super.writeNbt(nbt);
        nbt.putInt(ACConstants.NBT_INPUT_POWER, inputPower);
        nbt.putDouble(ACConstants.NBT_DUTY_CYCLE, dutyCycle);
    }

    @Override
    public void readNbt(NbtCompound nbt) {
        super.readNbt(nbt);
        inputPower = nbt.getInt(ACConstants.NBT_INPUT_POWER);
        dutyCycle = nbt.getDouble(ACConstants.NBT_DUTY_CYCLE);
    }
}
