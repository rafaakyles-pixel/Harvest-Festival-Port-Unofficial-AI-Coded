package harvestfestival.knowledge.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.jspecify.annotations.Nullable;

/** Batched Picture-in-Picture render state that renders locked GUI item stacks into a single tinted silhouette quad. */
record SilhouetteItemsRenderState(
        int x0,
        int y0,
        int x1,
        int y1,
        int tintColor,
        List<Entry> items,
        boolean animated,
        List<Object> cacheKey,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState {
    /** Exact muted tan used by the locked icons in {@code textures/gui/icons.png} (e.g. fruit trees). */
    static final int LOCKED_SILHOUETTE_COLOR = 0xFFB0A483;

    record Entry(int x, int y, TrackingItemStackRenderState itemState) {}

    static SilhouetteItemsRenderState create(
            int x0,
            int y0,
            int x1,
            int y1,
            int tintColor,
            List<Entry> items,
            @Nullable ScreenRectangle scissorArea) {
        List<Entry> copy = List.copyOf(items);
        boolean animated = false;
        List<Object> key = new ArrayList<>(5 + copy.size() * 3);
        key.add(x0);
        key.add(y0);
        key.add(x1);
        key.add(y1);
        key.add(tintColor);
        for (Entry entry : copy) {
            if (entry.itemState().isAnimated()) {
                animated = true;
            }
            key.add(entry.x());
            key.add(entry.y());
            key.add(entry.itemState().getModelIdentity());
        }
        ScreenRectangle bounds = PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea);
        return new SilhouetteItemsRenderState(
                x0,
                y0,
                x1,
                y1,
                tintColor,
                copy,
                animated,
                Collections.unmodifiableList(key),
                scissorArea,
                bounds);
    }

    @Override
    public float scale() {
        return 16.0F;
    }
}
