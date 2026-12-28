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
import lol.sylvie.sswaystones.util.WaystonePermission;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

/** Two blocks high: the lower half is the waystone, the upper one only carries the engraving. */
public class WaystoneBlock extends BaseEntityBlock implements PolymerBlock {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    // Towards the player who placed it: this is where travellers arrive
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final WaystoneStyle style;
    private final BlockState foot;
    private final BlockState centre;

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

    // What the players see, whose client does not know the waystones
    private BlockState getVisibleState(BlockState state) {
        return isUpper(state) ? centre : foot;
    }

    @Override
    public BlockState getPolymerBlockState(BlockState state, PacketContext packetContext) {
        return this.getVisibleState(state);
    }

    // The same as what players see, or they would be pushed around
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.getVisibleState(state).getShape(level, pos, context);
    }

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
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player) {
            growUpperHalf(level, pos, state);
            WaystoneStorage.getServerState(player).createWaystone(pos, level, player);
        }
    }

    // Only operators may break the waystones of the server
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        ServerLevel world = (ServerLevel) level;
        WaystoneRecord record = WaystoneStorage.getServerState(world.getServer())
                .getWaystone(HashUtil.getHash(getLowerPos(pos, state), world.dimension()));
        boolean isProtected = record != null && record.getAccessSettings().isServerOwned()
                && !WaystonePermission.CREATE_SERVER.isGrantedTo(player);
        return isProtected ? 0 : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos clicked, Player player,
            BlockHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer))
            return super.useWithoutItem(state, level, clicked, player, hit);
        open(serverPlayer, getLowerPos(clicked, state));
        return InteractionResult.SUCCESS;
    }

    /** Shows the menu to a player who touched the waystone, and makes them remember it. */
    public static void open(ServerPlayer player, BlockPos lower) {
        WaystoneStorage storage = WaystoneStorage.getServerState(player);
        // Known from now on, even when refused below: owners can invite them
        PlayerData data = WaystoneStorage.getPlayerState(player);
        String hash = HashUtil.getHash(lower, player.level().dimension());
        WaystoneRecord record = storage.getWaystone(hash);

        // Those of the villages belong to the first player who touches them
        boolean isNew = record == null;
        if (isNew) {
            record = storage.createWaystone(lower, player.level(), player);
            if (record == null)
                return;
        }

        if (!record.canPlayerOpen(player)) {
            player.sendOverlayMessage(
                    Component.translatable("error.sswaystones.private_waystone").withStyle(ChatFormatting.RED));
            return;
        }

        if (data.discover(hash) || isNew) {
            Component name = Component.literal(record.getWaystoneName()).withStyle(ChatFormatting.BOLD,
                    ChatFormatting.GOLD);
            player.sendSystemMessage(Component.translatable("message.sswaystones.discovered", name)
                    .withStyle(ChatFormatting.DARK_PURPLE));
        }
        ViewerUtil.openGui(player, record);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isUpper(state) ? null : new WaystoneBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level instanceof ServerLevel world
                ? createTickerHelper(type, ModBlocks.WAYSTONE_BLOCK_ENTITY,
                        (tickedLevel, pos, tickedState, waystone) -> waystone.tick(world))
                : null;
    }
}
