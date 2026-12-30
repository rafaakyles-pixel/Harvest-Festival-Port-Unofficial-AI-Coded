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
        harvestfestival.quests.PlayerQuests.register(modBus);
        harvestfestival.quests.PlayerToolOrders.register(modBus);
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
        NeoForge.EVENT_BUS.addListener(harvestfestival.calendar.FestivalData::onNewDay);
        NeoForge.EVENT_BUS.addListener(harvestfestival.calendar.command.FestivalCommands::register);
        LOGGER.info("Harvest Festival loaded with persistent player gold and the world calendar.");
    }
}
