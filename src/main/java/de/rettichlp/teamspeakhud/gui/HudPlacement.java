package de.rettichlp.teamspeakhud.gui;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import static java.lang.Math.clamp;
import static java.lang.Math.round;

/**
 * Where the HUD is placed on the screen. One vertical and one horizontal edge of the HUD are anchored. The HUD never grows beyond
 * them, only away from them.
 *
 * @param positionX    position of the anchored left or right edge, relative to the screen width, {@code null} for the default position
 * @param positionY    position of the anchored top or bottom edge, relative to the screen height, {@code null} for the default
 *                     position
 * @param anchoredLeft whether the left edge is anchored instead of the right one
 * @param anchoredTop  whether the top edge is anchored instead of the bottom one
 */
public record HudPlacement(@Nullable Double positionX, @Nullable Double positionY, boolean anchoredLeft, boolean anchoredTop) {

    public static final HudPlacement DEFAULT_HUD_PLACEMENT = new HudPlacement(null, null, false, false);

    private static final int DEFAULT_RIGHT_MARGIN = 2;
    // chat input height and some space above it
    private static final int DEFAULT_BOTTOM_MARGIN = 12 + 4;

    /**
     * Creates the placement that keeps the HUD exactly at the given area while anchoring the given edges.
     */
    public static @NonNull HudPlacement ofHudBoundsOnScreen(@NonNull ScreenRectangle bounds,
                                                            int screenWidth,
                                                            int screenHeight,
                                                            boolean anchoredLeft,
                                                            boolean anchoredTop) {
        // an anchored edge always has to be on the screen, even if the HUD is too large to fit on it
        double positionX = clamp((double) (anchoredLeft ? bounds.left() : bounds.right()) / screenWidth, 0.0, 1.0);
        double positionY = clamp((double) (anchoredTop ? bounds.top() : bounds.bottom()) / screenHeight, 0.0, 1.0);
        return new HudPlacement(positionX, positionY, anchoredLeft, anchoredTop);
    }

    /**
     * The height a HUD can take up, from its anchored top or bottom edge to the opposite border of the screen.
     */
    public int calculateAvailableHudHeight(int screenHeight) {
        int anchoredEdge = calculateHudTop(screenHeight, 0);
        return this.anchoredTop ? screenHeight - anchoredEdge : anchoredEdge;
    }

    /**
     * The left edge of a HUD with the given width.
     */
    public int calculateHudLeft(int screenWidth, int hudWidth) {
        return this.positionX == null
                ? screenWidth - DEFAULT_RIGHT_MARGIN - hudWidth
                : (int) round(this.positionX * screenWidth) - (this.anchoredLeft ? 0 : hudWidth);
    }

    /**
     * The top edge of a HUD with the given height.
     */
    public int calculateHudTop(int screenHeight, int hudHeight) {
        return this.positionY == null
                ? screenHeight - DEFAULT_BOTTOM_MARGIN - hudHeight
                : (int) round(this.positionY * screenHeight) - (this.anchoredTop ? 0 : hudHeight);
    }
}
