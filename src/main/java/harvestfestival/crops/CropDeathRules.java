package harvestfestival.crops;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.function.IntUnaryOperator;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

public final class CropDeathRules extends SimplePreparableReloadListener<CropDeathRules.Weights> {
    public static final Weights DEFAULT = new Weights(25, 30, 9, 36);
    public static final CropDeathRules INSTANCE = new CropDeathRules();
    public static final Identifier RESOURCE = Identifier.parse("harvestfestival:crop_settings/death.json");
    private volatile Weights weights = DEFAULT;

    public record Weights(int withered, int wood, int rock, int weed) {
        public Weights {
            long total = (long) withered + wood + rock + weed;
            if (withered < 0 || wood < 0 || rock < 0 || weed < 0 || total <= 0 || total > Integer.MAX_VALUE)
                throw new IllegalArgumentException("Death weights must be nonnegative with a positive int total");
        }
        public CropDeath.Result roll(IntUnaryOperator random) {
            int draw = random.applyAsInt(withered + wood + rock + weed);
            if (draw < withered) return CropDeath.Result.WITHERED;
            if (draw < withered + wood) return CropDeath.Result.WOOD;
            if (draw < withered + wood + rock) return CropDeath.Result.ROCK;
            return CropDeath.Result.WEED;
        }
    }
    public static Weights parse(JsonObject json) {
        return new Weights(weight(json, "withered"), weight(json, "wood"), weight(json, "rock"), weight(json, "weed"));
    }
    private static int weight(JsonObject json, String key) {
        var value = json.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new IllegalArgumentException("Missing or nonnumeric death weight: " + key);
        try { return value.getAsBigDecimal().intValueExact(); }
        catch (ArithmeticException failure) { throw new IllegalArgumentException("Nonintegral death weight: " + key, failure); }
    }
    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.parse("harvestfestival:crop_death"), INSTANCE);
    }
    public Weights weights() { return weights; }
    public void reset() { weights = DEFAULT; }
    @Override protected Weights prepare(ResourceManager manager, ProfilerFiller profiler) {
        try (var reader = manager.getResourceOrThrow(RESOURCE).openAsReader()) {
            return parse(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (Exception failure) { throw new IllegalArgumentException("Invalid " + RESOURCE, failure); }
    }
    @Override protected void apply(Weights value, ResourceManager manager, ProfilerFiller profiler) { weights = value; }
}
