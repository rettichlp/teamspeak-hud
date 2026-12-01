package de.rettichlp.teamspeakhud.gui;

import de.rettichlp.teamspeakhud.teamspeak.TeamSpeakClient;
import de.rettichlp.teamspeakhud.teamspeak.model.Channel;
import de.rettichlp.teamspeakhud.teamspeak.model.Client;
import lombok.RequiredArgsConstructor;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static de.rettichlp.teamspeakhud.TeamSpeakHud.MOD_ID;
import static de.rettichlp.teamspeakhud.TeamSpeakHud.configuration;
import static de.rettichlp.teamspeakhud.gui.Icon.CHANNEL_GREEN;
import static de.rettichlp.teamspeakhud.gui.Icon.CHANNEL_GREEN_SUBSCRIBED;
import static de.rettichlp.teamspeakhud.gui.Icon.CHANNEL_RED;
import static de.rettichlp.teamspeakhud.gui.Icon.CHANNEL_RED_SUBSCRIBED;
import static de.rettichlp.teamspeakhud.gui.Icon.CHANNEL_YELLOW;
import static de.rettichlp.teamspeakhud.gui.Icon.CHANNEL_YELLOW_SUBSCRIBED;
import static de.rettichlp.teamspeakhud.gui.Icon.HARDWARE_INPUT_MUTED;
import static de.rettichlp.teamspeakhud.gui.Icon.HARDWARE_OUTPUT_MUTED;
import static de.rettichlp.teamspeakhud.gui.Icon.INPUT_MUTED;
import static de.rettichlp.teamspeakhud.gui.Icon.LOCALLY_MUTED;
import static de.rettichlp.teamspeakhud.gui.Icon.OUTPUT_MUTED;
import static de.rettichlp.teamspeakhud.gui.Icon.PLAYER_COMMANDER_OFF;
import static de.rettichlp.teamspeakhud.gui.Icon.PLAYER_COMMANDER_ON;
import static de.rettichlp.teamspeakhud.gui.Icon.PLAYER_OFF;
import static de.rettichlp.teamspeakhud.gui.Icon.PLAYER_ON;
import static java.awt.Color.GRAY;
import static java.awt.Color.WHITE;
import static java.lang.Long.MAX_VALUE;
import static java.lang.Math.clamp;
import static java.lang.Math.max;
import static java.lang.Math.round;
import static java.util.stream.Collectors.partitioningBy;
import static java.util.stream.Stream.concat;
import static net.minecraft.ChatFormatting.ITALIC;
import static net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED;
import static net.minecraft.network.chat.Component.literal;
import static net.minecraft.network.chat.Component.translatable;
import static net.minecraft.resources.Identifier.fromNamespaceAndPath;
import static net.minecraft.util.ARGB.black;

@RequiredArgsConstructor
public class TSHud implements HudElement {

    public static final int MIN_HUD_SCALE_PERCENT = 50;
    public static final int MAX_HUD_SCALE_PERCENT = 200;

    private static final int PADDING = 4;
    private static final int GAP = 2;
    private static final int ROW_HEIGHT = 9 + 2 * GAP;
    private static final int ICON_SIZE = 9;
    private static final Identifier WAVE_SPRITE = fromNamespaceAndPath(MOD_ID, "teamspeak/wave");

    private final TeamSpeakClient client;

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics, @NonNull DeltaTracker deltaTracker) {
        boolean positioningHud = Minecraft.getInstance().gui.screen() instanceof HudPositionScreen;
        if (positioningHud || !configuration.isEnabled() || !this.client.isConnected()) {
            return;
        }

        Channel channel = this.client.getChannel();
        if (channel.getClientList().isEmpty()) {
            return;
        }

        HudPlacement placement = new HudPlacement(configuration.getHudPositionX(), configuration.getHudPositionY(),
                configuration.isHudAnchoredLeft(), configuration.isHudAnchoredTop());
        extractHud(graphics, channel, placement, configuration.getHudScalePercent());
    }

    /**
     * Draws the HUD for the given channel and returns the area it covers. Members who would make it leave the screen are only counted
     * in the "+N more" row.
     */
    public @NonNull ScreenRectangle extractHud(@NonNull GuiGraphicsExtractor graphics,
                                               @NonNull Channel channel,
                                               @NonNull HudPlacement placement,
                                               int scalePercent) {
        List<Client> allTeamSpeakUsers = channel.getClientList();

        // cap how many rows are drawn
        int maxDisplayed = max(0, configuration.getMaxDisplayedMembers());
        boolean showInactiveMembers = maxDisplayed != 0;

        // members who just joined or left are shown regardless of the filters and take precedence over everyone else within the cap
        Map<Boolean, List<Client>> clientsByTransition = allTeamSpeakUsers.stream()
                .collect(partitioningBy(Client::hasTransitionHighlight));

        Stream<Client> remainingClients = clientsByTransition.get(false).stream()
                .filter(client -> !configuration.isHideMembersWithDisabledOutputDevice() || client.hasEnabledOutputDevice())
                .filter(client -> !configuration.isHideMembersWithDisabledInputDevice() || client.hasEnabledInputDevice())
                .filter(client -> showInactiveMembers || client.hasActiveAction());

        List<Client> selectedClients = concat(clientsByTransition.get(true).stream(), remainingClients)
                .limit(showInactiveMembers ? maxDisplayed : MAX_VALUE)
                .toList();

        float scale = clamp(scalePercent, MIN_HUD_SCALE_PERCENT, MAX_HUD_SCALE_PERCENT) / 100.0F;

        int availableHeight = (int) (placement.calculateAvailableHudHeight(graphics.guiHeight()) / scale);
        int fittingRows = (availableHeight - PADDING * 2) / ROW_HEIGHT - 1; // without the channel name
        int requiredRows = selectedClients.size() + (allTeamSpeakUsers.size() > selectedClients.size() ? 1 : 0);
        if (requiredRows > fittingRows) {
            selectedClients = selectedClients.stream()
                    .limit(max(0, fittingRows - 1)) // one of the fitting rows is needed for "+N more"
                    .toList();
        }

        // keep the channel's order instead of listing the members who just joined or left first
        List<Client> visibleClients = allTeamSpeakUsers.stream()
                .filter(selectedClients::contains)
                .toList();

        // all hidden members aren't drawn individually but still end up in the "+N more" row
        String moreText = allTeamSpeakUsers.size() > visibleClients.size()
                ? translatable("tsh.more_messages", allTeamSpeakUsers.size() - visibleClients.size()).getString()
                : null;

        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;

        int rowCount = visibleClients.size() + (moreText != null ? 1 : 0);
        int width = getWidth(font, channel, visibleClients, moreText);
        int height = PADDING * 2 + ROW_HEIGHT * (rowCount + 1);

        int scaledWidth = round(width * scale);
        int scaledHeight = round(height * scale);

        int x = placement.calculateHudLeft(graphics.guiWidth(), scaledWidth);
        int y = placement.calculateHudTop(graphics.guiHeight(), scaledHeight);

        // everything below is drawn relative to the top left corner of the HUD in its normal size
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);

        int rowX = PADDING;
        int rowY = PADDING;

        int backgroundColor = black(minecraft.options.textBackgroundOpacity().get().floatValue());
        graphics.fill(0, 0, width, height, backgroundColor);

        getChannelIcon(channel).draw(graphics, rowX, rowY + ROW_HEIGHT / 2 - ICON_SIZE / 2, ICON_SIZE);
        graphics.text(font, getChannelName(channel), rowX + ICON_SIZE + GAP, rowY + ROW_HEIGHT / 2 - font.lineHeight / 2, GRAY.brighter().getRGB());

        for (Client client : visibleClients) {
            rowY += ROW_HEIGHT;
            getIcon(client).draw(graphics, rowX, rowY + GAP, ICON_SIZE);

            MutableComponent nickname = literal(client.getNickname());
            int textY = rowY + ROW_HEIGHT / 2 - font.lineHeight / 2;
            int textX = rowX + ICON_SIZE + GAP;

            if (client.hasJoinHighlight()) {
                graphics.blitSprite(GUI_TEXTURED, WAVE_SPRITE, textX, rowY + GAP, ICON_SIZE, ICON_SIZE);
                textX += ICON_SIZE + GAP;
            }

            if (client.hasLeavingHighlight()) {
                graphics.text(font, nickname.withStyle(ITALIC), textX, textY, GRAY.getRGB());
            } else {
                graphics.text(font, nickname, textX, textY, WHITE.getRGB());
            }
        }

        if (moreText != null) {
            rowY += ROW_HEIGHT;
            graphics.text(font, moreText, rowX, rowY + ROW_HEIGHT / 2 - font.lineHeight / 2, GRAY.brighter().getRGB());
        }

        pose.popMatrix();

        return new ScreenRectangle(x, y, scaledWidth, scaledHeight);
    }

    private int getWidth(@NonNull Font font, @NonNull Channel channel, @NonNull Iterable<Client> clients, String moreText) {
        int contentWidth = ICON_SIZE + GAP + font.width(getChannelName(channel));
        for (Client client : clients) {
            int rowWidth = ICON_SIZE + GAP + font.width(client.getNickname());
            if (client.hasJoinHighlight()) {
                rowWidth += ICON_SIZE + GAP;
            }
            contentWidth = max(contentWidth, rowWidth);
        }

        if (moreText != null) {
            contentWidth = max(contentWidth, font.width(moreText));
        }

        return contentWidth + PADDING * 2;
    }

    private Icon getChannelIcon(@NonNull Channel channel) {
        boolean subscribed = channel.isSubscribed();

        if (channel.isFull()) {
            return subscribed ? CHANNEL_RED_SUBSCRIBED : CHANNEL_RED;
        }

        if (channel.isPasswordProtected()) {
            return subscribed ? CHANNEL_YELLOW_SUBSCRIBED : CHANNEL_YELLOW;
        }

        return subscribed ? CHANNEL_GREEN_SUBSCRIBED : CHANNEL_GREEN;
    }

    private String getChannelName(@NonNull Channel channel) {
        String channelName = channel.getName();
        return channelName.isEmpty() ? "TeamSpeak" : channelName;
    }

    private Icon getIcon(@NonNull Client client) {
        if (client.isLocallyMuted()) {
            return LOCALLY_MUTED;
        }

        if (client.isOutputHardwareDisabled()) {
            return HARDWARE_OUTPUT_MUTED;
        }

        if (client.isOutputMuted()) {
            return OUTPUT_MUTED;
        }

        if (client.isInputHardwareDisabled()) {
            return HARDWARE_INPUT_MUTED;
        }

        if (client.isInputMuted()) {
            return INPUT_MUTED;
        }

        if (client.isChannelCommander()) {
            return client.isTalking() ? PLAYER_COMMANDER_ON : PLAYER_COMMANDER_OFF;
        }

        return client.isTalking() ? PLAYER_ON : PLAYER_OFF;
    }
}
