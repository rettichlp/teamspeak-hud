package de.rettichlp.teamspeakhud.gui;

import de.rettichlp.teamspeakhud.teamspeak.TeamSpeakClient;
import de.rettichlp.teamspeakhud.teamspeak.model.Client;
import lombok.RequiredArgsConstructor;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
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
import static java.lang.Math.max;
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

    private static final int PADDING = 4;
    private static final int GAP = 2;
    private static final int ROW_HEIGHT = 9 + 2 * GAP;
    private static final int ICON_SIZE = 9;
    private static final Identifier WAVE_SPRITE = fromNamespaceAndPath(MOD_ID, "teamspeak/wave");

    private final TeamSpeakClient client;

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics, @NonNull DeltaTracker deltaTracker) {
        if (!configuration.isEnabled() || !this.client.isConnected()) {
            return;
        }

        List<Client> allTeamSpeakUsers = this.client.getChannel().getClientList();
        if (allTeamSpeakUsers.isEmpty()) {
            return;
        }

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
        int width = getWidth(font, visibleClients, moreText);
        int height = PADDING * 2 + ROW_HEIGHT * (rowCount + 1);

        int x = graphics.guiWidth() - 2 - width;
        int y = graphics.guiHeight() - 12 - PADDING - height; // 12 = chat input height

        int rowX = x + PADDING;
        int rowY = y + PADDING;

        int backgroundColor = black(minecraft.options.textBackgroundOpacity().get().floatValue());
        graphics.fill(x, y, x + width, y + height, backgroundColor);

        getChannelIcon().draw(graphics, rowX, rowY + ROW_HEIGHT / 2 - ICON_SIZE / 2, ICON_SIZE);
        graphics.text(font, getChannelName(), rowX + ICON_SIZE + GAP, rowY + ROW_HEIGHT / 2 - font.lineHeight / 2, GRAY.brighter().getRGB());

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
    }

    private int getWidth(@NonNull Font font, @NonNull Iterable<Client> clients, String moreText) {
        int contentWidth = ICON_SIZE + GAP + font.width(getChannelName());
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

    private Icon getChannelIcon() {
        boolean subscribed = this.client.getChannel().isSubscribed();

        if (this.client.getChannel().isFull()) {
            return subscribed ? CHANNEL_RED_SUBSCRIBED : CHANNEL_RED;
        }

        if (this.client.getChannel().isPasswordProtected()) {
            return subscribed ? CHANNEL_YELLOW_SUBSCRIBED : CHANNEL_YELLOW;
        }

        return subscribed ? CHANNEL_GREEN_SUBSCRIBED : CHANNEL_GREEN;
    }

    private String getChannelName() {
        String channelName = this.client.getChannel().getName();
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
