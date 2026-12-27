/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.block;

import eu.pb4.polymer.core.api.block.PolymerBlock;
import lol.sylvie.sswaystones.gui.ViewerUtil;
import lol.sylvie.sswaystones.storage.PlayerData;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.util.HashUtil;
import lol.sylvie.sswaystones.util.WaystonePermissions;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class WaystoneBlock extends BaseEntityBlock implements PolymerBlock {
    private final WaystoneStyle style;
    private final BlockState foot;
    private final BlockState centre;

    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    // Towards the player who placed it: this is where travellers arrive
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public WaystoneBlock(WaystoneStyle style, Properties settings) {
        super(settings);
        this.style = style;
        this.foot = style.getSlab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        this.centre = style.getCentre().defaultBlockState();
        this.registerDefaultState(
                this.defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF, FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return this.rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    private static boolean isUpper(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER;
    }

    // The lower half holds the block entity and is where the waystone is recorded
    public static BlockPos getLowerPos(BlockPos pos, BlockState state) {
        return isUpper(state) ? pos.below() : pos;
    }

    public WaystoneStyle getStyle() {
        return style;
    }

    // Visuals
    @Override
    public BlockState getPolymerBlockState(BlockState state, PacketContext packetContext) {
        return isUpper(state) ? this.centre : this.foot;
    }

    // The same as what players see, or they would be pushed around
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (isUpper(state) ? this.centre : this.foot).getShape(level, pos, context);
    }

    // Should be indestructible by TNT, also lets me ignore some edge cases.
    @Override
    public float getExplosionResistance() {
        return 1200;
    }

    public static WaystoneRecord createWaystone(BlockPos pos, Level world, ServerPlayer player) {
        assert world.getServer() != null;
        WaystoneStorage storage = WaystoneStorage.getServerState(world.getServer());
        return storage.createWaystone(pos, world, player);
    }

    private static WaystoneRecord getWaystone(BlockPos pos, ServerLevel world) {
        WaystoneStorage storage = WaystoneStorage.getServerState(world.getServer());
        return storage.getWaystone(HashUtil.getHash(pos, world.dimension()));
    }

    // Placing & breaking
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        Level level = context.getLevel();
        return level.isInsideBuildHeight(above) && level.getBlockState(above).canBeReplaced(context)
                ? this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                : null;
    }

    // Villages and worlds from before the second half only have the lower one
    public static void growUpperHalf(Level level, BlockPos lower, BlockState state) {
        BlockPos above = lower.above();
        if (level.isInsideBuildHeight(above) && level.getBlockState(above).canBeReplaced())
            level.setBlock(above, state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (isUpper(state) && direction == Direction.DOWN && !neighborState.is(this))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    // Only the lower half drops something, and it takes the upper one with it
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && isUpper(state) && level.getBlockState(pos.below()).is(this))
            level.destroyBlock(pos.below(), !player.preventsBlockDrops(), player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void setPlacedBy(Level world, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
            ItemStack itemStack) {
        super.setPlacedBy(world, pos, state, placer, itemStack);

        if (world.isClientSide() || placer == null)
            return;
        if (!(placer instanceof ServerPlayer player))
            return;
        growUpperHalf(world, pos, state);
        createWaystone(pos, world, player);
    }

    public static void onRemoved(Level world, BlockPos pos) {
        MinecraftServer server = world.getServer();
        assert server != null;

        WaystoneStorage storage = WaystoneStorage.getServerState(server);
        WaystoneRecord record = getWaystone(pos, (ServerLevel) world);

        if (world.getBlockEntity(pos) instanceof WaystoneBlockEntity waystoneBlockEntity) {
            waystoneBlockEntity.removeDisplay();
        }

        if (record != null)
            storage.destroyWaystone(record);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter world, BlockPos pos) {
        WaystoneRecord record = getWaystone(getLowerPos(pos, state), (ServerLevel) world);
        if (record == null || WaystonePermissions.checkOrLevel(player, WaystonePermissions.CREATE_SERVER,
                PermissionLevel.ADMINS)) {
            return super.getDestroyProgress(state, player, world, pos);
        }

        return record.getAccessSettings().isServerOwned() ? 0 : super.getDestroyProgress(state, player, world, pos);
    }

    // Open GUI
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos clicked, Player player,
            BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            open(serverPlayer, getLowerPos(clicked, state));
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, world, clicked, player, hit);
    }

    public static void open(ServerPlayer player, BlockPos pos) {
        Level world = player.level();
        MinecraftServer server = world.getServer();
        WaystoneStorage storage = WaystoneStorage.getServerState(server);
        PlayerData playerData = WaystoneStorage.getPlayerState(player);

        // Make sure we remember it!
        String waystoneHash = HashUtil.getHash(pos, world.dimension());
        WaystoneRecord record = storage.getWaystone(waystoneHash);

        boolean newlyCreated = false;
        if (record == null) {
            WaystoneRecord newWaystone = createWaystone(pos, world, player);
            if (newWaystone == null)
                return;
            record = newWaystone;
            newlyCreated = true;
        }

        if (!record.canPlayerOpen(player)) {
            player.sendOverlayMessage(
                    Component.translatable("error.sswaystones.private_waystone").withStyle(ChatFormatting.RED));
            return;
        }

        if (!playerData.discoveredWaystones.contains(waystoneHash) || newlyCreated) {
            playerData.discoveredWaystones.add(waystoneHash);
            player.sendSystemMessage(Component
                    .translatable("message.sswaystones.discovered",
                            record.getWaystoneText().copy().withStyle(ChatFormatting.BOLD, ChatFormatting.GOLD))
                    .withStyle(ChatFormatting.DARK_PURPLE));
        }

        ViewerUtil.openGui(player, record);
    }

    // Block entity
    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isUpper(state) ? null : new WaystoneBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state,
            BlockEntityType<T> type) {
        if (type.equals(ModBlocks.WAYSTONE_BLOCK_ENTITY)) {
            return (tickerWorld, pos, tickerState, blockEntity) -> WaystoneBlockEntity.tick(tickerWorld,
                    (WaystoneBlockEntity) blockEntity);
        }
        return null;
    }
}
