package harvestfestival.crops;

import harvestfestival.calendar.Season;

/** Shared by daily, random and bonemeal growth; world mutations must confirm success. */
public final class TreeLifecycle {
    public interface Space {
        boolean area();
        boolean juvenile();
        boolean mature();
        void fruit();
    }
    public static int advance(int stage, TreeDefinition definition, Season season, Space space) {
        return advance(stage, definition, season, space, false);
    }
    public static int advance(int stage, TreeDefinition definition, Season season, Space space, boolean greenhouse) {
        boolean protectedSeason = greenhouse && season != null;
        if (season == Season.WINTER && !protectedSeason) return stage;
        if (space.area() && stage < definition.maximum()) {
            int next = stage + 1;
            if (next == definition.juvenile() && !space.juvenile()) return stage;
            if (next == definition.maturity() && !space.mature()) return stage;
            stage = next;
        }
        if (stage >= definition.maximum() && (definition.fruitsIn(season) || protectedSeason)) {
            space.fruit();
            return definition.regrow();
        }
        return stage;
    }
    private TreeLifecycle() {}
}
