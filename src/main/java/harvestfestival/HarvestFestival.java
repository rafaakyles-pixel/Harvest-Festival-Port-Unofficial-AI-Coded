package harvestfestival;

import com.mojang.logging.LogUtils;
import harvestfestival.calendar.DailyUpdates;
import harvestfestival.calendar.NpcBirthdays;
import harvestfestival.calendar.command.NpcBirthdayCommands;
import harvestfestival.core.HfCore;
import harvestfestival.core.OwnerAttachmentSync;
import harvestfestival.player.PlayerBirthday;
import harvestfestival.player.command.BirthdayCommands;
import harvestfestival.calendar.command.CalendarCommands;
import harvestfestival.economy.PlayerGold;
import harvestfestival.shipping.PlayerShipping;
import harvestfestival.shipping.ShippingContent;
import harvestfestival.shipping.ShippingNetwork;
import harvestfestival.shipping.ShippingPrices;
import harvestfestival.economy.command.GoldCommands;
import harvestfestival.tools.ToolContent;
import harvestfestival.tools.ToolActionRules;
import harvestfestival.crops.CropContent;
import harvestfestival.crops.CropDefinitions;
import harvestfestival.crops.CropDailyUpdates;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(HfCore.MOD_ID)
public final class HarvestFestival {
    private static final Logger LOGGER = LogUtils.getLogger();

    public HarvestFestival(IEventBus modBus, ModContainer container) {
        OwnerAttachmentSync.register();
        harvestfestival.core.SizeableContract.register(modBus);
        harvestfestival.core.EventTrigger.register(modBus);
        container.registerConfig(ModConfig.Type.CLIENT, harvestfestival.core.HfClientConfig.SPEC);
        container.registerConfig(ModConfig.Type.COMMON, harvestfestival.core.HfCommonConfig.SPEC);
        harvestfestival.crops.FieldResources.register(modBus);
        harvestfestival.crops.OrchardContent.register(modBus);
        NeoForge.EVENT_BUS.addListener(harvestfestival.crops.TreeDefinitions::register);
        harvestfestival.crops.VanillaCropPolicy.register(modBus);
        harvestfestival.crops.VanillaCropLootModifier.register(modBus);
        harvestfestival.crops.VanillaCropEvents.register();
        harvestfestival.tools.ToolEffects.register(modBus);
        harvestfestival.tools.ToolEffortEvents.register();
        harvestfestival.tools.SmashingEvents.register();
        CreativeTabs.register(modBus);
        NeoForge.EVENT_BUS.addListener(harvestfestival.tools.SickleRules::register);
        CropContent.register(modBus);
        harvestfestival.crops.AgriculturalRain.register();
        NeoForge.EVENT_BUS.addListener(CropDefinitions::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.crops.CropDeathRules::register);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                harvestfestival.crops.CropDeathRules.INSTANCE.reset());
        NeoForge.EVENT_BUS.addListener(CropDailyUpdates::loaded);
        NeoForge.EVENT_BUS.addListener(CropDailyUpdates::read);
        NeoForge.EVENT_BUS.addListener(CropDailyUpdates::unloaded);
        NeoForge.EVENT_BUS.addListener(CropDailyUpdates::stopped);
        NeoForge.EVENT_BUS.addListener(CropDailyUpdates::newDay);
        NeoForge.EVENT_BUS.addListener(CropDailyUpdates::migrateLoaded);
        NeoForge.EVENT_BUS.addListener(harvestfestival.crops.CropGrowth::afterTick);
        NeoForge.EVENT_BUS.addListener(harvestfestival.crops.CropGrowth::stopped);
        ToolContent.register(modBus);
        NeoForge.EVENT_BUS.addListener(harvestfestival.tools.ToolCommands::register);
        NeoForge.EVENT_BUS.addListener(ToolActionRules::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.tools.MoistureRules::register);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                harvestfestival.tools.MoistureRules.INSTANCE.reset());
        PlayerGold.register(modBus);
        harvestfestival.player.PlayerBedMemory.register(modBus);
        PlayerBirthday.register(modBus);
        NeoForge.EVENT_BUS.addListener(PlayerBirthday::onNewDay);
        harvestfestival.player.PlayerRelationships.register(modBus);
        NeoForge.EVENT_BUS.addListener(harvestfestival.player.PlayerRelationships::newDay);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent event) ->
                harvestfestival.player.command.RelationshipCommands.register(
                        event, harvestfestival.npcs.NpcRegistry.INSTANCE::ids));
        NeoForge.EVENT_BUS.addListener(NpcBirthdays::register);
        harvestfestival.npcs.NpcContent.register(modBus);
        harvestfestival.knowledge.KnowledgeContent.register(modBus);
        NeoForge.EVENT_BUS.addListener(harvestfestival.knowledge.StatsCollectionRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.knowledge.NoteRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.knowledge.LetterRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.knowledge.LetterCommands::register);
        harvestfestival.knowledge.LetterService.registerEvents();
        harvestfestival.player.PlayerTracking.setNoteLearnedListener(
                harvestfestival.knowledge.NoteDefinition::notifyLearned);
        var farmingNote = net.minecraft.resources.Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "farming");
        var treesNote = net.minecraft.resources.Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "trees");
        var shippingNote = net.minecraft.resources.Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "shipping");
        var goddessNote = net.minecraft.resources.Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "goddess");
        harvestfestival.gathering.GatheringContent.register(modBus);
        harvestfestival.animals.AnimalContent.register(modBus);
        harvestfestival.animals.AnimalNetwork.register(modBus);
        harvestfestival.animals.AnimalEvents.register();
        harvestfestival.animals.AnimalDailyUpdates.register();
        harvestfestival.mining.MiningContent.register(modBus);
        harvestfestival.mining.MiningContent.setNpcEntityCheck(
                entity -> entity instanceof harvestfestival.npcs.HfNpcEntity);
        var brandonId = net.minecraft.resources.Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "brandon");
        harvestfestival.mining.MiningContent.setMineEntryHook((mineLevel, mineId) ->
                harvestfestival.mining.MineCampGenerator.generateIfNeeded(
                        mineLevel,
                        mineId,
                        (level, pos) -> harvestfestival.npcs.NpcContent.spawnMineNpc(
                                level,
                                brandonId,
                                pos,
                                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TORCH),
                                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE))));
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MineOreRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.command.MineCommands::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MineSavedData::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MineSavedData::onLevelUnload);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> {
            harvestfestival.mining.MineSavedData.clearCache();
            harvestfestival.mining.MineChunkGenerator.clearAllCaches();
        });
        harvestfestival.mining.MiningContent.setObtainedListener((player, stack) -> {
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                harvestfestival.player.PlayerTracking.markObtained(serverPlayer, stack);
            }
        });
        harvestfestival.mining.MiningContent.setObtainedCheck(
                harvestfestival.player.PlayerTracking::hasObtained);
        harvestfestival.mining.MiningContent.setMiningNoteListener(player -> {
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                harvestfestival.player.PlayerTracking.learnNote(
                        serverPlayer, harvestfestival.mining.MiningContent.MINING_NOTE_ID);
            }
        });
        harvestfestival.mining.MiningContent.setElevatorNoteListener(player -> {
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                harvestfestival.player.PlayerTracking.learnNote(
                        serverPlayer, harvestfestival.mining.MiningContent.ELEVATOR_NOTE_ID);
            }
        });
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MiningDaily::onNewDay);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MiningDaily::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MiningDaily::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MiningDaily::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MiningDaily::onServerTick);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MiningDaily::onServerStopped);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MineElevatorManager::onServerTick);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MineElevatorManager::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MineElevatorManager::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(harvestfestival.mining.MineElevatorManager::onServerStopped);
        harvestfestival.shops.ShopTransactions.setEntityPurchaseHandler(
                harvestfestival.animals.AnimalEvents::spawnPurchasedAnimal);
        harvestfestival.shops.ShopTransactions.setSeedGrowthDaysProvider(
                harvestfestival.crops.CropTooltipInfo::resolveSeedGrowthDays);
        harvestfestival.gathering.GoddessRitualHandler.register();
        NeoForge.EVENT_BUS.addListener(harvestfestival.gathering.GatheringRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.gathering.GatheringDaily::onNewDay);
        harvestfestival.core.GoddessContract.registerNpcBridge(harvestfestival.npcs.GoddessSummoner.INSTANCE);
        harvestfestival.core.GoddessContract.registerGatheringBridge(harvestfestival.gathering.GatheringContent.goddessBridge());
        harvestfestival.gathering.GoddessRitualHandler.addRitualSuccessListener(
                player -> harvestfestival.player.PlayerTracking.learnNote(player, goddessNote));
        harvestfestival.quests.QuestActions.setBlueprintStackFactory(
                harvestfestival.buildings.BlueprintItem::createStack);
        harvestfestival.crops.CropSeedItem.addPlantedListener(
                player -> harvestfestival.player.PlayerTracking.learnNote(player, farmingNote));
        harvestfestival.crops.TreeSeedItem.addPlantedListener(
                player -> harvestfestival.player.PlayerTracking.learnNote(player, treesNote));
        harvestfestival.shipping.PlayerShipping.addDepositListener((holder, stack, count) -> {
            if (holder instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                harvestfestival.player.PlayerTracking.learnNote(serverPlayer, shippingNote);
            } else {
                harvestfestival.player.PlayerTracking.learnNoteOn(holder, shippingNote);
            }
        });
        harvestfestival.quests.QuestContent.register(modBus);
        harvestfestival.quests.PlayerQuests.register(modBus);
        harvestfestival.quests.PlayerToolOrders.register(modBus);
        harvestfestival.quests.DailyQuestService.setBridge(createQuestWorldBridge());
        harvestfestival.quests.DailyQuestService.registerEvents();
        harvestfestival.quests.NpcToolServices.setBridge(new harvestfestival.quests.ToolServiceBridge() {
            @Override
            public java.util.Optional<RepairSpec> resolveBlacksmithRepair(net.minecraft.world.item.ItemStack stack) {
                if (!harvestfestival.tools.ToolServiceOps.canBlacksmithRepair(stack)) {
                    return java.util.Optional.empty();
                }
                harvestfestival.tools.ToolTier tier = harvestfestival.tools.ToolContent.tierOf(stack);
                return harvestfestival.tools.ToolServiceOps.repairMaterial(tier)
                        .map(mat -> new RepairSpec(harvestfestival.tools.ToolServiceOps.repairCost(tier), mat));
            }

            @Override
            public net.minecraft.world.item.ItemStack createRepairedCopy(net.minecraft.world.item.ItemStack stack) {
                return harvestfestival.tools.ToolServiceOps.createRepairedCopy(stack);
            }

            @Override
            public double masteryLevel(net.minecraft.world.item.ItemStack stack) {
                return harvestfestival.tools.ToolServiceOps.masteryLevel(stack);
            }

            @Override
            public java.util.Optional<UpgradeSpec> resolveBlacksmithUpgrade(net.minecraft.world.item.ItemStack stack) {
                if (!harvestfestival.tools.ToolServiceOps.canUpgradeTier(stack)) {
                    return java.util.Optional.empty();
                }
                harvestfestival.tools.ToolTier tier = harvestfestival.tools.ToolContent.tierOf(stack);
                var matOpt = harvestfestival.tools.ToolServiceOps.upgradeMaterial(tier);
                var resultOpt = harvestfestival.tools.ToolServiceOps.createUpgradedTool(stack);
                if (matOpt.isEmpty() || resultOpt.isEmpty()) {
                    return java.util.Optional.empty();
                }
                return java.util.Optional.of(new UpgradeSpec(
                        harvestfestival.tools.ToolServiceOps.upgradeCost(tier),
                        matOpt.get(),
                        harvestfestival.tools.ToolServiceOps.upgradeMaterialCount(tier),
                        resultOpt.get()));
            }

            @Override
            public boolean isCursedTool(net.minecraft.world.item.ItemStack stack) {
                return harvestfestival.tools.ToolServiceOps.isCursedTool(stack);
            }

            @Override
            public java.util.Optional<net.minecraft.world.item.ItemStack> createBlessedCopy(
                    net.minecraft.world.item.ItemStack cursedStack) {
                return harvestfestival.tools.ToolServiceOps.createBlessedCopy(cursedStack);
            }

            @Override
            public boolean isDamagedBlessedTool(net.minecraft.world.item.ItemStack stack) {
                return harvestfestival.tools.ToolServiceOps.isDamagedBlessedTool(stack);
            }

            @Override
            public java.util.Optional<JadeTradeSpec> matchJadeTrade(net.minecraft.world.item.ItemStack stack) {
                return harvestfestival.tools.ToolServiceOps.matchJadeTrade(stack)
                        .map(match -> new JadeTradeSpec(match.rewardItemId(), match.dialogueKey()));
            }

            @Override
            public net.minecraft.sounds.SoundEvent blessingSound() {
                return harvestfestival.tools.ToolContent.BLESSING_SOUND.get();
            }
        });
        harvestfestival.npcs.NpcChatHooks.registerExtraOptionsProvider(
                harvestfestival.quests.NpcToolServices::collectOptions);
        harvestfestival.npcs.NpcChatHooks.registerOptionHandler(
                harvestfestival.quests.NpcToolServices::handleOption);
        harvestfestival.npcs.NpcChatHooks.registerExtraOptionsProvider(
                harvestfestival.quests.DailyQuestService::collectOptions);
        harvestfestival.npcs.NpcChatHooks.registerOptionHandler(
                harvestfestival.quests.DailyQuestService::handleOption);
        harvestfestival.npcs.NpcChatHooks.registerExtraOptionsProvider(
                harvestfestival.quests.FestivalService::collectOptions);
        harvestfestival.npcs.NpcChatHooks.registerOptionHandler(
                harvestfestival.quests.FestivalService::handleOption);
        harvestfestival.quests.FestivalService.registerEvents();
        harvestfestival.npcs.NpcChatHooks.registerExtraOptionsProvider(
                harvestfestival.quests.AnimalContestService::collectOptions);
        harvestfestival.npcs.NpcChatHooks.registerOptionHandler(
                harvestfestival.quests.AnimalContestService::handleOption);
        harvestfestival.quests.AnimalContestService.registerEvents();
        harvestfestival.knowledge.FestivalLifecycleManager.registerEvents();
        harvestfestival.calendar.FestivalData.setTownResolver((level, pos) -> {
            harvestfestival.town.TownSavedData townData = harvestfestival.town.TownSavedData.get(level);
            return townData.findClosest(pos)
                    .flatMap(town -> townData.getFestivalData(town.id()).activeFestival());
        });
        harvestfestival.quests.QuestNetwork.register(modBus);
        harvestfestival.shops.ShopNetwork.register(modBus);
        NeoForge.EVENT_BUS.addListener(harvestfestival.npcs.NpcRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.npcs.GiftRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.quests.QuestRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.quests.QuestCommands::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.shops.ShopRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.shops.ShopStockData::onNewDay);
        NeoForge.EVENT_BUS.addListener(harvestfestival.npcs.NpcCommands::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.npcs.NpcTownRespawn::onNewDay);
        NeoForge.EVENT_BUS.addListener(harvestfestival.npcs.NpcDailyDialogueTracker::onNewDay);
        NeoForge.EVENT_BUS.addListener(harvestfestival.npcs.NpcDailyDialogueTracker::onServerStopped);
        NeoForge.EVENT_BUS.addListener(harvestfestival.town.TownCommands::register);
        harvestfestival.buildings.BuildingContent.register(modBus);
        harvestfestival.buildings.BuildingNetwork.register(modBus);
        harvestfestival.buildings.BuildingBuilderEvents.register();
        NeoForge.EVENT_BUS.addListener(harvestfestival.buildings.BuildingRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.buildings.FestivalOverlayRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.buildings.BuildingFestivalGrounds::onFestivalChanged);
        NeoForge.EVENT_BUS.addListener(harvestfestival.buildings.BuildingCommands::register);
        NeoForge.EVENT_BUS.addListener(BirthdayCommands::register);
        NeoForge.EVENT_BUS.addListener(NpcBirthdayCommands::register);
        PlayerShipping.register(modBus);
        harvestfestival.player.PlayerTracking.register(modBus);
        harvestfestival.player.PlayerTracking.registerEvents();
        PlayerShipping.addShippedListener((holder, shippedCounts, totalGold) -> {
            harvestfestival.player.PlayerTracking.recordShippedBatchOn(holder, shippedCounts);
            if (holder instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                harvestfestival.player.PlayerTracking.learnNote(serverPlayer, shippingNote);
            } else {
                harvestfestival.player.PlayerTracking.learnNoteOn(holder, shippingNote);
            }
        });
        ShippingNetwork.register(modBus);
        ShippingContent.register(modBus);
        harvestfestival.shipping.BasketHandler.register();
        NeoForge.EVENT_BUS.addListener(ShippingPrices::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.shipping.WorldShippingPrices::onServerStarted);
        NeoForge.EVENT_BUS.addListener(harvestfestival.shipping.WorldShippingPrices::onServerStopped);
        NeoForge.EVENT_BUS.addListener(harvestfestival.shipping.ShippingCommands::register);
        NeoForge.EVENT_BUS.addListener(PlayerShipping::newDay);
        NeoForge.EVENT_BUS.addListener(DailyUpdates::beforeTick);
        NeoForge.EVENT_BUS.addListener(harvestfestival.calendar.ClockRules::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.calendar.ClockRules::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(DailyUpdates::afterTick);
        NeoForge.EVENT_BUS.addListener(DailyUpdates::stopped);
        harvestfestival.calendar.CalendarNetwork.register(modBus);
        harvestfestival.calendar.DailyWeather.register(modBus);
        NeoForge.EVENT_BUS.addListener(harvestfestival.calendar.command.WeatherCommands::register);
        NeoForge.EVENT_BUS.addListener(GoldCommands::register);
        NeoForge.EVENT_BUS.addListener(CalendarCommands::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.calendar.FestivalRegistry::register);
        NeoForge.EVENT_BUS.addListener(harvestfestival.calendar.command.FestivalCommands::register);
        LOGGER.info("Harvest Festival loaded with persistent player gold and the world calendar.");
    }

    private static harvestfestival.quests.QuestWorldBridge createQuestWorldBridge() {
        return new harvestfestival.quests.QuestWorldBridge() {
            @Override
            public java.util.Optional<TownRef> resolveTown(
                    net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
                var closest = harvestfestival.town.TownSavedData.get(level).findClosest(pos);
                if (closest.isPresent()) {
                    return java.util.Optional.of(new TownRef(level, closest.get().id()));
                }
                if (level.dimension().equals(harvestfestival.mining.MiningDimension.DIMENSION)
                        && level.getServer() != null) {
                    var overworld = level.getServer().overworld();
                    if (overworld != null) {
                        int mineId = harvestfestival.mining.MineMath.getMineId(pos);
                        return harvestfestival.town.TownSavedData.get(overworld)
                                .findTownIdByMineId(mineId)
                                .map(townId -> new TownRef(overworld, townId));
                    }
                }
                return java.util.Optional.empty();
            }

            @Override
            public java.util.List<java.util.UUID> allTownIds(net.minecraft.server.level.ServerLevel level) {
                return harvestfestival.town.TownSavedData.get(level).all().stream()
                        .map(harvestfestival.town.Town::id)
                        .toList();
            }

            @Override
            public boolean townHasInhabitant(
                    net.minecraft.server.level.ServerLevel level,
                    java.util.UUID townId,
                    net.minecraft.resources.Identifier npcId) {
                return harvestfestival.town.TownSavedData.get(level).findById(townId)
                        .map(town -> town.hasInhabitant(npcId))
                        .orElse(false);
            }

            @Override
            public boolean townHasAllBuiltBuildings(
                    net.minecraft.server.level.ServerLevel level,
                    java.util.UUID townId,
                    java.util.List<net.minecraft.resources.Identifier> buildingIds) {
                if (buildingIds == null || buildingIds.isEmpty()) {
                    return true;
                }
                var townOpt = harvestfestival.town.TownSavedData.get(level).findById(townId);
                if (townOpt.isEmpty()) {
                    return false;
                }
                var town = townOpt.get();
                for (var id : buildingIds) {
                    if (!town.hasBuiltBuilding(id)) {
                        return false;
                    }
                }
                return true;
            }

            @Override
            public TownBoardState getTownBoardState(
                    net.minecraft.server.level.ServerLevel level, java.util.UUID townId) {
                var stored = harvestfestival.town.TownSavedData.get(level).getDailyQuestData(townId);
                if (stored.isEmpty()) {
                    return TownBoardState.EMPTY;
                }
                java.util.Optional<DailyQuestInstance> offered = stored.offered().flatMap(this::toInstance);
                java.util.List<DailyQuestInstance> active = new java.util.ArrayList<>(stored.active().size());
                for (var entry : stored.active()) {
                    toInstance(entry).ifPresent(active::add);
                }
                java.util.Map<DailyQuestType, Long> lastCompleted = new java.util.EnumMap<>(DailyQuestType.class);
                for (var entry : stored.lastCompletedDay().entrySet()) {
                    DailyQuestType.fromId(entry.getKey()).ifPresent(t -> lastCompleted.put(t, entry.getValue()));
                }
                return new TownBoardState(offered, active, lastCompleted);
            }

            @Override
            public void setTownBoardState(
                    net.minecraft.server.level.ServerLevel level,
                    java.util.UUID townId,
                    TownBoardState state) {
                if (state == null || state.isEmpty()) {
                    harvestfestival.town.TownSavedData.get(level).clearDailyQuestData(townId);
                    return;
                }
                java.util.Optional<harvestfestival.town.TownDailyQuestData.Entry> offered =
                        state.offered().map(this::toStored);
                java.util.List<harvestfestival.town.TownDailyQuestData.Entry> active = state.active().stream()
                        .map(this::toStored)
                        .toList();
                java.util.Map<String, Long> lastCompleted = new java.util.LinkedHashMap<>();
                for (var entry : state.lastCompletedDay().entrySet()) {
                    lastCompleted.put(entry.getKey().id(), entry.getValue());
                }
                harvestfestival.town.TownSavedData.get(level).setDailyQuestData(
                        townId, new harvestfestival.town.TownDailyQuestData(offered, active, lastCompleted));
            }

            @Override
            public java.util.List<net.minecraft.resources.Identifier> collectableCropsForSeason(
                    harvestfestival.calendar.Season season) {
                return harvestfestival.crops.CropCatalog.collectableCropsForSeason(season);
            }

            @Override
            public java.util.List<net.minecraft.resources.Identifier> shippableCropsForSeason(
                    harvestfestival.calendar.Season season) {
                return harvestfestival.crops.CropCatalog.shippableCropsForSeason(season);
            }

            @Override
            public net.minecraft.world.item.ItemStack createToolReward(boolean wood, boolean silver) {
                net.minecraft.world.item.Item item = wood
                        ? (silver ? ToolContent.AXE_SILVER.get() : ToolContent.AXE_COPPER.get())
                        : (silver ? ToolContent.HAMMER_SILVER.get() : ToolContent.HAMMER_COPPER.get());
                return new net.minecraft.world.item.ItemStack(item, 1);
            }

            @Override
            public java.util.Set<net.minecraft.resources.Identifier> townInhabitants(
                    net.minecraft.server.level.ServerLevel level, java.util.UUID townId) {
                return harvestfestival.town.TownSavedData.get(level).findById(townId)
                        .map(town -> java.util.Set.copyOf(town.inhabitants().keySet()))
                        .orElse(java.util.Set.of());
            }

            @Override
            public java.util.Optional<net.minecraft.core.BlockPos> resolveParkOffset(
                    net.minecraft.server.level.ServerLevel level,
                    java.util.UUID townId,
                    net.minecraft.core.BlockPos localOffset) {
                var townOpt = harvestfestival.town.TownSavedData.get(level).findById(townId);
                if (townOpt.isEmpty()) {
                    return java.util.Optional.empty();
                }
                for (var record : townOpt.get().buildings(
                        harvestfestival.buildings.BuildingFestivalGrounds.FESTIVALS_BUILDING_ID)) {
                    if (record.built()) {
                        return java.util.Optional.of(harvestfestival.buildings.BuildingTemplate.transformPos(
                                record.origin(), localOffset, record.rotation()));
                    }
                }
                return java.util.Optional.empty();
            }

            @Override
            public void markTownFestivalCompleted(
                    net.minecraft.server.level.ServerLevel level, java.util.UUID townId) {
                harvestfestival.town.TownSavedData.get(level).markFestivalCompletedToday(townId);
            }

            private harvestfestival.animals.AnimalSpecies toAnimalSpecies(ContestSpecies species) {
                return switch (species) {
                    case CHICKEN -> harvestfestival.animals.AnimalSpecies.CHICKEN;
                    case COW -> harvestfestival.animals.AnimalSpecies.COW;
                    case SHEEP -> harvestfestival.animals.AnimalSpecies.SHEEP;
                };
            }

            private ContestAnimalSnapshot toSnapshot(net.minecraft.world.entity.Entity entity) {
                var stats = harvestfestival.animals.AnimalContent.getStats(entity);
                return new ContestAnimalSnapshot(
                        entity.getUUID(),
                        entity.getDisplayName().getString(),
                        stats.happiness(),
                        stats.species().isLivestock(),
                        stats.hasEaten(),
                        stats.treated(),
                        stats.isClean(),
                        stats.beenLoved(),
                        stats.isSick());
            }

            @Override
            public java.util.Optional<ContestAnimalSnapshot> findClosestManagedAnimal(
                    net.minecraft.server.level.ServerLevel level,
                    net.minecraft.core.BlockPos center,
                    double radius,
                    ContestSpecies species,
                    java.util.UUID preferOwner,
                    java.util.Set<java.util.UUID> excludedIds) {
                var targetSpecies = toAnimalSpecies(species);
                var box = new net.minecraft.world.phys.AABB(center).inflate(radius);
                var candidates = level.getEntitiesOfClass(
                        net.minecraft.world.entity.LivingEntity.class, box, entity ->
                                entity.isAlive()
                                        && (excludedIds == null || !excludedIds.contains(entity.getUUID()))
                                        && harvestfestival.animals.AnimalContent.isManaged(entity)
                                        && harvestfestival.animals.AnimalSpecies.resolveForEntity(entity)
                                                .map(targetSpecies::equals).orElse(false));
                net.minecraft.world.entity.LivingEntity bestOwned = null;
                double bestOwnedDist = Double.MAX_VALUE;
                net.minecraft.world.entity.LivingEntity bestAny = null;
                double bestAnyDist = Double.MAX_VALUE;
                for (var entity : candidates) {
                    double dist = entity.distanceToSqr(center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D);
                    if (dist < bestAnyDist) {
                        bestAnyDist = dist;
                        bestAny = entity;
                    }
                    if (preferOwner != null) {
                        var ownerOpt = harvestfestival.animals.AnimalContent.getStats(entity).owner();
                        if (ownerOpt.isPresent() && ownerOpt.get().equals(preferOwner) && dist < bestOwnedDist) {
                            bestOwnedDist = dist;
                            bestOwned = entity;
                        }
                    }
                }
                var chosen = bestOwned != null ? bestOwned : bestAny;
                return chosen != null ? java.util.Optional.of(toSnapshot(chosen)) : java.util.Optional.empty();
            }

            @Override
            public java.util.Optional<ContestAnimalSnapshot> inspectManagedAnimal(
                    net.minecraft.server.level.ServerLevel level,
                    java.util.UUID entityId,
                    ContestSpecies species) {
                if (level == null || entityId == null) {
                    return java.util.Optional.empty();
                }
                var entity = level.getEntity(entityId);
                if (entity == null || !entity.isAlive() || !harvestfestival.animals.AnimalContent.isManaged(entity)) {
                    return java.util.Optional.empty();
                }
                var targetSpecies = toAnimalSpecies(species);
                boolean match = harvestfestival.animals.AnimalSpecies.resolveForEntity(entity)
                        .map(targetSpecies::equals).orElse(false);
                return match ? java.util.Optional.of(toSnapshot(entity)) : java.util.Optional.empty();
            }

            @Override
            public java.util.Optional<java.util.UUID> spawnTemporaryContestAnimal(
                    net.minecraft.server.level.ServerLevel level,
                    net.minecraft.core.BlockPos pos,
                    ContestSpecies species,
                    String customName,
                    int randomHappiness) {
                var targetSpecies = toAnimalSpecies(species);
                net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type =
                        switch (species) {
                            case CHICKEN -> harvestfestival.animals.AnimalContent.CHICKEN.get();
                            case COW -> harvestfestival.animals.AnimalContent.COW.get();
                            case SHEEP -> harvestfestival.animals.AnimalContent.SHEEP.get();
                        };
                var entity = type.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
                if (entity == null) {
                    return java.util.Optional.empty();
                }
                entity.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
                entity.setCustomName(net.minecraft.network.chat.Component.literal(customName));
                entity.setInvulnerable(true);
                var stats = harvestfestival.animals.AnimalStats.createDefault(targetSpecies, null)
                        .affectHappiness(randomHappiness).stats()
                        .recordProduced(harvestfestival.animals.AnimalStats.MAX_PRODUCTS_PER_DAY)
                        .markDead();
                harvestfestival.animals.AnimalContent.setStats(entity, stats);
                if (!level.addFreshEntity(entity)) {
                    return java.util.Optional.empty();
                }
                return java.util.Optional.of(entity.getUUID());
            }

            @Override
            public void discardContestEntity(
                    net.minecraft.server.level.ServerLevel level, java.util.UUID entityId) {
                if (level == null || entityId == null) {
                    return;
                }
                var entity = level.getEntity(entityId);
                if (entity != null) {
                    entity.discard();
                }
            }

            @Override
            public void rewardContestAnimal(
                    net.minecraft.server.level.ServerLevel level,
                    java.util.UUID entityId,
                    int happinessBonus,
                    boolean markGolden) {
                if (level == null || entityId == null) {
                    return;
                }
                var entity = level.getEntity(entityId);
                if (entity != null && harvestfestival.animals.AnimalContent.isManaged(entity)) {
                    var stats = harvestfestival.animals.AnimalContent.getStats(entity)
                            .affectHappiness(happinessBonus).stats();
                    if (markGolden) {
                        stats = stats.withGolden();
                    }
                    harvestfestival.animals.AnimalContent.setStats(entity, stats);
                }
            }

            @Override
            public net.minecraft.world.item.ItemStack createSizeableReward(
                    ContestSpecies species, harvestfestival.core.SizeableSize size, int count) {
                var item = switch (species) {
                    case CHICKEN -> harvestfestival.animals.AnimalContent.EGG.get();
                    case COW -> harvestfestival.animals.AnimalContent.MILK.get();
                    case SHEEP -> harvestfestival.animals.AnimalContent.WOOL.get();
                };
                return harvestfestival.core.SizeableContract.withSize(
                        new net.minecraft.world.item.ItemStack(item, Math.max(1, count)), size);
            }

            private java.util.Optional<DailyQuestInstance> toInstance(
                    harvestfestival.town.TownDailyQuestData.Entry entry) {
                return DailyQuestType.fromId(entry.questType()).map(type -> new DailyQuestInstance(
                        type, entry.targetAmount(), entry.progress(),
                        entry.wood(), entry.silver(), entry.targetId(), entry.generatedDay()));
            }

            private harvestfestival.town.TownDailyQuestData.Entry toStored(DailyQuestInstance inst) {
                return new harvestfestival.town.TownDailyQuestData.Entry(
                        inst.type().id(), inst.targetAmount(), inst.progress(),
                        inst.wood(), inst.silver(), inst.targetId(), inst.generatedDay());
            }
        };
    }
}
