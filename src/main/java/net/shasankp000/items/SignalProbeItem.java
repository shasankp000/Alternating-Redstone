package net.shasankp000.items;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.shasankp000.blocks.ACWireBlock;
import net.shasankp000.blockentity.HybridDynamoBlockEntity;
import net.shasankp000.blocks.InverterBlock;
import net.shasankp000.blocks.OscillatorBlock;
import net.shasankp000.blockentity.RectifierBlockEntity;
import net.shasankp000.core.ACNetworkManager;
import net.shasankp000.core.ACNode;
import net.shasankp000.core.ACSignal;

public class SignalProbeItem extends Item {
    public SignalProbeItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        PlayerEntity player = context.getPlayer();
        if (player != null && !context.getWorld().isClient()) {
            String blockName = context.getWorld().getBlockState(context.getBlockPos()).getBlock().getName().getString();
            String message = "Signal Probe -> " + blockName;

            if (context.getWorld() instanceof net.minecraft.server.world.ServerWorld serverWorld) {
                ACNetworkManager manager = ACNetworkManager.getInstance(serverWorld);
                var block = context.getWorld().getBlockState(context.getBlockPos()).getBlock();
                if (block instanceof ACWireBlock || block instanceof InverterBlock || block instanceof OscillatorBlock) {
                    manager.rebuildConnectedFromPosition(serverWorld, context.getBlockPos());
                }

                ACNode node = manager.getNode(context.getBlockPos());
                if (node != null) {
                    ACSignal signal = node.getSignal();
                    long gameTime = serverWorld.getTime();
                    int amplitudePct = (int) Math.round(signal.getAmplitude() * 100.0);
                    int phaseDeg = (int) Math.round(Math.toDegrees(signal.getPhase()));
                    int valuePct = (int) Math.round(signal.getValue(gameTime) * 100.0);
                    message = String.format(
                        "AC | Amplitude: %d%% | Frequency: %.2f Hz | Phase: %d deg | Value: %d%%",
                        amplitudePct,
                        signal.getFrequency(),
                        phaseDeg,
                        valuePct
                    );
                } else if (context.getWorld().getBlockEntity(context.getBlockPos()) instanceof RectifierBlockEntity rectifier) {
                    message = String.format(
                        "Rectifier | In A: %.2f | In f: %.2f Hz | In phi: %.2f | DC(avg): %.2f | Out: %d",
                        rectifier.getInputAmplitude(),
                        rectifier.getInputFrequency(),
                        rectifier.getInputPhase(),
                        rectifier.getFilteredDc(),
                        rectifier.getOutputPower()
                    );
                } else if (context.getWorld().getBlockEntity(context.getBlockPos()) instanceof HybridDynamoBlockEntity dynamo) {
                    message = String.format(
                        "Hybrid Dynamo | Mode: %s | FE/t: %d | FE: %d/%d | Heat: %.2f (%s) | Cooling: %s | Eff: %d%%",
                        dynamo.getMode().name(),
                        dynamo.getLastGeneratedFePerTick(),
                        dynamo.getStoredEnergy(),
                        dynamo.getCapacity(),
                        dynamo.getHeat(),
                        dynamo.getHeatZone().name(),
                        dynamo.isCoolerActive() ? "COOLER_ACTIVE" : "PASSIVE",
                        (int) Math.round(dynamo.getEfficiency() * 100.0)
                    );
                }
            }

            player.sendMessage(Text.literal(message).formatted(Formatting.AQUA), true);
        }
        return ActionResult.SUCCESS;
    }
}
