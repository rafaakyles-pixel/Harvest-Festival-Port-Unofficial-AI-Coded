package harvestfestival.npcs;

import com.mojang.logging.LogUtils;
import harvestfestival.calendar.DailyWeather;
import harvestfestival.calendar.Weather;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.player.PlayerBirthday;
import harvestfestival.player.PlayerGold;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.quests.PlayerQuests;
import harvestfestival.quests.QuestActions;
import harvestfestival.quests.QuestEngine;
import harvestfestival.shops.ShopRegistry;
import java.util.function.Predicate;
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
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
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
    private static final float BASE_EYE_HEIGHT = 1.62F;
    static final Identifier GODDESS_ID = Identifier.parse("harvestfestival:goddess");
    private static final Identifier TIBERIUS_ID = Identifier.parse("harvestfestival:tiberius");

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
    private static final EntityDataAccessor<Float> DATA_EYE_HEIGHT =
            SynchedEntityData.defineId(HfNpcEntity.class, EntityDataSerializers.FLOAT);

    public HfNpcEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.getNavigation().setCanOpenDoors(true);
        this.refreshDimensions();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new NpcScheduleGoal(this));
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
        builder.define(DATA_EYE_HEIGHT, -1.0F);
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

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        float heightScale = getNpcHeightScale();
        float width = (isBaby() ? 0.45F : 0.6F) * heightScale;
        float height = (isBaby() ? 1.05F : 1.8F) * heightScale;
        float syncedEye = getNpcEyeHeight();
        float eyeHeight = syncedEye > 0.0F ? syncedEye : defaultEyeHeightFor(isBaby(), heightScale);
        return EntityDimensions.scalable(width, height).withEyeHeight(eyeHeight);
    }

    public static float defaultEyeHeightFor(boolean baby, float heightScale) {
        return (baby ? 0.81F : BASE_EYE_HEIGHT) * heightScale;
    }

    private void applyDefinition(NpcDefinition def) {
        this.entityData.set(DATA_TEXTURE, def.texture().toString());
        this.entityData.set(DATA_SLIM, def.slim());
        this.entityData.set(DATA_HEIGHT, def.height());
        this.entityData.set(DATA_OFFSET, def.offset());
        boolean child = def.age() == NpcDefinition.Age.CHILD;
        this.entityData.set(DATA_IS_CHILD, child);
        float eye = def.eyeHeight().orElseGet(() -> defaultEyeHeightFor(child, def.height()));
        this.entityData.set(DATA_EYE_HEIGHT, eye);
        this.setNoGravity(def.offset() > 0.0F);
        if (def.offset() > 0.0F) {
            this.getNavigation().stop();
        }
        this.refreshDimensions();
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

    public float getNpcEyeHeight() {
        return this.entityData.get(DATA_EYE_HEIGHT);
    }

    @Override
    public boolean isBaby() {
        return this.entityData.get(DATA_IS_CHILD);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_IS_CHILD.equals(key) || DATA_HEIGHT.equals(key) || DATA_OFFSET.equals(key) || DATA_EYE_HEIGHT.equals(key)) {
            this.refreshDimensions();
        }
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
            PlayerRelationships.talkTo(serverPlayer, id);
            Predicate<Identifier> completedQuests = q -> PlayerQuests.isCompleted(serverPlayer, q);
            String greetingKey = NpcRegistry.selectGreeting(def, getRandom(), completedQuests)
                    .orElse("harvestfestival.npc.error");
            sendChatWithContext(serverPlayer, def, id, greetingKey);
        }
        return InteractionResult.SUCCESS;
    }

    public void sendChatWithContext(ServerPlayer serverPlayer, NpcDefinition def, Identifier id, String dialogueKey) {
        Predicate<Identifier> completedQuests = q -> PlayerQuests.isCompleted(serverPlayer, q);
        String infoButtonLabelKey = "";
        String infoDialogueKey = "";
        int infoDialogueNumberArg = -1;
        var server = serverPlayer.level().getServer();
        if (server != null) {
            if (GODDESS_ID.equals(id)) {
                Weather tomorrow = DailyWeather.get(server).forecast().get(1);
                String weatherKey = NpcRegistry.selectWeatherDialogue(def, tomorrow, getRandom()).orElse("");
                if (!weatherKey.isEmpty()) {
                    infoButtonLabelKey = "harvestfestival.npc.tooltip.weather";
                    infoDialogueKey = weatherKey;
                }
            } else if (TIBERIUS_ID.equals(id)) {
                var calendarDialogue = NpcRegistry.selectCalendarDialogue(
                        def, PlayerBirthday.get(serverPlayer), WorldCalendar.get(server));
                if (calendarDialogue.isPresent()) {
                    var cal = calendarDialogue.get();
                    infoButtonLabelKey = "harvestfestival.npc.tooltip.calendar";
                    infoDialogueKey = cal.key();
                    infoDialogueNumberArg = cal.yearsPassed() > 0 ? cal.yearsPassed() : -1;
                }
            }
            if (infoDialogueKey.isEmpty() && ShopRegistry.INSTANCE.findByNpc(id).isPresent()) {
                String shopKey = NpcRegistry.selectShopDialogue(def, completedQuests).orElse("");
                if (!shopKey.isEmpty()) {
                    infoButtonLabelKey = "harvestfestival.npc.tooltip.clock";
                    infoDialogueKey = shopKey;
                }
            }
        }
        boolean shopOpen = server != null
                && ShopRegistry.INSTANCE.isOpenForNpc(
                        id, WorldCalendar.get(server), WorldCalendar.timeOfDay(server), completedQuests);
        var questOffer = QuestActions.selectOfferForPlayer(serverPlayer, id);
        String questId = questOffer.map(offer -> offer.questId().toString()).orElse("");
        String questButtonLabelKey = questOffer.map(QuestEngine.QuestOffer::initialButtonLabelKey).orElse("");
        String questTitleKey = questOffer.map(QuestEngine.QuestOffer::titleKey).orElse("");
        String questPreviewDialogueKey = questOffer.map(QuestEngine.QuestOffer::previewDialogueKey).orElse("");
        sendChat(
                serverPlayer,
                def,
                id,
                dialogueKey,
                infoButtonLabelKey,
                infoDialogueKey,
                infoDialogueNumberArg,
                !GODDESS_ID.equals(id),
                shopOpen,
                questId,
                questButtonLabelKey,
                questTitleKey,
                questPreviewDialogueKey);
    }

    void sendChat(
            ServerPlayer player,
            NpcDefinition def,
            Identifier id,
            String dialogueKey,
            String infoButtonLabelKey,
            String infoDialogueKey,
            int infoDialogueNumberArg,
            boolean giftable,
            boolean shopOpen,
            String questId,
            String questButtonLabelKey,
            String questTitleKey,
            String questPreviewDialogueKey) {
        PacketDistributor.sendToPlayer(player, new OpenNpcChatPayload(
                getId(),
                id.toString(),
                def.nameKey(),
                def.texture().toString(),
                dialogueKey,
                PlayerGold.get(player),
                player.getName().getString(),
                PlayerRelationships.getPoints(player, id),
                infoButtonLabelKey,
                infoDialogueKey,
                infoDialogueNumberArg,
                giftable,
                shopOpen,
                questId,
                questButtonLabelKey,
                questTitleKey,
                questPreviewDialogueKey
        ));
    }
}
