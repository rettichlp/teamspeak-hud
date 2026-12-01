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
import static de.rettichlp.teamspeakhud.gui.TSHud.MAX_HUD_SCALE_PERCENT;
import static de.rettichlp.teamspeakhud.gui.TSHud.MIN_HUD_SCALE_PERCENT;
import static java.lang.Math.clamp;
import static java.lang.Math.round;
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

    private final Screen parent;
    private final TSHud hud = new TSHud(teamSpeakClient);

    private @Nullable Double positionX = configuration.getHudPositionX();
    private @Nullable Double positionY = configuration.getHudPositionY();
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

        this.hudBounds = this.hud.extractHud(graphics, previewChannel, this.positionX, this.positionY, this.scalePercent);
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

        if (event.button() != MOUSE_BUTTON_LEFT || this.hudBounds == null || !this.hudBounds.containsPoint((int) event.x(), (int) event.y())) {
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

        this.positionX = toRelativeHudCoordinate(event.x() - this.grabOffsetX, this.width - this.hudBounds.width());
        this.positionY = toRelativeHudCoordinate(event.y() - this.grabOffsetY, this.height - this.hudBounds.height());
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
        configuration.setHudPositionX(this.positionX);
        configuration.setHudPositionY(this.positionY);
        configuration.setHudScalePercent(this.scalePercent);
        configuration.saveToFile();
        onClose();
    }

    private void resetPosition() {
        this.positionX = null;
        this.positionY = null;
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

    private double toRelativeHudCoordinate(double coordinate, int freeSpace) {
        return freeSpace <= 0 ? 0.0 : clamp(coordinate / freeSpace, 0.0, 1.0);
    }
}
