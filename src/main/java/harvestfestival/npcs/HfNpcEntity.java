package harvestfestival.npcs;

import com.mojang.logging.LogUtils;
import harvestfestival.calendar.DailyWeather;
import harvestfestival.calendar.FestivalData;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.Weather;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.GoddessContract;
import harvestfestival.economy.EconomyService;
import harvestfestival.player.PlayerBirthday;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.RelationStatus;
import harvestfestival.town.Town;
import harvestfestival.town.TownSavedData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/** Persistent base NPC entity backed by datapack NpcDefinition entries. */
public class HfNpcEntity extends PathfinderMob {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String DEFAULT_NPC_ID = "harvestfestival:jamie";
    public static final double DEFAULT_MOVEMENT_SPEED = 0.5D;
    public static final double DEFAULT_FOLLOW_RANGE = 32.0D;
    public static final int HURT_REGENERATION_DURATION = 200;
    public static final int HURT_REGENERATION_AMPLIFIER = 0;
    public static final int PLAYER_ATTACK_RP_PENALTY = -10;
    public static final int GODDESS_INITIAL_STAY_TICKS = 1200;
    public static final int GODDESS_POST_TALK_STAY_TICKS = 600;
    public static final int GODDESS_RETURNED_FLOWER_LIFESPAN = 24000;
    static final double MAX_TALK_DISTANCE_SQR = 64.0D;
    private static final float BASE_EYE_HEIGHT = 1.62F;
    static final Identifier GODDESS_ID = Identifier.parse("harvestfestival:goddess");
    private static final Identifier TIBERIUS_ID = Identifier.parse("harvestfestival:tiberius");

    public enum BindResult {
        NOT_APPLICABLE,
        NO_TOWN,
        BOUND,
        DUPLICATE_DISCARDED
    }

    private UUID talkingPlayerId;
    private UUID townId;
    private boolean townBindingVerified;
    private int headShakeTicksRemaining;
    private int headShakeDurationTicks = NpcHeadShake.DEFAULT_DURATION_TICKS;
    private boolean fromFlower;
    private int temporaryDespawnTicks = -1;
    private NpcAvoidHostilesGoal avoidHostilesGoal;
    private NpcScheduleGoal scheduleGoal;

    public record DespawnStep(int nextTicks, boolean shouldDespawn, boolean shouldDropFlower) {}

    public static DespawnStep stepTemporaryGoddessTimer(
            boolean isGoddess, int currentTicks, boolean talking, boolean fromFlower) {
        if (!isGoddess || currentTicks < 0 || talking) {
            return new DespawnStep(currentTicks, false, false);
        }
        int next = currentTicks - 1;
        if (next <= 0) {
            return new DespawnStep(0, true, fromFlower);
        }
        return new DespawnStep(next, false, false);
    }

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
        this.setPathfindingMalus(PathType.WATER, -1.0F);
        this.getNavigation().setCanOpenDoors(true);
        this.refreshDimensions();
    }

    @Override
    protected void registerGoals() {
        this.avoidHostilesGoal = new NpcAvoidHostilesGoal(this);
        this.scheduleGoal = new NpcScheduleGoal(this);
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, this.avoidHostilesGoal);
        this.goalSelector.addGoal(2, new NpcTalkingGoal(this));
        this.goalSelector.addGoal(3, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(4, this.scheduleGoal);
        this.goalSelector.addGoal(5, new NpcWanderGoal(this));
        this.goalSelector.addGoal(6, new CalmLookAtGoal(this, Player.class, 8.0F, 0.02F));
        this.goalSelector.addGoal(7, new CalmLookAtGoal(this, HfNpcEntity.class, 5.0F, 0.02F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, DEFAULT_MOVEMENT_SPEED)
                .add(Attributes.FOLLOW_RANGE, DEFAULT_FOLLOW_RANGE);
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

    public boolean isFloatingNpc() {
        return getNpcRenderOffset() > 0.0F;
    }

    public boolean hasSchedule() {
        return NpcRegistry.INSTANCE.get(getNpcId()).flatMap(NpcDefinition::schedule).isPresent();
    }

    public boolean isBusy() {
        return NpcChatHooks.isBusy(this);
    }

    boolean isFleeing() {
        return avoidHostilesGoal != null && avoidHostilesGoal.isFleeing();
    }

    boolean isHoldingWorkSpot() {
        return scheduleGoal != null && scheduleGoal.isHoldingWorkSpot();
    }

    Optional<BlockPos> currentScheduleAnchor() {
        return scheduleGoal != null ? scheduleGoal.currentAnchorPos() : Optional.empty();
    }

    double currentScheduleDistance() {
        return scheduleGoal != null ? scheduleGoal.currentDistanceRequired() : NpcSchedule.Target.DEFAULT_DISTANCE;
    }

    public void markTemporarySummon(boolean fromFlower) {
        this.temporaryDespawnTicks = GODDESS_INITIAL_STAY_TICKS;
        if (fromFlower) {
            this.fromFlower = true;
        }
    }

    public boolean isFromFlower() {
        return fromFlower;
    }

    public void setFromFlower(boolean fromFlower) {
        this.fromFlower = fromFlower;
    }

    public boolean isTemporarySummon() {
        return temporaryDespawnTicks >= 0;
    }

    public int getTemporaryDespawnTicks() {
        return temporaryDespawnTicks;
    }

    void setTemporaryDespawnTicks(int ticks) {
        this.temporaryDespawnTicks = ticks;
    }

    public void startTalking(ServerPlayer player) {
        this.talkingPlayerId = player != null ? player.getUUID() : null;
        if (player != null && temporaryDespawnTicks >= 0) {
            this.temporaryDespawnTicks = GODDESS_POST_TALK_STAY_TICKS;
        }
    }

    public void stopTalking(ServerPlayer player) {
        if (player != null && player.getUUID().equals(this.talkingPlayerId)) {
            this.talkingPlayerId = null;
            if (temporaryDespawnTicks >= 0) {
                this.temporaryDespawnTicks = GODDESS_POST_TALK_STAY_TICKS;
            }
        }
    }

    public Optional<ServerPlayer> getTalkingPlayer() {
        if (talkingPlayerId == null || !(level() instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(talkingPlayerId);
        if (player == null
                || !player.isAlive()
                || player.isRemoved()
                || player.isSpectator()
                || player.level() != serverLevel
                || distanceToSqr(player) > MAX_TALK_DISTANCE_SQR) {
            talkingPlayerId = null;
            if (temporaryDespawnTicks >= 0) {
                this.temporaryDespawnTicks = GODDESS_POST_TALK_STAY_TICKS;
            }
            return Optional.empty();
        }
        return Optional.of(player);
    }

    public boolean isTalking() {
        return getTalkingPlayer().isPresent();
    }

    public void startHeadShake(int durationTicks) {
        this.headShakeDurationTicks = NpcHeadShake.sanitizeDuration(durationTicks);
        this.headShakeTicksRemaining = this.headShakeDurationTicks;
    }

    public int getHeadShakeTicksRemaining() {
        return headShakeTicksRemaining;
    }

    public int getHeadShakeDurationTicks() {
        return headShakeDurationTicks;
    }

    public float getHeadShakeYawOffset(float partialTick) {
        return NpcHeadShake.yawOffsetDegrees(headShakeTicksRemaining, headShakeDurationTicks, partialTick);
    }

    public void triggerHeadShake(ServerPlayer player) {
        if (player != null) {
            this.getLookControl().setLookAt(player, 30.0F, 30.0F);
        }
        PacketDistributor.sendToPlayersTrackingEntity(
                this, new NpcHeadShakePayload(getId(), NpcHeadShake.DEFAULT_DURATION_TICKS));
    }

    public static void handleCloseChat(ServerPlayer player, int entityId) {
        Entity target = player.level().getEntity(entityId);
        if (target instanceof HfNpcEntity npc) {
            npc.stopTalking(player);
        }
    }

    public static void handleSelectOption(ServerPlayer player, int entityId, String optionId) {
        if (player.isSpectator() || optionId == null || optionId.isEmpty()) {
            return;
        }
        Entity target = player.level().getEntity(entityId);
        if (!(target instanceof HfNpcEntity npc) || !npc.isAlive()) {
            return;
        }
        if (player.distanceToSqr(npc) > MAX_TALK_DISTANCE_SQR) {
            return;
        }
        Identifier id = Identifier.tryParse(npc.getNpcIdString());
        if (id == null) {
            return;
        }
        var defOpt = NpcRegistry.INSTANCE.get(id);
        if (defOpt.isEmpty()) {
            return;
        }
        NpcDefinition def = defOpt.get();
        if (NpcSelectionOption.ID_CHAT.equals(optionId)) {
            ChatContext ctx = npc.buildChatContext(player, def, id);
            Optional<String> spoken = NpcDailyDialogueTracker.SERVER.selectAndMark(
                    player.getUUID(), id, ctx.eligibleDialogues(), npc.getRandom());
            if (spoken.isPresent()) {
                npc.sendChatWithContext(player, def, id, spoken.get());
                return;
            }
            NpcInteractionFlow.Context flowCtx = ctx.toFlowContext(false);
            if (flowCtx.hasAnyAction()) {
                NpcInteractionFlow.Decision fallback = NpcInteractionFlow.decide(flowCtx);
                npc.sendChatFromContext(player, def, id, ctx, fallback.promptKey(), "", fallback.options());
            } else {
                npc.stopTalking(player);
                npc.triggerHeadShake(player);
            }
            return;
        }
        NpcChatHooks.handleCustomOption(player, npc, optionId);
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

    public static boolean isInvulnerableNpc(Identifier npcId) {
        return GODDESS_ID.equals(npcId);
    }

    static boolean shouldApplyHurtReactions(Identifier npcId, boolean bypassesInvulnerability) {
        return !isInvulnerableNpc(npcId) && !bypassesInvulnerability;
    }

    static MobEffectInstance createHurtRegenerationEffect() {
        return new MobEffectInstance(
                MobEffects.REGENERATION,
                HURT_REGENERATION_DURATION,
                HURT_REGENERATION_AMPLIFIER,
                true,
                false);
    }

    static Vec3 computeInWallEscapeTarget(double x, double y, double z, RandomSource random) {
        return new Vec3(
                x + random.nextInt(20) - 10.0D,
                y + random.nextInt(3),
                z + random.nextInt(20) - 10.0D);
    }

    static Optional<UUID> parseUuid(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(raw));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public Optional<UUID> getTownId() {
        return Optional.ofNullable(townId);
    }

    public void setTownId(@Nullable UUID townId) {
        this.townId = townId;
        this.townBindingVerified = false;
    }

    @Override
    public void tick() {
        super.tick();
        if (headShakeTicksRemaining > 0) {
            headShakeTicksRemaining--;
        }
        if (level().isClientSide() && GODDESS_ID.equals(getNpcId()) && tickCount % 3 == 0) {
            RandomSource rand = getRandom();
            level().addParticle(
                    ParticleTypes.POOF,
                    getX() + (rand.nextDouble() - 0.5D) * 0.4D,
                    getY() + 0.2D + rand.nextDouble() * 0.4D,
                    getZ() + (rand.nextDouble() - 0.5D) * 0.4D,
                    0.0D,
                    -0.02D,
                    0.0D);
        }
        if (!level().isClientSide()
                && level() instanceof ServerLevel serverLevel
                && isAlive()
                && !isRemoved()) {
            if (temporaryDespawnTicks >= 0) {
                DespawnStep step = stepTemporaryGoddessTimer(
                        GODDESS_ID.equals(getNpcId()), temporaryDespawnTicks, isTalking(), fromFlower);
                temporaryDespawnTicks = step.nextTicks();
                if (step.shouldDespawn()) {
                    if (step.shouldDropFlower()) {
                        ItemStack flower = GoddessContract.createGoddessFlowerStack();
                        if (!flower.isEmpty()) {
                            ItemEntity drop = new ItemEntity(serverLevel, getX(), getY(), getZ(), flower);
                            drop.lifespan = GODDESS_RETURNED_FLOWER_LIFESPAN;
                            drop.setNoPickUpDelay();
                            serverLevel.addFreshEntity(drop);
                        }
                    }
                    serverLevel.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.0D, getZ(), 16, 0.3D, 0.5D, 0.3D, 0.02D);
                    this.discard();
                    return;
                }
            }
            if (!isInvulnerableNpc(getNpcId())
                    && (!townBindingVerified || (townId == null && tickCount % 20 == 0))) {
                tryBindToTown(serverLevel);
            }
        }
    }

    public BindResult tryBindToTown(ServerLevel level) {
        Identifier npcId = getNpcId();
        if (isInvulnerableNpc(npcId)) {
            this.townId = null;
            this.townBindingVerified = true;
            return BindResult.NOT_APPLICABLE;
        }
        TownSavedData townData = TownSavedData.get(level);
        Optional<Town> townOpt = townId != null ? townData.findById(townId) : Optional.empty();
        if (townId != null && townOpt.isEmpty()) {
            this.townId = null;
        }
        if (townOpt.isEmpty()) {
            townOpt = townData.findClosest(blockPosition());
        }
        if (townOpt.isEmpty()) {
            this.townBindingVerified = true;
            return BindResult.NO_TOWN;
        }
        Town town = townOpt.get();
        if (NpcTownRespawn.isDuplicateInhabitant(
                npcId,
                getUUID(),
                town,
                uuid -> NpcTownRespawn.isLivingNpcLoaded(level, uuid, npcId))) {
            this.discard();
            return BindResult.DUPLICATE_DISCARDED;
        }
        this.townId = town.id();
        this.townBindingVerified = true;
        townData.registerInhabitant(town.id(), npcId, getUUID());
        return BindResult.BOUND;
    }

    public Optional<Town> resolveTown(ServerLevel level) {
        if (level == null) {
            return Optional.empty();
        }
        TownSavedData townData = TownSavedData.get(level);
        if (townId != null) {
            Optional<Town> bound = townData.findById(townId);
            if (bound.isPresent()) {
                return bound;
            }
            this.townId = null;
            this.townBindingVerified = false;
        }
        Optional<Town> closest = townData.findClosest(blockPosition());
        if (closest.isPresent() && !isInvulnerableNpc(getNpcId())) {
            if (tryBindToTown(level) == BindResult.DUPLICATE_DISCARDED) {
                return Optional.empty();
            }
            if (townId != null) {
                return townData.findById(townId);
            }
        }
        return closest;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if (isInvulnerableNpc(getNpcId())) {
            return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        }
        return super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && shouldApplyHurtReactions(getNpcId(), source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))) {
            if (source.getEntity() instanceof ServerPlayer attacker) {
                PlayerRelationships.addPoints(attacker, getNpcId(), PLAYER_ATTACK_RP_PENALTY);
            }
            if (isAlive()) {
                this.addEffect(createHurtRegenerationEffect());
                if (source.is(DamageTypes.IN_WALL)) {
                    Vec3 target = computeInWallEscapeTarget(getX(), getY(), getZ(), getRandom());
                    this.randomTeleport(target.x, target.y, target.z, false);
                }
            }
        }
        return hurt;
    }

    @Override
    public void die(DamageSource cause) {
        if (level() instanceof ServerLevel serverLevel
                && !isInvulnerableNpc(getNpcId())
                && townId != null) {
            TownSavedData.get(serverLevel).markInhabitantDead(townId, getNpcId(), getUUID());
        }
        super.die(cause);
    }

    @Override
    public Component getName() {
        Identifier id = Identifier.tryParse(getNpcIdString());
        if (id != null) {
            return Component.translatable(id.getNamespace() + ".npc." + id.getPath() + ".name");
        }
        return super.getName();
    }

    public record TemporaryGoddessState(boolean fromFlower, int remainingTicks) {}

    static void writeTemporaryGoddessState(ValueOutput output, boolean fromFlower, int remainingTicks) {
        if (fromFlower) {
            output.putBoolean("FromFlower", true);
        }
        if (remainingTicks >= 0) {
            output.putInt("TemporaryDespawnTicks", remainingTicks);
        }
    }

    static TemporaryGoddessState readTemporaryGoddessState(ValueInput input) {
        boolean fromFlower = input.getBooleanOr("FromFlower", false);
        int remainingTicks = input.getIntOr(
                "TemporaryDespawnTicks",
                fromFlower ? GODDESS_INITIAL_STAY_TICKS : -1);
        return new TemporaryGoddessState(fromFlower, remainingTicks);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("NpcId", getNpcIdString());
        if (townId != null) {
            output.putString("TownId", townId.toString());
        }
        writeTemporaryGoddessState(output, fromFlower, temporaryDespawnTicks);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.getString("NpcId").ifPresent(this::setNpcId);
        this.townId = input.getString("TownId").flatMap(HfNpcEntity::parseUuid).orElse(null);
        TemporaryGoddessState goddessState = readTemporaryGoddessState(input);
        this.fromFlower = goddessState.fromFlower();
        this.temporaryDespawnTicks = goddessState.remainingTicks();
        this.townBindingVerified = false;
        normalizeBaseAttributes();
    }

    static void normalizeBaseAttributes(AttributeInstance movementSpeed, AttributeInstance followRange) {
        if (movementSpeed != null && movementSpeed.getBaseValue() < DEFAULT_MOVEMENT_SPEED) {
            movementSpeed.setBaseValue(DEFAULT_MOVEMENT_SPEED);
        }
        if (followRange != null && followRange.getBaseValue() < DEFAULT_FOLLOW_RANGE) {
            followRange.setBaseValue(DEFAULT_FOLLOW_RANGE);
        }
    }

    private void normalizeBaseAttributes() {
        normalizeBaseAttributes(
                this.getAttribute(Attributes.MOVEMENT_SPEED),
                this.getAttribute(Attributes.FOLLOW_RANGE));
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
            Optional<String> busyDialogue = NpcChatHooks.getBusyDialogueKey(this);
            if (busyDialogue.isPresent()) {
                ChatContext busyCtx = buildChatContext(serverPlayer, def, id);
                sendChatFromContext(serverPlayer, def, id, busyCtx, busyDialogue.get(), "", List.of());
                return InteractionResult.SUCCESS;
            }
            PlayerRelationships.talkTo(serverPlayer, id);
            Optional<String> autoQuestDialogue = NpcChatHooks.tryAutoTriggerTalkQuest(serverPlayer, id);
            if (autoQuestDialogue.isPresent()) {
                sendChatWithContext(serverPlayer, def, id, autoQuestDialogue.get());
                return InteractionResult.SUCCESS;
            }
            ChatContext ctx = buildChatContext(serverPlayer, def, id);
            boolean hasRemainingDialogue = NpcDailyDialogueTracker.SERVER.hasUnused(
                    serverPlayer.getUUID(), id, ctx.eligibleDialogues());
            NpcInteractionFlow.Decision decision = NpcInteractionFlow.decide(ctx.toFlowContext(hasRemainingDialogue));
            switch (decision.outcome()) {
                case HEAD_SHAKE -> triggerHeadShake(serverPlayer);
                case WELCOME_DIALOGUE -> sendChatFromContext(
                        serverPlayer, def, id, ctx, decision.promptKey(), "", decision.options());
                case DIALOGUE -> {
                    Optional<String> spoken = NpcDailyDialogueTracker.SERVER.selectAndMark(
                            serverPlayer.getUUID(), id, ctx.eligibleDialogues(), getRandom());
                    if (spoken.isPresent()) {
                        sendChatFromContext(serverPlayer, def, id, ctx, spoken.get(), "", decision.options());
                    } else {
                        triggerHeadShake(serverPlayer);
                    }
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    private ChatContext buildChatContext(ServerPlayer serverPlayer, NpcDefinition def, Identifier id) {
        Predicate<Identifier> completedQuests = q -> NpcChatHooks.isQuestCompleted(serverPlayer, q);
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
            if (infoDialogueKey.isEmpty()) {
                String shopKey = NpcRegistry.selectShopDialogue(def, completedQuests).orElse("");
                if (!shopKey.isEmpty()) {
                    infoButtonLabelKey = "harvestfestival.npc.tooltip.clock";
                    infoDialogueKey = shopKey;
                }
            }
        }
        Optional<FestivalDefinition> activeFestival = FestivalData.getActiveAt(
                serverPlayer.level(), blockPosition());
        boolean shopOpen = server != null
                && NpcChatHooks.isShopOpen(
                        id, WorldCalendar.get(server), WorldCalendar.timeOfDay(server), completedQuests, activeFestival);
        boolean shopCanSell = shopOpen && NpcChatHooks.canSellToShop(id, activeFestival);
        boolean closedForFestival = server != null
                && !shopOpen
                && NpcChatHooks.hasShop(id)
                && activeFestival.isPresent()
                && !activeFestival.get().shopsOpen();
        String shopClosedDialogueKey = closedForFestival
                ? NpcRegistry.selectShopFestivalClosedDialogue(def, completedQuests)
                : "";
        NpcChatHooks.QuestPrompt questPrompt = NpcChatHooks.selectQuestOffer(serverPlayer, id)
                .orElse(NpcChatHooks.QuestPrompt.EMPTY);
        List<NpcSelectionOption> extraOptions = NpcChatHooks.collectExtraOptions(serverPlayer, id);
        ItemStack held = serverPlayer.getMainHandItem();
        boolean holdingBlueFeather = held.is(NpcContent.BLUE_FEATHER.get());
        boolean isGoddess = GODDESS_ID.equals(id);
        boolean giftable = !isGoddess || holdingBlueFeather;
        boolean alreadyGiftedToday = PlayerRelationships.hasStatus(serverPlayer, id, RelationStatus.GIFTED);
        boolean blacklisted = !held.isEmpty() && GiftRegistry.isBlacklisted(GiftSubject.of(held));
        boolean hasEligibleGift = NpcInteractionFlow.isEligibleGift(
                !held.isEmpty(), holdingBlueFeather, isGoddess, alreadyGiftedToday, blacklisted);
        Optional<Season> currentSeason = server != null
                ? Optional.of(WorldCalendar.get(server).season())
                : Optional.empty();
        Optional<Weather> currentWeather = server != null
                ? Optional.of(DailyWeather.get(server).today())
                : Optional.empty();
        List<String> eligibleDialogues = NpcRegistry.eligibleDailyDialogues(
                def, activeFestival.map(FestivalDefinition::id), currentSeason, currentWeather, completedQuests);
        return new ChatContext(
                infoButtonLabelKey,
                infoDialogueKey,
                infoDialogueNumberArg,
                giftable,
                hasEligibleGift,
                shopOpen,
                shopCanSell,
                shopClosedDialogueKey,
                questPrompt,
                extraOptions,
                eligibleDialogues);
    }

    public void sendChatWithContext(ServerPlayer serverPlayer, NpcDefinition def, Identifier id, String dialogueKey) {
        ChatContext ctx = buildChatContext(serverPlayer, def, id);
        List<NpcSelectionOption> options = NpcInteractionFlow.buildActionOptions(ctx.toFlowContext(false));
        sendChatFromContext(serverPlayer, def, id, ctx, dialogueKey, "", options);
    }

    private void sendChatFromContext(
            ServerPlayer serverPlayer,
            NpcDefinition def,
            Identifier id,
            ChatContext ctx,
            String dialogueKey,
            String selectionPromptKey,
            List<NpcSelectionOption> selectionOptions) {
        sendChat(
                serverPlayer,
                def,
                id,
                dialogueKey,
                ctx.infoButtonLabelKey(),
                ctx.infoDialogueKey(),
                ctx.infoDialogueNumberArg(),
                ctx.giftable(),
                ctx.shopOpen(),
                ctx.shopClosedDialogueKey(),
                ctx.questPrompt().questId(),
                ctx.questPrompt().buttonLabelKey(),
                ctx.questPrompt().titleKey(),
                ctx.questPrompt().previewDialogueKey(),
                ctx.questPrompt().reminderDialogueKey(),
                selectionPromptKey,
                selectionOptions);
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
        sendChat(
                player,
                def,
                id,
                dialogueKey,
                infoButtonLabelKey,
                infoDialogueKey,
                infoDialogueNumberArg,
                giftable,
                shopOpen,
                "",
                questId,
                questButtonLabelKey,
                questTitleKey,
                questPreviewDialogueKey,
                "",
                List.of());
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
            String shopClosedDialogueKey,
            String questId,
            String questButtonLabelKey,
            String questTitleKey,
            String questPreviewDialogueKey) {
        sendChat(
                player,
                def,
                id,
                dialogueKey,
                infoButtonLabelKey,
                infoDialogueKey,
                infoDialogueNumberArg,
                giftable,
                shopOpen,
                shopClosedDialogueKey,
                questId,
                questButtonLabelKey,
                questTitleKey,
                questPreviewDialogueKey,
                "",
                List.of());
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
            String shopClosedDialogueKey,
            String questId,
            String questButtonLabelKey,
            String questTitleKey,
            String questPreviewDialogueKey,
            String selectionPromptKey,
            List<NpcSelectionOption> selectionOptions) {
        sendChat(
                player,
                def,
                id,
                dialogueKey,
                infoButtonLabelKey,
                infoDialogueKey,
                infoDialogueNumberArg,
                giftable,
                shopOpen,
                shopClosedDialogueKey,
                questId,
                questButtonLabelKey,
                questTitleKey,
                questPreviewDialogueKey,
                "",
                selectionPromptKey,
                selectionOptions);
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
            String shopClosedDialogueKey,
            String questId,
            String questButtonLabelKey,
            String questTitleKey,
            String questPreviewDialogueKey,
            String questReminderDialogueKey,
            String selectionPromptKey,
            List<NpcSelectionOption> selectionOptions) {
        Optional<Identifier> spouseOpt = PlayerRelationships.getSpouseId(player);
        String playerSpouseNameKey = spouseOpt.map(s -> s.getNamespace() + ".npc." + s.getPath() + ".name").orElse("");
        boolean marriedToNpc = spouseOpt.map(id::equals).orElse(false);
        startTalking(player);
        PacketDistributor.sendToPlayer(player, new OpenNpcChatPayload(
                getId(),
                id.toString(),
                def.nameKey(),
                def.texture().toString(),
                dialogueKey,
                EconomyService.get().getGold(player),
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
                questPreviewDialogueKey,
                playerSpouseNameKey,
                marriedToNpc,
                shopClosedDialogueKey,
                selectionPromptKey,
                selectionOptions,
                questReminderDialogueKey,
                def.chatTheme().orElse(NpcDefinition.ChatTheme.DEFAULT)
        ));
    }

    private record ChatContext(
            String infoButtonLabelKey,
            String infoDialogueKey,
            int infoDialogueNumberArg,
            boolean giftable,
            boolean hasEligibleGift,
            boolean shopOpen,
            boolean shopCanSell,
            String shopClosedDialogueKey,
            NpcChatHooks.QuestPrompt questPrompt,
            List<NpcSelectionOption> extraOptions,
            List<String> eligibleDialogues) {
        NpcInteractionFlow.Context toFlowContext(boolean hasRemainingDialogue) {
            return new NpcInteractionFlow.Context(
                    hasRemainingDialogue,
                    shopOpen,
                    shopCanSell,
                    !shopClosedDialogueKey.isEmpty(),
                    !questPrompt.questId().isEmpty() && !questPrompt.buttonLabelKey().isEmpty(),
                    questPrompt.buttonLabelKey(),
                    questPrompt.titleKey(),
                    questPrompt.deliverableRequirement(),
                    questPrompt.requirementMet(),
                    questPrompt.requiredItemId(),
                    questPrompt.ownedCount(),
                    questPrompt.requiredCount(),
                    questPrompt.requirementLabelKey(),
                    !questPrompt.reminderDialogueKey().isEmpty(),
                    hasEligibleGift,
                    !infoButtonLabelKey.isEmpty() && !infoDialogueKey.isEmpty(),
                    infoButtonLabelKey,
                    extraOptions);
        }
    }

    private static final class CalmLookAtGoal extends LookAtPlayerGoal {
        private final HfNpcEntity npc;

        CalmLookAtGoal(
                HfNpcEntity npc,
                Class<? extends LivingEntity> targetType,
                float distance,
                float probability) {
            super(npc, targetType, distance, probability);
            this.npc = npc;
        }

        @Override
        public boolean canUse() {
            return !npc.isFleeing() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !npc.isFleeing() && super.canContinueToUse();
        }
    }
}
