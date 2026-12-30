package harvestfestival.tools;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Bundled item definitions, loaded equally on both sides before item registration (not reloadable rules). */
public enum ToolTier {
    BASIC(0), COPPER(1), SILVER(2), GOLD(3), MYSTRIL(4), CURSED(5), BLESSED(5), MYTHIC(6);

    public static final int MAX_CHARGE = 6;

    private final int toolLevel;
    private final Definition definition;

    ToolTier(int toolLevel) {
        this.toolLevel = toolLevel;
        this.definition = Definitions.read(name().toLowerCase(Locale.ROOT));
    }

    public int toolLevel() { return toolLevel; }
    public int chargeLimit() { return toolLevel; }
    public int durability() { return definition.durability; }
    public float effort() { return definition.effort; }
    public double levelIncrease() { return definition.levelIncrease; }
    public int hoeFront() { return definition.hoeFront; }
    public int hoeSides() { return definition.hoeSides; }
    public int waterFront() { return definition.waterFront; }
    public int waterSides() { return definition.waterSides; }
    public int sickleFront() { return definition.sickleFront; }
    public int sickleSides() { return definition.sickleSides; }
    public float smashingEffort() { return definition.smashingEffort; }
    public int smashFront() { return definition.smashFront; }
    public float efficiency() { return definition.efficiency; }
    public int hammerWidthHeight() { return definition.hammerWidthHeight; }
    public int hammerDepth() { return definition.hammerDepth; }
    public float axeDamage() { return definition.axeDamage; }
    public float axeSpeed() { return definition.axeSpeed; }
    public float hammerDamage() { return definition.hammerDamage; }
    public float hammerSpeed() { return definition.hammerSpeed; }
    public int axeTreeHits() { return definition.axeTreeHits; }
    public boolean isAtLeast(ToolTier other) { return this.toolLevel >= other.toolLevel; }

    public static ToolTier forChargeLevel(int charge) {
        return switch (charge) {
            case 0 -> BASIC;
            case 1 -> COPPER;
            case 2 -> SILVER;
            case 3 -> GOLD;
            case 4 -> MYSTRIL;
            case 5 -> CURSED;
            case 6 -> MYTHIC;
            default -> throw new IllegalArgumentException("Invalid tool charge level: " + charge);
        };
    }

    public static ToolTier charged(int charge) { return forChargeLevel(charge); }

    private record Definition(
            int durability,
            float effort,
            double levelIncrease,
            int hoeFront,
            int hoeSides,
            int waterFront,
            int waterSides,
            int sickleFront,
            int sickleSides,
            float smashingEffort,
            int smashFront,
            float efficiency,
            int hammerWidthHeight,
            int hammerDepth,
            float axeDamage,
            float axeSpeed,
            float hammerDamage,
            float hammerSpeed,
            int axeTreeHits) {}

    private static final class Definitions {
        private static final JsonObject DATA = load();
        private static JsonObject load() {
            try (var stream = ToolTier.class.getResourceAsStream("/data/harvestfestival/tool_settings/tiers.json")) {
                if (stream == null) throw new IllegalStateException("Missing bundled tool tiers");
                try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                    return JsonParser.parseReader(reader).getAsJsonObject();
                }
            } catch (Exception failure) { throw new IllegalStateException("Invalid bundled tool tiers", failure); }
        }
        private static Definition read(String name) {
            var json = DATA.getAsJsonObject(name);
            var result = new Definition(
                    json.get("durability").getAsInt(),
                    json.get("effort").getAsFloat(),
                    json.get("level_increase").getAsDouble(),
                    json.get("hoe_front").getAsInt(),
                    json.get("hoe_sides").getAsInt(),
                    json.get("water_front").getAsInt(),
                    json.get("water_sides").getAsInt(),
                    json.get("sickle_front").getAsInt(),
                    json.get("sickle_sides").getAsInt(),
                    json.get("smashing_effort").getAsFloat(),
                    json.get("smash_front").getAsInt(),
                    json.get("efficiency").getAsFloat(),
                    json.get("hammer_width_height").getAsInt(),
                    json.get("hammer_depth").getAsInt(),
                    json.get("axe_damage").getAsFloat(),
                    json.get("axe_speed").getAsFloat(),
                    json.get("hammer_damage").getAsFloat(),
                    json.get("hammer_speed").getAsFloat(),
                    json.get("axe_tree_hits").getAsInt());
            if (result.durability <= 0 || !Float.isFinite(result.effort) || result.effort <= 0
                    || !Double.isFinite(result.levelIncrease) || result.levelIncrease <= 0
                    || result.hoeFront < 0 || result.hoeSides < 0
                    || result.waterFront < 0 || result.waterSides < 0
                    || result.sickleFront < 0 || result.sickleSides < 0
                    || !Float.isFinite(result.smashingEffort) || result.smashingEffort <= 0
                    || result.smashFront < 0
                    || !Float.isFinite(result.efficiency) || result.efficiency <= 0
                    || result.hammerWidthHeight < 0 || result.hammerDepth < 0
                    || !Float.isFinite(result.axeDamage) || !Float.isFinite(result.axeSpeed)
                    || !Float.isFinite(result.hammerDamage) || !Float.isFinite(result.hammerSpeed)
                    || result.axeTreeHits <= 0)
                throw new IllegalStateException("Invalid bundled tier " + name);
            return result;
        }
    }
}
