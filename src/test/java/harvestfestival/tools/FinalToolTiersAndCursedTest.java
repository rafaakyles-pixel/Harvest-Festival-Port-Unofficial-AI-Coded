package harvestfestival.tools;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.serialization.JsonOps;
import harvestfestival.core.HfCommonConfig;
import harvestfestival.core.HfTags;
import harvestfestival.crops.CropTestSupport;
import io.netty.buffer.Unpooled;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.RegistryOps;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Tests for Fatia 50-A: final tool tiers, hoe_sides, cursed effect, /hf tool, tags, assets, and lang. */
class FinalToolTiersAndCursedTest {
    @TempDir Path directory;

    @Test
    void allEightToolTiersHaveExactLevelsStatsAreasAndHelpers() {
        List<ToolTier> tiers = List.of(ToolTier.values());
        assertEquals(8, tiers.size());
        assertEquals(List.of(0, 1, 2, 3, 4, 5, 5, 6), tiers.stream().map(ToolTier::toolLevel).toList());
        assertEquals(List.of(0, 1, 2, 3, 4, 5, 5, 6), tiers.stream().map(ToolTier::chargeLimit).toList());
        assertEquals(List.of(128, 256, 768, 1152, 3456, 6912, 6912, 13824), tiers.stream().map(ToolTier::durability).toList());
        assertEquals(List.of(3.0F, 2.5F, 2.0F, 2.0F, 1.5F, 25.0F, 1.0F, 0.5F), tiers.stream().map(ToolTier::effort).toList());
        assertEquals(List.of(3.0F, 1.25F, 0.333F, 0.222F, 0.055F, 25.0F, 0.02F, 0.005F), tiers.stream().map(ToolTier::smashingEffort).toList());
        assertEquals(List.of(
                0.39215682745098D, 0.196078431372549D, 0.130718954248366D, 0.130718954248366D,
                0.0980392156862745D, 0.0784313725490196D, 0.0784313725490196D, 0.0392156862745098D),
                tiers.stream().map(ToolTier::levelIncrease).toList());
        assertEquals(List.of(1.5F, 2.5F, 4.0F, 7.0F, 10.0F, 15.0F, 15.0F, 20.0F), tiers.stream().map(ToolTier::efficiency).toList());
        assertEquals(List.of(0, 1, 2, 3, 5, 11, 11, 17), tiers.stream().map(ToolTier::hoeFront).toList());
        assertEquals(List.of(0, 0, 0, 0, 0, 1, 1, 2), tiers.stream().map(ToolTier::hoeSides).toList());
        assertEquals(List.of(0, 0, 2, 2, 2, 5, 5, 11), tiers.stream().map(ToolTier::waterFront).toList());
        assertEquals(List.of(0, 1, 1, 2, 3, 6, 6, 10), tiers.stream().map(ToolTier::waterSides).toList());
        assertEquals(List.of(0, 0, 1, 2, 4, 8, 8, 14), tiers.stream().map(ToolTier::sickleFront).toList());
        assertEquals(List.of(0, 1, 1, 1, 2, 4, 4, 7), tiers.stream().map(ToolTier::sickleSides).toList());
        assertEquals(List.of(0, 1, 2, 3, 5, 7, 7, 15), tiers.stream().map(ToolTier::smashFront).toList());
        assertEquals(List.of(0, 0, 0, 1, 1, 1, 1, 1), tiers.stream().map(ToolTier::hammerWidthHeight).toList());
        assertEquals(List.of(0, 0, 2, 0, 2, 5, 5, 11), tiers.stream().map(ToolTier::hammerDepth).toList());
        assertEquals(List.of(6.0F, 8.0F, 8.0F, 8.0F, 8.0F, 8.0F, 8.0F, 8.0F), tiers.stream().map(ToolTier::axeDamage).toList());
        assertEquals(List.of(-3.2F, -3.1F, -3.1F, -3.0F, -3.0F, -2.9F, -2.9F, -2.8F), tiers.stream().map(ToolTier::axeSpeed).toList());
        assertEquals(List.of(3.0F, 3.5F, 4.0F, 4.5F, 5.0F, 5.5F, 5.5F, 6.0F), tiers.stream().map(ToolTier::hammerDamage).toList());
        assertEquals(List.of(-3.0F, -3.0F, -3.0F, -3.0F, -3.0F, -3.0F, -3.0F, -3.0F), tiers.stream().map(ToolTier::hammerSpeed).toList());
        assertEquals(List.of(7, 6, 5, 4, 3, 2, 2, 1), tiers.stream().map(ToolTier::axeTreeHits).toList());

        // forChargeLevel decoupling from ordinal
        assertEquals(ToolTier.BASIC, ToolTier.forChargeLevel(0));
        assertEquals(ToolTier.COPPER, ToolTier.forChargeLevel(1));
        assertEquals(ToolTier.SILVER, ToolTier.forChargeLevel(2));
        assertEquals(ToolTier.GOLD, ToolTier.forChargeLevel(3));
        assertEquals(ToolTier.MYSTRIL, ToolTier.forChargeLevel(4));
        assertEquals(ToolTier.CURSED, ToolTier.forChargeLevel(5));
        assertEquals(ToolTier.MYTHIC, ToolTier.forChargeLevel(6));
        assertThrows(IllegalArgumentException.class, () -> ToolTier.forChargeLevel(-1));
        assertThrows(IllegalArgumentException.class, () -> ToolTier.forChargeLevel(7));

        // CURSED and BLESSED share toolLevel 5; MYTHIC is 6
        assertTrue(ToolTier.CURSED.isAtLeast(ToolTier.BLESSED));
        assertTrue(ToolTier.BLESSED.isAtLeast(ToolTier.CURSED));
        assertTrue(ToolTier.MYTHIC.isAtLeast(ToolTier.CURSED));
        assertFalse(ToolTier.BLESSED.isAtLeast(ToolTier.MYTHIC));
        assertFalse(ToolTier.MYSTRIL.isAtLeast(ToolTier.CURSED));
    }

    @Test
    void finalTierAreasAndHoeWireframeWorkInAllFourDirections() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var rules = new ToolActionRules();
            rules.apply(rules.prepare(fixture.manager, null), fixture.manager, null);
            BlockPos anchor = new BlockPos(10, 64, 20);

            for (Direction dir : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)) {
                // Hoe 3x12 (cursed/blessed) and 5x18 (mythic)
                List<BlockPos> cursedHoe = ToolArea.positions(anchor, dir, ToolAction.HOE, ToolTier.CURSED);
                List<BlockPos> blessedHoe = ToolArea.positions(anchor, dir, ToolAction.HOE, ToolTier.BLESSED);
                List<BlockPos> mythicHoe = ToolArea.positions(anchor, dir, ToolAction.HOE, ToolTier.MYTHIC);
                assertEquals(36, cursedHoe.size());
                assertEquals(cursedHoe, blessedHoe);
                assertEquals(90, mythicHoe.size());
                assertTrue(cursedHoe.contains(anchor.relative(dir, 11).relative(dir.getClockWise(), 1)));
                assertTrue(cursedHoe.contains(anchor.relative(dir, 11).relative(dir.getCounterClockWise(), 1)));
                assertFalse(cursedHoe.contains(anchor.relative(dir, 12)));
                assertTrue(mythicHoe.contains(anchor.relative(dir, 17).relative(dir.getClockWise(), 2)));
                assertTrue(mythicHoe.contains(anchor.relative(dir, 17).relative(dir.getCounterClockWise(), 2)));
                assertFalse(mythicHoe.contains(anchor.relative(dir, 18)));

                // Hoe wireframe matches 3x12 and 5x18 exactly
                Map<BlockPos, BlockState> world = new HashMap<>();
                for (BlockPos p : mythicHoe) {
                    world.put(p, Blocks.DIRT.defaultBlockState());
                }
                ToolAreaPreview.BlockView view = mapView(world);
                ItemStack hoeBlessed = new ItemStack(ToolContent.HOE_BLESSED.get());
                hoeBlessed.set(ToolContent.FARM_TOOL_STATE.get(), new FarmToolState(0, 5, false));
                assertEquals(cursedHoe, ToolAreaPreview.compute(
                        hoeBlessed, anchor, Direction.UP, dir, false, false, 0, false, view, rules.rules()).targets());
                ItemStack hoeMythic = new ItemStack(ToolContent.HOE_MYTHIC.get());
                hoeMythic.set(ToolContent.FARM_TOOL_STATE.get(), new FarmToolState(0, 6, false));
                assertEquals(mythicHoe, ToolAreaPreview.compute(
                        hoeMythic, anchor, Direction.UP, dir, false, false, 0, false, view, rules.rules()).targets());

                // Watering can: 13x6x2=156 (cursed/blessed), 21x12x2=504 (mythic)
                assertEquals(156, ToolArea.positions(anchor, dir, ToolAction.WATER, ToolTier.CURSED).size());
                assertEquals(156, ToolArea.positions(anchor, dir, ToolAction.WATER, ToolTier.BLESSED).size());
                assertEquals(504, ToolArea.positions(anchor, dir, ToolAction.WATER, ToolTier.MYTHIC).size());

                // Sickle: 9x9=81 (cursed/blessed), 15x15=225 (mythic)
                assertEquals(81, SickleArea.positions(anchor, dir, ToolTier.CURSED).size());
                assertEquals(81, SickleArea.positions(anchor, dir, ToolTier.BLESSED).size());
                assertEquals(225, SickleArea.positions(anchor, dir, ToolTier.MYTHIC).size());
            }

            // Smashing area: 15x15=225 (cursed/blessed), 31x31=961 (mythic)
            assertEquals(225, SmashingArea.positions(anchor, ToolTier.CURSED).size());
            assertEquals(225, SmashingArea.positions(anchor, ToolTier.BLESSED).size());
            assertEquals(961, SmashingArea.positions(anchor, ToolTier.MYTHIC).size());

            // Hammer 3D: 3x3x6=54 (cursed/blessed), 3x3x12=108 (mythic)
            assertEquals(54, HammerArea.positions(anchor, Direction.NORTH, Direction.SOUTH, ToolTier.CURSED).size());
            assertEquals(54, HammerArea.positions(anchor, Direction.NORTH, Direction.SOUTH, ToolTier.BLESSED).size());
            assertEquals(108, HammerArea.positions(anchor, Direction.NORTH, Direction.SOUTH, ToolTier.MYTHIC).size());

            // Tooltips display 3x12 and 5x18 for hoe and 3x3x6 / 3x3x12 for hammer
            List<Component> cursedHoeTip = ToolTooltipFormatter.formatHoe(
                    ToolTier.CURSED, new FarmToolState(0, 5, false), true);
            var cursedArea = assertInstanceOf(TranslatableContents.class, cursedHoeTip.get(2).getContents());
            assertEquals(3, cursedArea.getArgs()[0]);
            assertEquals(12, cursedArea.getArgs()[1]);

            List<Component> mythicHoeTip = ToolTooltipFormatter.formatHoe(
                    ToolTier.MYTHIC, new FarmToolState(0, 6, false), true);
            var mythicArea = assertInstanceOf(TranslatableContents.class, mythicHoeTip.get(2).getContents());
            assertEquals(5, mythicArea.getArgs()[0]);
            assertEquals(18, mythicArea.getArgs()[1]);

            List<Component> mythicHammerTip = ToolTooltipFormatter.formatHammer(
                    ToolTier.MYTHIC, FarmToolState.NEW, true);
            var dims = assertInstanceOf(TranslatableContents.class, mythicHammerTip.get(3).getContents());
            assertEquals(3, dims.getArgs()[0]);
            assertEquals(3, dims.getArgs()[1]);
            assertEquals(12, dims.getArgs()[2]);

            // Singular vs plural tree-felling tooltip
            List<Component> mythicAxeTip = ToolTooltipFormatter.formatAxe(
                    ToolTier.MYTHIC, FarmToolState.NEW, true);
            assertEquals("tooltip.harvestfestival.axe.chops_one",
                    assertInstanceOf(TranslatableContents.class, mythicAxeTip.get(3).getContents()).getKey());
            List<Component> blessedAxeTip = ToolTooltipFormatter.formatAxe(
                    ToolTier.BLESSED, FarmToolState.NEW, true);
            var blessedChops = assertInstanceOf(TranslatableContents.class, blessedAxeTip.get(3).getContents());
            assertEquals("tooltip.harvestfestival.axe.chops", blessedChops.getKey());
            assertEquals(2, blessedChops.getArgs()[0]);

            // Smash drop location config and resolver
            try {
                assertEquals(HfCommonConfig.SmashDropLocation.ANCHOR, HfCommonConfig.smashDropLocation());
                BlockPos brokenPos = new BlockPos(1, 2, 3);
                BlockPos anchorPos = new BlockPos(4, 5, 6);
                BlockPos playerPos = new BlockPos(7, 8, 9);
                assertEquals(anchorPos, SmashingArea.resolveDropPos(HfCommonConfig.smashDropLocation(), brokenPos, anchorPos, playerPos));
                HfCommonConfig.setSmashDropLocationForTest(HfCommonConfig.SmashDropLocation.PLAYER);
                assertEquals(playerPos, SmashingArea.resolveDropPos(HfCommonConfig.smashDropLocation(), brokenPos, anchorPos, playerPos));
                HfCommonConfig.setSmashDropLocationForTest(HfCommonConfig.SmashDropLocation.BLOCK);
                assertEquals(brokenPos, SmashingArea.resolveDropPos(HfCommonConfig.smashDropLocation(), brokenPos, anchorPos, playerPos));
            } finally {
                HfCommonConfig.resetForTest();
            }
        }
    }

    @Test
    void farmToolAndSickleStatesSupportChargeUpToSixWithBackwardCompatibility() {
        var registryOps = RegistryOps.create(NbtOps.INSTANCE, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        for (int charge = 0; charge <= ToolTier.MAX_CHARGE; charge++) {
            FarmToolState f = new FarmToolState(55.5, charge, false);
            assertEquals(f, FarmToolState.CODEC.parse(JsonOps.INSTANCE,
                    FarmToolState.CODEC.encodeStart(JsonOps.INSTANCE, f).getOrThrow()).getOrThrow());
            assertEquals(f, FarmToolState.CODEC.parse(registryOps,
                    FarmToolState.CODEC.encodeStart(registryOps, f).getOrThrow()).getOrThrow());
            var buf = Unpooled.buffer();
            try {
                var net = ByteBufCodecs.fromCodec(FarmToolState.CODEC);
                net.encode(buf, f);
                assertEquals(f, net.decode(buf));
            } finally {
                buf.release();
            }

            SickleState s = new SickleState(77.25, charge, false);
            assertEquals(s, SickleState.CODEC.parse(JsonOps.INSTANCE,
                    SickleState.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow()).getOrThrow());
            assertEquals(s, SickleState.CODEC.parse(registryOps,
                    SickleState.CODEC.encodeStart(registryOps, s).getOrThrow()).getOrThrow());
            assertEquals(charge <= 4, f.validFor(ToolTier.MYSTRIL));
            assertEquals(charge <= 5, f.validFor(ToolTier.CURSED));
            assertEquals(charge <= 5, f.validFor(ToolTier.BLESSED));
            assertTrue(f.validFor(ToolTier.MYTHIC));
            assertEquals(charge <= 4, s.validFor(ToolTier.MYSTRIL));
            assertEquals(charge <= 5, s.validFor(ToolTier.CURSED));
            assertEquals(charge <= 5, s.validFor(ToolTier.BLESSED));
            assertTrue(s.validFor(ToolTier.MYTHIC));
        }

        // Reject out-of-range charge 7 and -1
        assertEquals(FarmToolState.INVALID, FarmToolState.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"level\":10,\"charge\":7}")).getOrThrow());
        assertEquals(FarmToolState.INVALID, FarmToolState.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"level\":10,\"charge\":-1}")).getOrThrow());
        assertEquals(SickleState.INVALID, SickleState.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"level\":10,\"charge\":7}")).getOrThrow());
        assertEquals(SickleState.INVALID, SickleState.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"level\":10,\"charge\":-1}")).getOrThrow());

        // Legacy sickle without charge still decodes to 0
        assertEquals(new SickleState(42.0, 0, false), SickleState.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"level\":42.0}")).getOrThrow());
    }

    @Test
    void cursedEffectMatchesOriginalModifiersAndDistinctInventoryAmplifiers() {
        var cursed = ToolEffects.CURSED.get();
        assertEquals(MobEffectCategory.HARMFUL, cursed.getCategory());
        assertEquals(0x660000, cursed.getColor());

        Map<Object, AttributeModifier> mods = new HashMap<>();
        cursed.createModifiers(0, mods::put);
        assertEquals(3, mods.size());
        assertEquals(-0.33D, mods.get(Attributes.MAX_HEALTH).amount(), 1e-12);
        assertEquals(AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, mods.get(Attributes.MAX_HEALTH).operation());
        assertEquals(-0.03000000596046448D, mods.get(Attributes.MOVEMENT_SPEED).amount(), 1e-15);
        assertEquals(AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, mods.get(Attributes.MOVEMENT_SPEED).operation());
        assertEquals(-0.20000000596046448D, mods.get(Attributes.ATTACK_DAMAGE).amount(), 1e-15);
        assertEquals(AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, mods.get(Attributes.ATTACK_DAMAGE).operation());

        // Codec round-trip preserves amplifier and duration
        var ops = RegistryOps.create(NbtOps.INSTANCE, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        var instance = new MobEffectInstance(ToolEffects.CURSED, ToolEffortEvents.CURSED_DURATION_TICKS, 2, true, false, true);
        var copy = MobEffectInstance.CODEC.parse(ops, MobEffectInstance.CODEC.encodeStart(ops, instance).getOrThrow()).getOrThrow();
        assertEquals(ToolEffects.CURSED, copy.getEffect());
        assertEquals(205, copy.getDuration());
        assertEquals(2, copy.getAmplifier());
        assertTrue(copy.isAmbient());
        assertFalse(copy.isVisible());
        assertTrue(copy.showIcon());

        // Distinct cursed counting & amplifier I..III (0..2)
        CropTestSupport.bindItems();
        assertEquals(-1, ToolEffortEvents.cursedAmplifier(List.of()));
        assertEquals(-1, ToolEffortEvents.cursedAmplifier(List.of(
                new ItemStack(ToolContent.HOE_BLESSED.get()),
                new ItemStack(ToolContent.AXE_MYTHIC.get()),
                new ItemStack(Items.STONE))));
        // Duplicate same cursed tool counts once (level I -> amp 0)
        assertEquals(0, ToolEffortEvents.cursedAmplifier(List.of(
                new ItemStack(ToolContent.HOE_CURSED.get()),
                new ItemStack(ToolContent.HOE_CURSED.get()))));
        // 2 distinct -> amp 1 (II)
        assertEquals(1, ToolEffortEvents.cursedAmplifier(List.of(
                new ItemStack(ToolContent.HOE_CURSED.get()),
                new ItemStack(ToolContent.AXE_CURSED.get()))));
        // 3 distinct -> amp 2 (III)
        assertEquals(2, ToolEffortEvents.cursedAmplifier(List.of(
                new ItemStack(ToolContent.HOE_CURSED.get()),
                new ItemStack(ToolContent.AXE_CURSED.get()),
                new ItemStack(ToolContent.HAMMER_CURSED.get()))));
        // 5 distinct caps at amp 2 (III)
        assertEquals(2, ToolEffortEvents.cursedAmplifier(List.of(
                new ItemStack(ToolContent.HOE_CURSED.get()),
                new ItemStack(ToolContent.AXE_CURSED.get()),
                new ItemStack(ToolContent.HAMMER_CURSED.get()),
                new ItemStack(ToolContent.WATERING_CAN_CURSED.get()),
                new ItemStack(ToolContent.SICKLE_CURSED.get()))));
    }

    @Test
    void toolCommandTreeAndHeldToolApplicationFollowOriginalRules() {
        CropTestSupport.bindItems();
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        dispatcher.register(ToolCommands.buildCommand());

        var hfNode = dispatcher.getRoot().getChild("hf");
        assertNotNull(hfNode);
        var toolNode = hfNode.getChild("tool");
        assertNotNull(toolNode);
        assertNotNull(toolNode.getChild("value").getCommand());
        assertNotNull(toolNode.getChild("player").getChild("value").getCommand());
        assertThrows(NullPointerException.class, () -> toolNode.getRequirement().test(null));

        // Offhand takes priority over mainhand
        ItemStack offhand = new ItemStack(ToolContent.HOE_MYTHIC.get());
        offhand.set(ToolContent.FARM_TOOL_STATE.get(), new FarmToolState(10.0, 4, false));
        offhand.setDamageValue(12);
        ItemStack mainHand = new ItemStack(ToolContent.SICKLE_BLESSED.get());
        mainHand.set(ToolContent.SICKLE_STATE.get(), new SickleState(5.0, 3, false));
        ItemStack chosen = ToolCommands.applyToHeldTools(offhand, mainHand, 87.5);
        assertSame(offhand, chosen);
        assertEquals(new FarmToolState(87.5, 4, false), FarmToolState.get(offhand));
        assertEquals(12, offhand.getDamageValue());
        assertEquals(5.0, SickleState.get(mainHand).level());

        // Falls back to mainhand when offhand is non-HF
        ItemStack updatedMain = ToolCommands.applyToHeldTools(new ItemStack(Items.STONE), mainHand, 100.0);
        assertSame(mainHand, updatedMain);
        assertEquals(new SickleState(100.0, 3, false), SickleState.get(mainHand));

        // Works across all 5 tool families and preserves water/damage/charge
        ItemStack can = new ItemStack(ToolContent.WATERING_CAN_CURSED.get());
        WateringCanState.fill(can);
        assertTrue(ToolCommands.setToolLevel(can, 64.0));
        assertEquals(64.0, FarmToolState.get(can).level());
        assertEquals(WateringCanState.CAPACITY, WateringCanState.get(can).water());

        ItemStack axe = new ItemStack(ToolContent.AXE_BLESSED.get());
        assertTrue(ToolCommands.setToolLevel(axe, 42.0));
        assertEquals(42.0, FarmToolState.get(axe).level());

        ItemStack hammer = new ItemStack(ToolContent.HAMMER_MYTHIC.get());
        assertTrue(ToolCommands.setToolLevel(hammer, 0.0));
        assertEquals(0.0, FarmToolState.get(hammer).level());

        // Rejects out-of-range, NaN, invalid state, and non-HF items
        assertFalse(ToolCommands.setToolLevel(axe, -0.1));
        assertFalse(ToolCommands.setToolLevel(axe, 100.1));
        assertFalse(ToolCommands.setToolLevel(axe, Double.NaN));
        assertFalse(ToolCommands.setToolLevel(axe, Double.POSITIVE_INFINITY));
        assertFalse(ToolCommands.setToolLevel(new ItemStack(Items.IRON_PICKAXE), 50.0));
        assertFalse(ToolCommands.setToolLevel(ItemStack.EMPTY, 50.0));

        ItemStack corrupt = new ItemStack(ToolContent.HOE_CURSED.get());
        corrupt.set(ToolContent.FARM_TOOL_STATE.get(), FarmToolState.INVALID);
        assertFalse(ToolCommands.setToolLevel(corrupt, 50.0));
        assertTrue(ToolCommands.applyToHeldTools(new ItemStack(Items.STONE), new ItemStack(Items.STONE), 50.0).isEmpty());
    }

    @Test
    void allFifteenFinalToolsHaveMitTexturesModelsTagsAndTranslations() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            Path root = findProjectRoot();
            Path refTools = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival/textures/items/tools");
            Path portAssets = root.resolve("src/main/resources/assets/harvestfestival");
            Path portTools = portAssets.resolve("textures/item/tools");
            MessageDigest sha = MessageDigest.getInstance("SHA-256");

            record Spec(String id, String tex, String parent, Item item, ToolTier tier) {}
            List<Spec> specs = List.of(
                    new Spec("hoe_cursed", "hoe_cursed", "minecraft:item/handheld", ToolContent.HOE_CURSED.get(), ToolTier.CURSED),
                    new Spec("hoe_blessed", "hoe_blessed", "minecraft:item/handheld", ToolContent.HOE_BLESSED.get(), ToolTier.BLESSED),
                    new Spec("hoe_mythic", "hoe_mythic", "minecraft:item/handheld", ToolContent.HOE_MYTHIC.get(), ToolTier.MYTHIC),
                    new Spec("watering_can_cursed", "wateringcan_cursed", "minecraft:item/generated", ToolContent.WATERING_CAN_CURSED.get(), ToolTier.CURSED),
                    new Spec("watering_can_blessed", "wateringcan_blessed", "minecraft:item/generated", ToolContent.WATERING_CAN_BLESSED.get(), ToolTier.BLESSED),
                    new Spec("watering_can_mythic", "wateringcan_mythic", "minecraft:item/generated", ToolContent.WATERING_CAN_MYTHIC.get(), ToolTier.MYTHIC),
                    new Spec("sickle_cursed", "sickle_cursed", "harvestfestival:item/handheld_rotated", ToolContent.SICKLE_CURSED.get(), ToolTier.CURSED),
                    new Spec("sickle_blessed", "sickle_blessed", "harvestfestival:item/handheld_rotated", ToolContent.SICKLE_BLESSED.get(), ToolTier.BLESSED),
                    new Spec("sickle_mythic", "sickle_mythic", "harvestfestival:item/handheld_rotated", ToolContent.SICKLE_MYTHIC.get(), ToolTier.MYTHIC),
                    new Spec("axe_cursed", "axe_cursed", "minecraft:item/handheld", ToolContent.AXE_CURSED.get(), ToolTier.CURSED),
                    new Spec("axe_blessed", "axe_blessed", "minecraft:item/handheld", ToolContent.AXE_BLESSED.get(), ToolTier.BLESSED),
                    new Spec("axe_mythic", "axe_mythic", "minecraft:item/handheld", ToolContent.AXE_MYTHIC.get(), ToolTier.MYTHIC),
                    new Spec("hammer_cursed", "hammer_cursed", "minecraft:item/handheld", ToolContent.HAMMER_CURSED.get(), ToolTier.CURSED),
                    new Spec("hammer_blessed", "hammer_blessed", "minecraft:item/handheld", ToolContent.HAMMER_BLESSED.get(), ToolTier.BLESSED),
                    new Spec("hammer_mythic", "hammer_mythic", "minecraft:item/handheld", ToolContent.HAMMER_MYTHIC.get(), ToolTier.MYTHIC));

            JsonObject en = readJson(portAssets.resolve("lang/en_us.json"));
            JsonObject pt = readJson(portAssets.resolve("lang/pt_br.json"));

            for (Spec s : specs) {
                assertEquals(s.tier(), ToolContent.tierOf(new ItemStack(s.item())));
                // SHA-256 + 16x16 PNG
                Path origPng = refTools.resolve(s.tex() + ".png");
                Path portPng = portTools.resolve(s.tex() + ".png");
                assertTrue(Files.isRegularFile(origPng), "Missing ref PNG " + origPng);
                assertTrue(Files.isRegularFile(portPng), "Missing port PNG " + portPng);
                BufferedImage img = ImageIO.read(portPng.toFile());
                assertEquals(16, img.getWidth());
                assertEquals(16, img.getHeight());
                assertEquals(
                        HexFormat.of().formatHex(sha.digest(Files.readAllBytes(origPng))),
                        HexFormat.of().formatHex(sha.digest(Files.readAllBytes(portPng))),
                        "SHA-256 mismatch for " + s.tex());

                // items/*.json & models/item/*.json
                JsonObject itemDef = readJson(portAssets.resolve("items/" + s.id() + ".json"));
                assertEquals("harvestfestival:item/" + s.id(), itemDef.getAsJsonObject("model").get("model").getAsString());
                JsonObject model = readJson(portAssets.resolve("models/item/" + s.id() + ".json"));
                assertEquals(s.parent(), model.get("parent").getAsString());
                assertEquals("harvestfestival:item/tools/" + s.tex(),
                        model.getAsJsonObject("textures").get("layer0").getAsString());

                // Translations
                String langKey = "item.harvestfestival." + s.id();
                assertTrue(en.has(langKey) && !en.get(langKey).getAsString().isBlank(), "Missing en_us " + langKey);
                assertTrue(pt.has(langKey) && !pt.get(langKey).getAsString().isBlank(), "Missing pt_br " + langKey);

                // Tags
                var hoesTag = net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.ITEM,
                        net.minecraft.resources.Identifier.parse("harvestfestival:hoes"));
                var wateringCansTag = net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.ITEM,
                        net.minecraft.resources.Identifier.parse("harvestfestival:watering_cans"));
                ItemStack stack = new ItemStack(s.item());
                if (s.id().startsWith("hoe_")) {
                    assertTrue(stack.is(hoesTag));
                    assertTrue(stack.is(ItemTags.HOES));
                } else if (s.id().startsWith("watering_can_")) {
                    assertTrue(stack.is(wateringCansTag));
                } else if (s.id().startsWith("sickle_")) {
                    assertTrue(stack.is(HfTags.SICKLES));
                } else if (s.id().startsWith("axe_")) {
                    assertTrue(stack.is(HfTags.AXES));
                    assertTrue(stack.is(ItemTags.AXES));
                } else if (s.id().startsWith("hammer_")) {
                    assertTrue(stack.is(HfTags.HAMMERS));
                    assertTrue(stack.is(ItemTags.PICKAXES));
                }
            }

            // Extra lang keys
            for (String key : List.of(
                    "harvestfestival.tool.tier.cursed",
                    "harvestfestival.tool.tier.blessed",
                    "harvestfestival.tool.tier.mythic",
                    "effect.harvestfestival.cursed",
                    "commands.harvestfestival.tool.set",
                    "commands.harvestfestival.tool.no_tool",
                    "tooltip.harvestfestival.axe.chops_one",
                    "harvestfestival.configuration.section.harvestfestival.common.toml",
                    "harvestfestival.configuration.section.harvestfestival.common.toml.title",
                    "harvestfestival.configuration.tools.smashDropLocation",
                    "harvestfestival.configuration.tools.smashDropLocation.tooltip")) {
                assertTrue(en.has(key) && !en.get(key).getAsString().isBlank(), "Missing en_us " + key);
                assertTrue(pt.has(key) && !pt.get(key).getAsString().isBlank(), "Missing pt_br " + key);
            }

            // Verify cursed mob effect icon 18x18 pixel-by-pixel against potions.png (36, 198, 18, 18)
            BufferedImage sheet = ImageIO.read(root.resolve(
                    "reference/original-1.12.2/src/main/resources/assets/harvestfestival/textures/gui/potions.png").toFile());
            BufferedImage cursedIcon = ImageIO.read(portAssets.resolve("textures/mob_effect/cursed.png").toFile());
            assertNotNull(cursedIcon);
            assertEquals(18, cursedIcon.getWidth());
            assertEquals(18, cursedIcon.getHeight());
            for (int y = 0; y < 18; y++) {
                for (int x = 0; x < 18; x++) {
                    assertEquals(sheet.getRGB(36 + x, 198 + y), cursedIcon.getRGB(x, y),
                            "Pixel mismatch at (" + x + "," + y + ")");
                }
            }
        }
    }

    private static ToolAreaPreview.BlockView mapView(Map<BlockPos, BlockState> map) {
        return new ToolAreaPreview.BlockView() {
            @Override public boolean hasChunkAt(BlockPos pos) { return true; }
            @Override public BlockState stateAt(BlockPos pos) { return map.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
            @Override public boolean isEmptyAt(BlockPos pos) { return stateAt(pos).isAir(); }
        };
    }

    private static JsonObject readJson(Path path) throws Exception {
        try (var reader = new InputStreamReader(Files.newInputStream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("src/main/java/harvestfestival"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        fail("Could not locate project root");
        return null;
    }
}
