package net.shasankp000.blocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.shasankp000.config.ACConfig;
import net.shasankp000.core.ACNetworkManager;
import net.shasankp000.blocks.InverterBlock;
import net.shasankp000.blocks.OscillatorBlock;

public class ACWireBlock extends Block {
    public static final MapCodec<ACWireBlock> CODEC = createCodec(ACWireBlock::new);
    public static final IntProperty POWER = Properties.POWER;
    public static final BooleanProperty LIT = BooleanProperty.of("lit");
    public static final BooleanProperty NORTH = BooleanProperty.of("north");
    public static final BooleanProperty EAST = BooleanProperty.of("east");
    public static final BooleanProperty SOUTH = BooleanProperty.of("south");
    public static final BooleanProperty WEST = BooleanProperty.of("west");
    public static final BooleanProperty UP = BooleanProperty.of("up");
    public static final BooleanProperty DOWN = BooleanProperty.of("down");
    public static final BooleanProperty STACK_ISOLATED = BooleanProperty.of("stack_isolated");
    public static final BooleanProperty VERTICAL = BooleanProperty.of("vertical");

    private static final VoxelShape DOT_SHAPE = Block.createCuboidShape(7.0, 0.0, 7.0, 9.0, 2.0, 9.0);
    private static final VoxelShape NORTH_SHAPE = Block.createCuboidShape(7.0, 0.0, 0.0, 9.0, 2.0, 8.0);
    private static final VoxelShape EAST_SHAPE = Block.createCuboidShape(8.0, 0.0, 7.0, 16.0, 2.0, 9.0);
    private static final VoxelShape SOUTH_SHAPE = Block.createCuboidShape(7.0, 0.0, 8.0, 9.0, 2.0, 16.0);
    private static final VoxelShape WEST_SHAPE = Block.createCuboidShape(0.0, 0.0, 7.0, 8.0, 2.0, 9.0);
    private static final VoxelShape UP_SHAPE = Block.createCuboidShape(7.0, 2.0, 7.0, 9.0, 16.0, 9.0);
    private static final VoxelShape DOWN_SHAPE = Block.createCuboidShape(7.0, 0.0, 7.0, 9.0, 2.0, 9.0);

    public ACWireBlock(Settings settings) {
        super(ACConfig.getDefault().acWireCollision ? settings.nonOpaque() : settings.nonOpaque().noCollision());
        setDefaultState(getStateManager().getDefaultState()
            .with(POWER, 0)
            .with(LIT, false)
            .with(NORTH, false)
            .with(EAST, false)
            .with(SOUTH, false)
            .with(WEST, false)
            .with(UP, false)
            .with(DOWN, false)
            .with(STACK_ISOLATED, false)
            .with(VERTICAL, false));
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(POWER, LIT, NORTH, EAST, SOUTH, WEST, UP, DOWN, STACK_ISOLATED, VERTICAL);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        BlockPos pos = ctx.getBlockPos();
        PlayerEntity player = ctx.getPlayer();
        boolean sneaking = player != null && player.isSneaking();
        boolean hasWireAbove = ctx.getWorld().getBlockState(pos.up()).getBlock() instanceof ACWireBlock;
        boolean hasWireBelow = ctx.getWorld().getBlockState(pos.down()).getBlock() instanceof ACWireBlock;
        boolean stackIsolated = sneaking && (hasWireAbove || hasWireBelow);
        boolean vertical = !stackIsolated && (hasWireAbove || hasWireBelow);
        return getDefaultState().with(STACK_ISOLATED, stackIsolated).with(VERTICAL, vertical);
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        boolean north = state.get(NORTH);
        boolean east = state.get(EAST);
        boolean south = state.get(SOUTH);
        boolean west = state.get(WEST);
        boolean up = state.get(UP);
        boolean down = state.get(DOWN);

        if (!north && !east && !south && !west && !up && !down) {
            return DOT_SHAPE;
        }

        VoxelShape shape = DOT_SHAPE;
        if (north) {
            shape = VoxelShapes.union(shape, NORTH_SHAPE);
        }
        if (east) {
            shape = VoxelShapes.union(shape, EAST_SHAPE);
        }
        if (south) {
            shape = VoxelShapes.union(shape, SOUTH_SHAPE);
        }
        if (west) {
            shape = VoxelShapes.union(shape, WEST_SHAPE);
        }
        if (up) {
            shape = VoxelShapes.union(shape, UP_SHAPE);
        }
        if (down) {
            shape = VoxelShapes.union(shape, DOWN_SHAPE);
        }

        return shape;
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack itemStack) {
        super.onPlaced(world, pos, state, placer, itemStack);
        if (!world.isClient() && world instanceof ServerWorld serverWorld) {
            ACNetworkManager manager = ACNetworkManager.getInstance(serverWorld);
            manager.rebuildConnectedFromPosition(serverWorld, pos);

            // Ensure immediate link/merge when stacking wires above or below.
            for (net.minecraft.util.math.Direction direction : net.minecraft.util.math.Direction.values()) {
                BlockPos neighbor = pos.offset(direction);
                BlockState neighborState = serverWorld.getBlockState(neighbor);
                if (neighborState.getBlock() instanceof ACWireBlock
                    || neighborState.getBlock() instanceof InverterBlock
                    || neighborState.getBlock() instanceof OscillatorBlock) {
                    manager.rebuildConnectedFromPosition(serverWorld, neighbor);
                }
            }
        }
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && !world.isClient() && world instanceof ServerWorld serverWorld) {
            ACNetworkManager manager = ACNetworkManager.getInstance(serverWorld);
            manager.removeNode(pos);
            for (net.minecraft.util.math.Direction direction : net.minecraft.util.math.Direction.values()) {
                BlockPos neighbor = pos.offset(direction);
                if (serverWorld.getBlockState(neighbor).getBlock() instanceof ACWireBlock) {
                    manager.rebuildConnectedFromPosition(serverWorld, neighbor);
                }
            }
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
