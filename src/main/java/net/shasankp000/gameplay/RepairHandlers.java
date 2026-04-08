package net.shasankp000.gameplay;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.AnvilBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.shasankp000.registry.ModBlocks;
import net.shasankp000.registry.ModItems;

public final class RepairHandlers {
    private RepairHandlers() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (world.isClient()) {
                return ActionResult.PASS;
            }

            if (!(world.getBlockState(hitResult.getBlockPos()).getBlock() instanceof AnvilBlock)) {
                return ActionResult.PASS;
            }

            if (hand != Hand.MAIN_HAND) {
                return ActionResult.PASS;
            }

            ItemStack held = player.getMainHandStack();
            if (!held.isOf(ModItems.DAMAGED_DYNAMO)) {
                return ActionResult.PASS;
            }

            if (!consumeGoldIngot(player)) {
                player.sendMessage(Text.literal("Need 1 gold ingot for repair step."), true);
                return ActionResult.SUCCESS;
            }

            held.setDamage(Math.max(0, held.getDamage() - 1));
            int repairedSteps = held.getMaxDamage() - held.getDamage();
            if (held.getDamage() <= 0) {
                ItemStack repaired = new ItemStack(ModBlocks.HYBRID_DYNAMO_BLOCK, held.getCount());
                player.setStackInHand(hand, repaired);
                player.sendMessage(Text.literal("Damaged dynamo fully restored."), true);
                return ActionResult.SUCCESS;
            }

            player.sendMessage(Text.literal("Dynamo repair progress: " + repairedSteps + "/5"), true);
            return ActionResult.SUCCESS;
        });
    }

    private static boolean consumeGoldIngot(PlayerEntity player) {
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (!stack.isOf(Items.GOLD_INGOT)) {
                continue;
            }

            stack.decrement(1);
            return true;
        }
        return false;
    }
}
