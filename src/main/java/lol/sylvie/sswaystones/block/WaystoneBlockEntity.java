/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.block;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.InteractionElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.VirtualElement;
import java.util.Objects;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.util.HashUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class WaystoneBlockEntity extends BlockEntity {
    private static final int CRACKS_TICKS = 10;
    // From the middle of the lower block
    private static final double NAME_HEIGHT = 1.75;

    private final ElementHolder holder = new ElementHolder();
    private final WaystoneModel model;
    private ChunkAttachment attachment;
    private long lastMined = 0;
    private final TextDisplayElement nameTag = new TextDisplayElement();
    private @Nullable String shownName = null;
    private @Nullable String hash = null;

    public WaystoneBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.WAYSTONE_BLOCK_ENTITY, pos, state);
        this.model = new WaystoneModel(((WaystoneBlock) state.getBlock()).getStyle());
        this.model.getParts().forEach(holder::addElement);
        this.model.getCracks().forEach(holder::addElement);
        holder.addElement(createPillarHitbox(pos.immutable()));
        nameTag.setBillboardMode(Display.BillboardConstraints.CENTER);
        nameTag.setOffset(new Vec3(0, NAME_HEIGHT, 0));
    }

    // The foot is only half a block high: clicks on the pillar would go through
    private static InteractionElement createPillarHitbox(BlockPos pos) {
        InteractionElement hitbox = new InteractionElement(new VirtualElement.InteractionHandler() {
            @Override
            public void interact(ServerPlayer player, InteractionHand hand, Vec3 at, boolean usingSecondaryAction) {
                if (hand == InteractionHand.MAIN_HAND && !usingSecondaryAction)
                    WaystoneBlock.open(player, pos);
            }
        });
        hitbox.setSize(0.6875f, 0.5f);
        return hitbox;
    }

    public WaystoneModel getModel() {
        return model;
    }

    /** The name floating above, if any. */
    public @Nullable String getShownName() {
        return shownName;
    }

    // Follows the settings and the name of the waystone
    private void updateNameTag(ServerLevel world) {
        if (hash == null)
            this.hash = HashUtil.getHash(this.getBlockPos(), world.dimension());
        WaystoneRecord record = WaystoneStorage.getServerState(world.getServer()).waystones.get(hash);
        String name = record != null && record.isNameShown() ? record.getWaystoneName() : null;
        if (Objects.equals(name, shownName))
            return;

        if (name == null) {
            holder.removeElement(nameTag);
        } else {
            nameTag.setText(Component.literal(name));
            if (shownName == null)
                holder.addElement(nameTag);
        }
        this.shownName = name;
    }

    public void onMined(int progress) {
        if (level != null)
            this.lastMined = level.getGameTime();
        this.model.setCracks(progress);
    }

    public static void tick(Level world, WaystoneBlockEntity waystoneEntity) {
        if (!(world instanceof ServerLevel serverWorld))
            return;

        BlockPos pos = waystoneEntity.getBlockPos();
        if (waystoneEntity.attachment == null)
            waystoneEntity.attachment = (ChunkAttachment) ChunkAttachment.ofTicking(waystoneEntity.holder, serverWorld,
                    pos);
        if (!world.getBlockState(pos.above()).is(waystoneEntity.getBlockState().getBlock()))
            WaystoneBlock.growUpperHalf(world, pos, waystoneEntity.getBlockState());
        waystoneEntity.updateNameTag(serverWorld);
        if (world.getGameTime() - waystoneEntity.lastMined > CRACKS_TICKS)
            waystoneEntity.model.setCracks(WaystoneModel.NO_CRACKS);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null)
            WaystoneBlock.onRemoved(level, pos);
    }

    public void removeDisplay() {
        if (attachment != null)
            attachment.destroy();
    }
}
