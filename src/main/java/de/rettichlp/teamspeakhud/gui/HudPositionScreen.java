package de.rettichlp.teamspeakhud.gui;

import de.rettichlp.teamspeakhud.teamspeak.model.Channel;
import de.rettichlp.teamspeakhud.teamspeak.model.Client;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import static com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;
import static de.rettichlp.teamspeakhud.TeamSpeakHud.configuration;
import static de.rettichlp.teamspeakhud.TeamSpeakHud.teamSpeakClient;
import static de.rettichlp.teamspeakhud.gui.HudPlacement.DEFAULT_HUD_PLACEMENT;
import static de.rettichlp.teamspeakhud.gui.HudPlacement.ofHudBoundsOnScreen;
import static de.rettichlp.teamspeakhud.gui.TSHud.MAX_HUD_SCALE_PERCENT;
import static de.rettichlp.teamspeakhud.gui.TSHud.MIN_HUD_SCALE_PERCENT;
import static java.awt.Color.WHITE;
import static java.awt.Color.YELLOW;
import static java.lang.Math.abs;
import static java.lang.Math.clamp;
import static java.lang.Math.max;
import static java.lang.Math.min;
import static java.lang.Math.round;
import static java.util.Arrays.stream;
import static java.util.Comparator.comparingDouble;
import static net.minecraft.client.gui.layouts.LinearLayout.horizontal;
import static net.minecraft.client.gui.layouts.LinearLayout.vertical;
import static net.minecraft.network.chat.CommonComponents.EMPTY;
import static net.minecraft.network.chat.CommonComponents.GUI_CANCEL;
import static net.minecraft.network.chat.Component.translatable;

public class HudPositionScreen extends Screen {

    private static final int BUTTON_WIDTH = 100;
    private static final int BUTTON_SPACING = 4;
    private static final int WIDGET_SPACING = 8;
    private static final int SLIDER_HEIGHT = 20;
    private static final int SCALE_STEP_PERCENT = 10;
    private static final int EDGE_CLICK_TOLERANCE = 3;

    private final Screen parent;
    private final TSHud hud = new TSHud(teamSpeakClient);

    private HudPlacement placement = new HudPlacement(configuration.getHudPositionX(), configuration.getHudPositionY(), configuration.isHudAnchoredLeft(), configuration.isHudAnchoredTop());
    private int scalePercent = clamp(configuration.getHudScalePercent(), MIN_HUD_SCALE_PERCENT, MAX_HUD_SCALE_PERCENT);

    private ScreenRectangle hudBounds;
    private boolean dragging;
    private double grabOffsetX;
    private double grabOffsetY;

    public HudPositionScreen(Screen parent) {
        super(translatable("tsh.hud_position.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        LinearLayout buttonLayout = horizontal().spacing(BUTTON_SPACING);
        buttonLayout.addChild(Button.builder(translatable("tsh.hud_position.confirm"), _ -> confirmPosition())
                .width(BUTTON_WIDTH)
                .build());
        buttonLayout.addChild(Button.builder(translatable("tsh.hud_position.default"), _ -> resetPosition())
                .width(BUTTON_WIDTH)
                .build());
        buttonLayout.addChild(Button.builder(GUI_CANCEL, _ -> onClose())
                .width(BUTTON_WIDTH)
                .build());

        LinearLayout layout = vertical().spacing(WIDGET_SPACING);
        layout.defaultCellSetting().alignHorizontallyCenter();
        layout.addChild(new StringWidget(this.title, this.font));
        layout.addChild(new StringWidget(translatable("tsh.hud_position.edge_hint"), this.font));
        // as wide as the row of buttons below it
        layout.addChild(createScaleSlider(BUTTON_WIDTH * 3 + BUTTON_SPACING * 2));
        layout.addChild(buttonLayout);

        layout.arrangeElements();
        layout.setX(this.width / 2 - layout.getWidth() / 2);
        layout.setY(this.height / 2 - layout.getHeight() / 2);
        layout.visitWidgets(this::addRenderableWidget);
    }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Channel previewChannel = new Channel();
        previewChannel.setName(translatable("tsh.hud_position.preview_channel").getString());
        previewChannel.getClients().add(new Client(1, "Alice", true, false, false, false, false, false, false, false, 0L, 0L));
        previewChannel.getClients().add(new Client(2, "Bob", false, false, false, false, false, false, false, false, 0L, 0L));
        previewChannel.getClients().add(new Client(3, "Charlie", true, false, false, false, false, false, false, true, 0L, 0L));

        this.hudBounds = this.hud.extractHud(graphics, previewChannel, this.placement, this.scalePercent);

        HudEdge hoveredEdge = this.dragging ? null : findHudEdgeAt(mouseX, mouseY);
        if (hoveredEdge != null) {
            drawHudEdge(graphics, hoveredEdge, WHITE.getRGB());
        }

        // the anchored edges are highlighted
        drawHudEdge(graphics, this.placement.anchoredLeft() ? HudEdge.LEFT : HudEdge.RIGHT, YELLOW.getRGB());
        drawHudEdge(graphics, this.placement.anchoredTop() ? HudEdge.TOP : HudEdge.BOTTOM, YELLOW.getRGB());

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractBackground(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft.level == null) {
            super.extractBackground(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }

        if (event.button() != MOUSE_BUTTON_LEFT || this.hudBounds == null) {
            return false;
        }

        HudEdge clickedEdge = findHudEdgeAt(event.x(), event.y());
        if (clickedEdge != null) {
            anchorHudEdge(clickedEdge);
            return true;
        }

        if (!this.hudBounds.containsPoint((int) event.x(), (int) event.y())) {
            return false;
        }

        this.dragging = true;
        this.grabOffsetX = event.x() - this.hudBounds.left();
        this.grabOffsetY = event.y() - this.hudBounds.top();
        return true;
    }

    @Override
    public boolean mouseDragged(@NonNull MouseButtonEvent event, double dragX, double dragY) {
        if (!this.dragging) {
            return super.mouseDragged(event, dragX, dragY);
        }

        int freeWidth = this.width - this.hudBounds.width();
        int freeHeight = this.height - this.hudBounds.height();
        int left = clamp((int) round(event.x() - this.grabOffsetX), min(0, freeWidth), max(0, freeWidth));
        int top = clamp((int) round(event.y() - this.grabOffsetY), min(0, freeHeight), max(0, freeHeight));
        ScreenRectangle draggedBounds = new ScreenRectangle(left, top, this.hudBounds.width(), this.hudBounds.height());
        this.placement = ofHudBoundsOnScreen(draggedBounds, this.width, this.height, this.placement.anchoredLeft(), this.placement.anchoredTop());
        return true;
    }

    @Override
    public boolean mouseReleased(@NonNull MouseButtonEvent event) {
        this.dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreenAndShow(this.parent);
    }

    private void confirmPosition() {
        configuration.setHudPositionX(this.placement.positionX());
        configuration.setHudPositionY(this.placement.positionY());
        configuration.setHudAnchoredLeft(this.placement.anchoredLeft());
        configuration.setHudAnchoredTop(this.placement.anchoredTop());
        configuration.setHudScalePercent(this.scalePercent);
        configuration.saveToFile();
        onClose();
    }

    private void resetPosition() {
        this.placement = DEFAULT_HUD_PLACEMENT;
    }

    private @Nullable HudEdge findHudEdgeAt(double x, double y) {
        ScreenRectangle bounds = this.hudBounds;
        boolean nearHud = x >= bounds.left() - EDGE_CLICK_TOLERANCE && x <= bounds.right() + EDGE_CLICK_TOLERANCE
                && y >= bounds.top() - EDGE_CLICK_TOLERANCE && y <= bounds.bottom() + EDGE_CLICK_TOLERANCE;
        if (!nearHud) {
            return null;
        }

        // near a corner two edges are in reach, the closer one wins
        return stream(HudEdge.values())
                .filter(edge -> getDistanceToHudEdge(edge, x, y) <= EDGE_CLICK_TOLERANCE)
                .min(comparingDouble(edge -> getDistanceToHudEdge(edge, x, y)))
                .orElse(null);
    }

    private double getDistanceToHudEdge(@NonNull HudEdge edge, double x, double y) {
        return switch (edge) {
            case LEFT -> abs(x - this.hudBounds.left());
            case RIGHT -> abs(x - this.hudBounds.right());
            case TOP -> abs(y - this.hudBounds.top());
            case BOTTOM -> abs(y - this.hudBounds.bottom());
        };
    }

    private void anchorHudEdge(@NonNull HudEdge edge) {
        boolean anchoredLeft = switch (edge) {
            case LEFT -> true;
            case RIGHT -> false;
            case TOP, BOTTOM -> this.placement.anchoredLeft();
        };
        boolean anchoredTop = switch (edge) {
            case TOP -> true;
            case BOTTOM -> false;
            case LEFT, RIGHT -> this.placement.anchoredTop();
        };

        this.placement = ofHudBoundsOnScreen(this.hudBounds, this.width, this.height, anchoredLeft, anchoredTop);
    }

    private void drawHudEdge(@NonNull GuiGraphicsExtractor graphics, @NonNull HudEdge edge, int color) {
        int left = this.hudBounds.left();
        int right = this.hudBounds.right();
        int top = this.hudBounds.top();
        int bottom = this.hudBounds.bottom();

        switch (edge) {
            case LEFT -> graphics.fill(left, top, left + 1, bottom, color);
            case RIGHT -> graphics.fill(right - 1, top, right, bottom, color);
            case TOP -> graphics.fill(left, top, right, top + 1, color);
            case BOTTOM -> graphics.fill(left, bottom - 1, right, bottom, color);
        }
    }

    private @NonNull AbstractSliderButton createScaleSlider(int width) {
        double normalized = (double) (this.scalePercent - MIN_HUD_SCALE_PERCENT) / (MAX_HUD_SCALE_PERCENT - MIN_HUD_SCALE_PERCENT);

        return new AbstractSliderButton(0, 0, width, SLIDER_HEIGHT, EMPTY, normalized) {
            {
                updateMessage();
            }

            @Override
            protected void updateMessage() {
                double percent = MIN_HUD_SCALE_PERCENT + this.value * (MAX_HUD_SCALE_PERCENT - MIN_HUD_SCALE_PERCENT);
                HudPositionScreen.this.scalePercent = (int) round(percent / SCALE_STEP_PERCENT) * SCALE_STEP_PERCENT;
                this.setMessage(translatable("tsh.hud_position.size", HudPositionScreen.this.scalePercent));
            }

            @Override
            protected void applyValue() {
            }
        };
    }

    private enum HudEdge {
        LEFT,
        RIGHT,
        TOP,
        BOTTOM
    }
}
