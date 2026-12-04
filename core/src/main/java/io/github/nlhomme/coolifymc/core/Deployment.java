package io.github.nlhomme.coolifymc.core;

import java.util.List;
import java.util.Locale;

/**
 * One application deployment, from {@code GET /api/v1/deployments/{uuid}} or
 * {@code GET /api/v1/deployments/applications/{uuid}}.
 *
 * @param logs the deployment log entries. Empty when the token lacks {@code read:sensitive},
 *             because Coolify then hides the {@code logs} field.
 */
public record Deployment(
        String deploymentUuid,
        String applicationId,
        String applicationName,
        String status,
        String commit,
        String commitMessage,
        String createdAt,
        boolean logsVisible,
        List<LogEntry> logs) {

    /** True once the deployment can no longer change: finished, failed, cancelled or skipped. */
    public boolean isDone() {
        String s = status == null ? "" : status.toLowerCase(Locale.ROOT);
        return s.equals("finished") || s.equals("failed") || s.startsWith("cancelled") || s.equals("skipped");
    }

    /** One entry of the deployment log, as Coolify stores it. */
    public record LogEntry(String command, String output, String type, String timestamp, boolean hidden) {
    }
}
