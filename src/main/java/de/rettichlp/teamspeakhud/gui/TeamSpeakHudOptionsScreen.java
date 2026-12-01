package de.rettichlp.teamspeakhud.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.layouts.SpacerElement;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;

import static de.rettichlp.teamspeakhud.TeamSpeakHud.MOD_NAME;
import static de.rettichlp.teamspeakhud.TeamSpeakHud.configuration;
import static de.rettichlp.teamspeakhud.TeamSpeakHud.teamSpeakClient;
import static java.awt.Color.GRAY;
import static java.lang.Math.clamp;
import static java.lang.Math.max;
import static java.lang.Math.round;
import static net.minecraft.client.gui.layouts.LinearLayout.vertical;
import static net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED;
import static net.minecraft.network.chat.CommonComponents.EMPTY;
import static net.minecraft.network.chat.CommonComponents.GUI_DONE;
import static net.minecraft.network.chat.Component.literal;
import static net.minecraft.network.chat.Component.translatable;
import static net.minecraft.resources.Identifier.withDefaultNamespace;

public class TeamSpeakHudOptionsScreen extends Screen {

    private static final Identifier POPUP_BACKGROUND_SPRITE = withDefaultNamespace("popup/background");

    private static final int PADDING = 16;
    private static final int CONTENT_WIDTH = 252;
    private static final int PANEL_WIDTH = CONTENT_WIDTH + PADDING * 2;
    private static final int GAP = 4;
    private static final int GAP_SECTION = 14;
    private static final int INPUT_HEIGHT = 20;
    private static final int SCREEN_MARGIN = 10;
    private static final int DONE_BUTTON_WIDTH = 150;
    private static final int MIN_DISPLAYED_MEMBERS = 0;
    private static final int MAX_DISPLAYED_MEMBERS = 100;

    private final Screen parent;

    private Checkbox enabledCheckbox;
    private Checkbox pokeNotificationsCheckbox;
    private Checkbox privateMessageNotificationsCheckbox;
    private Checkbox channelMessageNotificationsCheckbox;
    private Checkbox hideMembersWithDisabledOutputDeviceCheckbox;
    private Checkbox hideMembersWithDisabledInputDeviceCheckbox;
    private EditBox manualApiKeyBox;
    private int maxDisplayedMembers;
    private LinearLayout panelLayout;

    public TeamSpeakHudOptionsScreen(Screen parent) {
        super(literal(MOD_NAME));
        this.parent = parent;
    }

    @Override
    public void onClose() {
        saveOptions();
        this.minecraft.setScreenAndShow(this.parent);
    }

    @Override
    protected void init() {
        StringWidget titleWidget = new StringWidget(this.title, this.font);
        Button doneButton = Button.builder(GUI_DONE, button -> onClose())
                .width(DONE_BUTTON_WIDTH)
                .build();

        // the title and the done button always stay visible, only the options in between scroll if they don't fit on the screen
        int fixedHeight = (SCREEN_MARGIN + PADDING + GAP_SECTION) * 2 + titleWidget.getHeight() + doneButton.getHeight();
        ScrollableLayout optionsLayout = new ScrollableLayout(this.minecraft, buildOptionsLayout(), max(INPUT_HEIGHT, this.height - fixedHeight));

        this.panelLayout = vertical();
        this.panelLayout.defaultCellSetting().alignHorizontallyCenter();
        this.panelLayout.addChild(titleWidget);
        this.panelLayout.addChild(SpacerElement.height(GAP_SECTION));
        this.panelLayout.addChild(optionsLayout);
        this.panelLayout.addChild(SpacerElement.height(GAP_SECTION));
        this.panelLayout.addChild(doneButton);

        this.panelLayout.arrangeElements();
        this.panelLayout.setX(this.width / 2 - this.panelLayout.getWidth() / 2);
        this.panelLayout.setY(max(SCREEN_MARGIN + PADDING, this.height / 2 - this.panelLayout.getHeight() / 2));
        this.panelLayout.visitWidgets(this::addRenderableWidget);
    }

    @Override
    public void extractBackground(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);

        int panelWidth = max(PANEL_WIDTH, this.panelLayout.getWidth() + PADDING * 2);
        graphics.blitSprite(GUI_TEXTURED, POPUP_BACKGROUND_SPRITE, this.width / 2 - panelWidth / 2, this.panelLayout.getY() - PADDING, panelWidth, this.panelLayout.getHeight() + PADDING * 2);
    }

    private @NonNull LinearLayout buildOptionsLayout() {
        LinearLayout layout = vertical();

        this.enabledCheckbox = addCheckbox(layout, translatable("tsh.options.enabled"), configuration.isEnabled());
        addGap(layout, GAP);
        addDescription(layout, translatable("tsh.options.enabled.description"));
        addGap(layout, GAP_SECTION);

        addMoveHudButton(layout);
        addGap(layout, GAP_SECTION);

        this.pokeNotificationsCheckbox = addCheckbox(layout, translatable("tsh.options.notifications.poke"), configuration.isPokeNotificationsEnabled());
        addGap(layout, GAP);
        this.privateMessageNotificationsCheckbox = addCheckbox(layout, translatable("tsh.options.notifications.private_message"), configuration.isPrivateMessageNotificationsEnabled());
        addGap(layout, GAP);
        this.channelMessageNotificationsCheckbox = addCheckbox(layout, translatable("tsh.options.notifications.channel_message"), configuration.isChannelMessageNotificationsEnabled());
        addGap(layout, GAP);
        addDescription(layout, translatable("tsh.options.notifications.description"));
        addGap(layout, GAP_SECTION);

        addMaxDisplayedMembersSlider(layout);
        addGap(layout, GAP);
        addDescription(layout, translatable("tsh.options.max_displayed_members.description"));
        addGap(layout, GAP_SECTION);

        this.hideMembersWithDisabledOutputDeviceCheckbox = addCheckbox(layout, translatable("tsh.options.hide_members.disabled_output_device"), configuration.isHideMembersWithDisabledOutputDevice());
        addGap(layout, GAP);
        this.hideMembersWithDisabledInputDeviceCheckbox = addCheckbox(layout, translatable("tsh.options.hide_members.disabled_input_device"), configuration.isHideMembersWithDisabledInputDevice());
        addGap(layout, GAP);
        addDescription(layout, translatable("tsh.options.hide_members.description"));
        addGap(layout, GAP_SECTION);

        layout.addChild(new StringWidget(translatable("tsh.options.manual_api_key"), this.font));
        addGap(layout, 2);
        this.manualApiKeyBox = layout.addChild(new EditBox(this.font, CONTENT_WIDTH, INPUT_HEIGHT, translatable("tsh.options.manual_api_key")));
        this.manualApiKeyBox.setMaxLength(64);
        this.manualApiKeyBox.setValue(configuration.getManualApiKey());
        addGap(layout, GAP);
        addDescription(layout, translatable("tsh.options.manual_api_key.description"));

        return layout;
    }

    private void addMoveHudButton(@NonNull LinearLayout layout) {
        layout.addChild(Button.builder(translatable("tsh.options.move_hud"), _ -> {
                    saveOptions();
                    this.minecraft.setScreenAndShow(new HudPositionScreen(this));
                })
                .width(CONTENT_WIDTH)
                .build());
    }

    private void addGap(@NonNull LinearLayout layout, int amount) {
        layout.addChild(SpacerElement.height(amount));
    }

    private void addDescription(@NonNull LinearLayout layout, @NonNull MutableComponent text) {
        layout.addChild(new MultiLineTextWidget(text.withColor(GRAY.brighter().getRGB()), this.font).setMaxWidth(CONTENT_WIDTH));
    }

    private @NonNull Checkbox addCheckbox(@NonNull LinearLayout layout, Component message, boolean selected) {
        return layout.addChild(Checkbox.builder(message, this.font)
                .selected(selected)
                .build());
    }

    private void addMaxDisplayedMembersSlider(@NonNull LinearLayout layout) {
        int initialValue = clamp(configuration.getMaxDisplayedMembers(), MIN_DISPLAYED_MEMBERS, MAX_DISPLAYED_MEMBERS);
        double normalized = (double) (initialValue - MIN_DISPLAYED_MEMBERS) / (MAX_DISPLAYED_MEMBERS - MIN_DISPLAYED_MEMBERS);

        layout.addChild(new AbstractSliderButton(0, 0, CONTENT_WIDTH, INPUT_HEIGHT, EMPTY, normalized) {
            {
                updateMessage();
            }

            @Override
            protected void updateMessage() {
                TeamSpeakHudOptionsScreen.this.maxDisplayedMembers = MIN_DISPLAYED_MEMBERS + (int) round(this.value * (MAX_DISPLAYED_MEMBERS - MIN_DISPLAYED_MEMBERS));
                this.setMessage(TeamSpeakHudOptionsScreen.this.maxDisplayedMembers == 0
                        ? translatable("tsh.options.max_displayed_members.active_only")
                        : translatable("tsh.options.max_displayed_members", TeamSpeakHudOptionsScreen.this.maxDisplayedMembers));
            }

            @Override
            protected void applyValue() {
            }
        });
    }

    private void saveOptions() {
        boolean wasEnabled = configuration.isEnabled();
        boolean enabled = this.enabledCheckbox.selected();
        String previousApiKey = configuration.getManualApiKey();
        String manualApiKey = this.manualApiKeyBox.getValue().strip();

        configuration.setEnabled(enabled);
        configuration.setPokeNotificationsEnabled(this.pokeNotificationsCheckbox.selected());
        configuration.setPrivateMessageNotificationsEnabled(this.privateMessageNotificationsCheckbox.selected());
        configuration.setChannelMessageNotificationsEnabled(this.channelMessageNotificationsCheckbox.selected());
        configuration.setMaxDisplayedMembers(this.maxDisplayedMembers);
        configuration.setHideMembersWithDisabledOutputDevice(this.hideMembersWithDisabledOutputDeviceCheckbox.selected());
        configuration.setHideMembersWithDisabledInputDevice(this.hideMembersWithDisabledInputDeviceCheckbox.selected());
        configuration.setManualApiKey(manualApiKey);
        configuration.saveToFile();

        // only touch connection if enablement changed, or a still-enabled mod got a different API key
        if (enabled && (!wasEnabled || !manualApiKey.equals(previousApiKey))) {
            teamSpeakClient.stop();
            teamSpeakClient.start();
        } else if (!enabled && wasEnabled) {
            teamSpeakClient.stop();
        }
    }
}
