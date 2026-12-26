package harvestfestival.crops;

import harvestfestival.calendar.Season;

/** The same transition is used by the world adapter and the automated tests. */
public final class CropLifecycle {
    private CropLifecycle() {}

    public static CropState newDay(CropState state, CropDefinition definition, Season season,
            boolean watered, boolean dedicated) {
        return newDay(state, definition, season, watered, dedicated, true);
    }

    public static CropState newDay(CropState state, CropDefinition definition, Season season,
            boolean watered, boolean dedicated, boolean growsDaily) {
        return newDay(state, definition, season, watered, dedicated, growsDaily, false);
    }

    public static CropState newDay(CropState state, CropDefinition definition, Season season,
            boolean watered, boolean dedicated, boolean growsDaily, boolean greenhouse) {
        if (definition == null || !state.crop().equals(definition.id()) || state.dead()) return state;
        int dry = watered ? 0 : state.dryDays();
        boolean dieFromDrought = dedicated ? definition.diesWithoutWaterDedicated() : definition.diesWithoutWaterIntegrated();
        boolean seasonAllowed = season != null && (greenhouse || definition.seasons().contains(season));
        if (!seasonAllowed || (definition.requiresWater() && dieFromDrought && dry > definition.droughtLimit())) {
            return new CropState(state.crop(), state.stage(), dry, true, state.harvests());
        }
        int stage = state.stage();
        if (growsDaily && (!definition.requiresWater() || dry == 0) && stage < definition.maturity()) stage++;
        return new CropState(state.crop(), stage, Math.min(dry + 1, definition.droughtLimit() + 1), false, state.harvests());
    }

    public static boolean canRandomGrow(CropState state, CropDefinition definition, Season season,
            int lightAbove, boolean growsDaily, int roll) {
        return canRandomGrow(state, definition, season, lightAbove, growsDaily, roll, false);
    }

    public static boolean canRandomGrow(CropState state, CropDefinition definition, Season season,
            int lightAbove, boolean growsDaily, int roll, boolean greenhouse) {
        return !growsDaily && definition != null && state.crop().equals(definition.id()) && !state.dead()
                && season != null && (greenhouse || definition.seasons().contains(season))
                && state.stage() < definition.maturity()
                && lightAbove >= 9 && roll == 0;
    }

    public static boolean canBonemeal(CropState state, CropDefinition definition, Season season,
            boolean withered, boolean enableBonemeal, boolean seasonalBonemeal) {
        return canBonemeal(state, definition, season, withered, enableBonemeal, seasonalBonemeal, false);
    }

    public static boolean canBonemeal(CropState state, CropDefinition definition, Season season,
            boolean withered, boolean enableBonemeal, boolean seasonalBonemeal, boolean greenhouse) {
        if (withered || !enableBonemeal || definition == null || !state.crop().equals(definition.id())
                || state.dead() || state.stage() >= definition.maturity()) {
            return false;
        }
        return !seasonalBonemeal || (season != null && (greenhouse || definition.seasons().contains(season)));
    }

    /** Advances one logical stage without requiring water or altering drought counters. */
    public static CropState advanceOneStage(CropState state, CropDefinition definition) {
        if (definition == null || !state.crop().equals(definition.id()) || state.dead()
                || state.stage() >= definition.maturity()) {
            return null;
        }
        return new CropState(state.crop(), state.stage() + 1, state.dryDays(), false, state.harvests());
    }

    public static boolean canHarvest(CropState state, CropDefinition definition) {
        return definition != null && definition.id().equals(state.crop()) && !state.dead()
                && !definition.form().transforms()
                && state.stage() >= (definition.form().minimumCut() > 0 ? definition.form().minimumCut() : definition.maturity())
                && state.harvests() < definition.maxHarvests();
    }

    /** Null means removal. Called only after canHarvest and before emitting any products. */
    public static CropState afterHarvest(CropState state, CropDefinition definition) {
        if (!canHarvest(state, definition)) throw new IllegalArgumentException("crop cannot be harvested");
        int harvests = state.harvests() + 1;
        if (definition.regrowStage() == 0 || harvests >= definition.maxHarvests()) return null;
        return new CropState(state.crop(), definition.regrowStage(), state.dryDays(), false, harvests);
    }
}
