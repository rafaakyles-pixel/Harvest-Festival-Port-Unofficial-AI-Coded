package harvestfestival.npcs;

import com.mojang.logging.LogUtils;
import harvestfestival.calendar.DailyWeather;
import harvestfestival.calendar.Weather;
import harvestfestival.player.PlayerGold;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/** Persistent base NPC entity backed by datapack NpcDefinition entries. */
public class HfNpcEntity extends PathfinderMob {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String DEFAULT_NPC_ID = "harvestfestival:jamie";
    private static final Identifier GODDESS_ID = Identifier.parse("harvestfestival:goddess");

    private static final EntityDataAccessor<String> DATA_NPC_ID =
            SynchedEntityData.defineId(HfNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_TEXTURE =
            SynchedEntityData.defineId(HfNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_SLIM =
            SynchedEntityData.defineId(HfNpcEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_HEIGHT =
            SynchedEntityData.defineId(HfNpcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_OFFSET =
            SynchedEntityData.defineId(HfNpcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_IS_CHILD =
            SynchedEntityData.defineId(HfNpcEntity.class, EntityDataSerializers.BOOLEAN);

    public HfNpcEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_NPC_ID, DEFAULT_NPC_ID);
        builder.define(DATA_TEXTURE, "harvestfestival:textures/entity/jamie.png");
        builder.define(DATA_SLIM, false);
        builder.define(DATA_HEIGHT, 1.0F);
        builder.define(DATA_OFFSET, 0.0F);
        builder.define(DATA_IS_CHILD, false);
    }

    public void setNpcId(String rawId) {
        String value = (rawId == null || rawId.isBlank()) ? DEFAULT_NPC_ID : rawId;
        this.entityData.set(DATA_NPC_ID, value);
        Identifier parsed = Identifier.tryParse(value);
        if (parsed == null) {
            LOGGER.warn("Invalid NPC identifier '{}'; keeping raw ID without substituting another NPC.", value);
            return;
        }
        NpcRegistry.INSTANCE.get(parsed).ifPresentOrElse(this::applyDefinition, () -> {
            if (!level().isClientSide()) {
                LOGGER.warn("Unknown NPC definition '{}'; entity will use fallback visuals.", parsed);
            }
        });
    }

    private void applyDefinition(NpcDefinition def) {
        this.entityData.set(DATA_TEXTURE, def.texture().toString());
        this.entityData.set(DATA_SLIM, def.slim());
        this.entityData.set(DATA_HEIGHT, def.height());
        this.entityData.set(DATA_OFFSET, def.offset());
        this.entityData.set(DATA_IS_CHILD, def.age() == NpcDefinition.Age.CHILD);
    }

    public String getNpcIdString() {
        return this.entityData.get(DATA_NPC_ID);
    }

    public Identifier getNpcId() {
        Identifier id = Identifier.tryParse(getNpcIdString());
        return id != null ? id : Identifier.parse(DEFAULT_NPC_ID);
    }

    public Identifier getTextureLocation() {
        Identifier tex = Identifier.tryParse(this.entityData.get(DATA_TEXTURE));
        return tex != null ? tex : Identifier.parse("harvestfestival:textures/entity/jamie.png");
    }

    public boolean isSlimSkin() {
        return this.entityData.get(DATA_SLIM);
    }

    public float getNpcHeightScale() {
        return this.entityData.get(DATA_HEIGHT);
    }

    public float getNpcRenderOffset() {
        return this.entityData.get(DATA_OFFSET);
    }

    @Override
    public boolean isBaby() {
        return this.entityData.get(DATA_IS_CHILD);
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public Component getName() {
        Identifier id = Identifier.tryParse(getNpcIdString());
        if (id != null) {
            return Component.translatable(id.getNamespace() + ".npc." + id.getPath() + ".name");
        }
        return super.getName();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("NpcId", getNpcIdString());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.getString("NpcId").ifPresent(this::setNpcId);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !isAlive()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            Identifier id = Identifier.tryParse(getNpcIdString());
            if (id == null) {
                return InteractionResult.FAIL;
            }
            var defOpt = NpcRegistry.INSTANCE.get(id);
            if (defOpt.isEmpty()) {
                return InteractionResult.FAIL;
            }
            NpcDefinition def = defOpt.get();
            String greetingKey = NpcRegistry.selectGreeting(def, getRandom())
                    .orElse("harvestfestival.npc.error");
            boolean isGoddess = GODDESS_ID.equals(id);
            String weatherKey = "";
            if (isGoddess && serverPlayer.level().getServer() != null) {
                Weather tomorrow = DailyWeather.get(serverPlayer.level().getServer()).forecast().get(1);
                weatherKey = NpcRegistry.selectWeatherDialogue(def, tomorrow, getRandom()).orElse("");
            }
            long gold = PlayerGold.get(serverPlayer);
            PacketDistributor.sendToPlayer(serverPlayer, new OpenNpcChatPayload(
                    id.toString(),
                    def.nameKey(),
                    def.texture().toString(),
                    greetingKey,
                    gold,
                    serverPlayer.getName().getString(),
                    isGoddess && !weatherKey.isEmpty(),
                    weatherKey
            ));
        }
        return InteractionResult.SUCCESS;
    }
}
