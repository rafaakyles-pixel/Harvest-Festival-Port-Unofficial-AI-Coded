package harvestfestival.animals;

import harvestfestival.calendar.ClockRules;
import harvestfestival.calendar.NewDayEvent;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import harvestfestival.calendar.WorldCalendar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Idempotent 3-phase daily updates (PRE feeders/troughs -> MAIN animals/births -> POST incubators/feeders)
 * and bihourly sunlight checks for loaded managed animals and blocks (zero chunk force-loading).
 */
public final class AnimalDailyUpdates {
    private static final int SICK_EFFECT_DURATION = 1_000_000;
    private static final long BIHOURLY_TICKS = 2000L;
    private static final WeakHashMap<ServerLevel, Set<LevelChunk>> LOADED_CHUNKS = new WeakHashMap<>();
    private static long lastBihourlyBucket = Long.MIN_VALUE;

    private AnimalDailyUpdates() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(AnimalDailyUpdates::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(AnimalDailyUpdates::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(AnimalDailyUpdates::onNewDay);
        NeoForge.EVENT_BUS.addListener(AnimalDailyUpdates::onServerTick);
        NeoForge.EVENT_BUS.addListener(AnimalDailyUpdates::onServerStopped);
    }

    private static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            LOADED_CHUNKS.computeIfAbsent(level, ignored -> Collections.newSetFromMap(new WeakHashMap<>())).add(chunk);
        }
    }

    private static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            Set<LevelChunk> set = LOADED_CHUNKS.get(level);
            if (set != null) {
                set.remove(chunk);
            }
        }
    }

    public static void onNewDay(NewDayEvent event) {
        MinecraftServer server = event.getServer();
        long cycle = event.getCycle();
        int daysPerSeason = ClockRules.INSTANCE.daysPerSeason();

        for (ServerLevel level : server.getAllLevels()) {
            List<LevelChunk> chunks = currentChunks(level);

            // PRE: Feed hungry animals from loaded troughs and feeding trays before checking sickness.
            feedFromBlocks(level, chunks);

            // MAIN: Daily animal stats, sickness, growth, production refresh, and births.
            List<Animal> snapshot = collectLoadedManagedAnimals(level);
            for (Animal animal : snapshot) {
                processNewDay(level, animal, cycle, daysPerSeason);
            }

            // POST: Advance incubators (idempotent by cycle) and feed animals hungry for the new day.
            for (LevelChunk chunk : chunks) {
                for (BlockEntity be : new ArrayList<>(chunk.getBlockEntities().values())) {
                    if (!be.isRemoved() && be instanceof IncubatorBlockEntity incubator) {
                        incubator.newDay(level, cycle);
                    }
                }
            }
            for (LevelChunk chunk : chunks) {
                for (BlockEntity be : new ArrayList<>(chunk.getBlockEntities().values())) {
                    if (be.isRemoved()) {
                        continue;
                    }
                    if (be instanceof TroughBlockEntity trough) {
                        trough.newDay(level, cycle);
                    } else if (be instanceof FeederBlockEntity feeder) {
                        feeder.newDay(level, cycle);
                    }
                }
            }
        }
    }

    private static void feedFromBlocks(ServerLevel level, List<LevelChunk> chunks) {
        for (LevelChunk chunk : chunks) {
            for (BlockEntity be : new ArrayList<>(chunk.getBlockEntities().values())) {
                if (be.isRemoved()) {
                    continue;
                }
                if (be instanceof TroughBlockEntity trough) {
                    trough.feedNearby(level);
                } else if (be instanceof FeederBlockEntity feeder) {
                    feeder.feedNearby(level);
                }
            }
        }
    }

    public static void processNewDay(ServerLevel level, Animal animal, long cycle, int daysPerSeason) {
        if (animal == null || !animal.isAlive() || !AnimalContent.isManaged(animal)) {
            return;
        }
        AnimalStats current = AnimalContent.getStats(animal);
        AnimalStats.NewDayOutcome outcome = current.newDay(cycle, daysPerSeason, level.getRandom());
        if (!outcome.processed()) {
            return;
        }
        AnimalStats updated = outcome.stats();
        AnimalContent.setStats(animal, updated);

        if (outcome.died()) {
            animal.hurtServer(level, level.damageSources().starve(), 1000.0F);
            return;
        }

        if (updated.isSick()) {
            animal.addEffect(new MobEffectInstance(MobEffects.NAUSEA, SICK_EFFECT_DURATION, 0));
            animal.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, SICK_EFFECT_DURATION, 0));
            animal.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SICK_EFFECT_DURATION, 0));
        } else if (outcome.recoveredFromSickness()) {
            animal.removeEffect(MobEffects.NAUSEA);
            animal.removeEffect(MobEffects.BLINDNESS);
            animal.removeEffect(MobEffects.SLOWNESS);
        }

        if (animal.isBaby()) {
            animal.ageUp(AnimalStats.DAILY_GROWTH_SECONDS);
        }

        if (outcome.refreshedProduct() && animal instanceof Sheep sheep) {
            sheep.ate();
        }

        if (outcome.gaveBirth()) {
            spawnLitter(level, animal, updated);
        }

        AnimalNetwork.syncToTracking(animal, updated);
    }

    private static void spawnLitter(ServerLevel level, Animal mother, AnimalStats motherStats) {
        int count = AnimalStats.rollLitterSize(level.getRandom());
        for (int i = 0; i < count; i++) {
            AgeableMob babyMob = mother.getBreedOffspring(level, mother);
            if (!(babyMob instanceof Animal baby)) {
                continue;
            }
            baby.setAge(AnimalStats.BABY_SPAWN_AGE_TICKS);
            baby.setPos(mother.getX(), mother.getY(), mother.getZ());
            baby.setPersistenceRequired();
            AnimalStats babyStats = AnimalStats.createDefault(
                    motherStats.species(), motherStats.owner().orElse(null))
                    .copyHappinessFrom(motherStats.happiness(), 50.0D);
            AnimalContent.setStats(baby, babyStats);
            AnimalAiHelper.attachGoalsIfNeeded(baby);
            level.addFreshEntity(baby);
            AnimalNetwork.syncToTracking(baby, babyStats);
        }
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        CarriedPoultry.tickServer(server);
        long bucket = WorldCalendar.ticks(server) / BIHOURLY_TICKS;
        if (lastBihourlyBucket == Long.MIN_VALUE) {
            lastBihourlyBucket = bucket;
            return;
        }
        if (bucket == lastBihourlyBucket) {
            return;
        }
        lastBihourlyBucket = bucket;

        for (ServerLevel level : server.getAllLevels()) {
            Season season = SeasonService.get().getAgriculturalSeason(level).orElse(null);
            boolean sunnySeason = season != null && season != Season.WINTER;
            boolean sunnySky = sunnySeason && level.isBrightOutside() && !level.isRaining();
            List<Animal> snapshot = collectLoadedManagedAnimals(level);
            for (Animal animal : snapshot) {
                boolean outsideInSun = sunnySky && level.canSeeSky(animal.blockPosition());
                AnimalStats current = AnimalContent.getStats(animal);
                AnimalStats.ActionOutcome outcome = current.onBihourlyCheck(outsideInSun);
                if (outcome.changed()) {
                    AnimalContent.setStats(animal, outcome.stats());
                    AnimalNetwork.syncToTracking(animal, outcome.stats());
                    if (outcome.happinessDelta() != 0) {
                        AnimalNetwork.broadcastHappiness(animal, outcome.happinessDelta());
                    }
                }
            }
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        lastBihourlyBucket = Long.MIN_VALUE;
        LOADED_CHUNKS.clear();
        MilkerItem.clearAllTargets();
        CarriedPoultry.clearServer();
    }

    private static List<LevelChunk> currentChunks(ServerLevel level) {
        Set<LevelChunk> tracked = LOADED_CHUNKS.get(level);
        if (tracked == null || tracked.isEmpty()) {
            return List.of();
        }
        List<LevelChunk> result = new ArrayList<>(tracked.size());
        for (LevelChunk chunk : new ArrayList<>(tracked)) {
            if (level.getChunkSource().getChunkNow(chunk.getPos().x(), chunk.getPos().z()) == chunk) {
                result.add(chunk);
            }
        }
        return result;
    }

    private static List<Animal> collectLoadedManagedAnimals(ServerLevel level) {
        List<Animal> result = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Animal animal && animal.isAlive() && AnimalContent.isManaged(animal)) {
                result.add(animal);
            }
        }
        return result;
    }
}
