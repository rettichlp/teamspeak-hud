package de.rettichlp.teamspeakhud.teamspeak.command;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Map;

import static de.rettichlp.teamspeakhud.teamspeak.command.TeamSpeakCommand.parseEntry;
import static de.rettichlp.teamspeakhud.teamspeak.command.TeamSpeakCommand.splitEntries;
import static java.lang.Integer.parseInt;

/**
 * {@code clientlist}: the ID of the channel a single client is currently in, or {@code null} if the client is not connected.
 */
public record ClientChannelQuery(int clientId) implements TeamSpeakCommand<Integer> {

    @Override
    public @NonNull String commandLine() {
        return "clientlist";
    }

    @Override
    public @Nullable Integer parseResponse(@NonNull String responseLine) {
        for (String rawEntry : splitEntries(responseLine)) {
            Map<String, String> values = parseEntry(rawEntry);
            String clid = values.get("clid");
            String cid = values.get("cid");
            if (clid == null || cid == null || parseInt(clid) != this.clientId) {
                continue;
            }

            return parseInt(cid);
        }

        return null;
    }
}
