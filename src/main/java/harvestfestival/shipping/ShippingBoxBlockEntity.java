package harvestfestival.shipping;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Block entity backing {@link ShippingBoxBlock}, storing its optional owner UUID for drop fallback and hoppers. */
public final class ShippingBoxBlockEntity extends BlockEntity {
    public static final String OWNER_KEY = "owner";

    private @Nullable UUID owner;
    private final ShippingItemHandler itemHandler = createItemHandler(this::resolveOnlineOwner);

    public ShippingBoxBlockEntity(BlockPos pos, BlockState state) {
        super(ShippingContent.SHIPPING_BOX_ENTITY.get(), pos, state);
    }

    ShippingItemHandler createItemHandler(java.util.function.Supplier<@Nullable IAttachmentHolder> ownerResolver) {
        return new ShippingItemHandler(ownerResolver, stack -> ShippingValueService.get().getSellValue(stack));
    }

    public @Nullable UUID owner() {
        return owner;
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        setChanged();
    }

    public ResourceHandler<ItemResource> itemHandler() {
        return itemHandler;
    }

    private @Nullable IAttachmentHolder resolveOnlineOwner() {
        if (owner == null || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        return serverLevel.getServer().getPlayerList().getPlayer(owner);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable(OWNER_KEY, UUIDUtil.CODEC, owner);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        owner = input.read(OWNER_KEY, UUIDUtil.CODEC).orElse(null);
    }
}
