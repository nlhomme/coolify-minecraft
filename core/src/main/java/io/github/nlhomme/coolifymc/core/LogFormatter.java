package io.github.nlhomme.coolifymc.core;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Turns Coolify logs into lines for chat and pages for written books. */
public final class LogFormatter {
    private static final Pattern ANSI = Pattern.compile("\u001B\\[[0-9;?]*[ -/]*[@-~]");
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\n\t]]");

    private LogFormatter() {
    }

    /** Removes ANSI color codes and control characters, and turns tabs into spaces. */
    public static String clean(String text) {
        if (text == null) {
            return "";
        }
        String s = ANSI.matcher(text).replaceAll("");
        s = s.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "  ");
        return CONTROL.matcher(s).replaceAll("");
    }

    /** Splits a log into cleaned, non-empty lines. */
    public static List<String> lines(String text) {
        List<String> out = new ArrayList<>();
        for (String line : clean(text).split("\n")) {
            if (!line.isBlank()) {
                out.add(line.stripTrailing());
            }
        }
        return out;
    }

    /** The visible lines of a deployment log, in order. Hidden entries (debug output) are skipped. */
    public static List<String> deploymentLines(Deployment deployment) {
        List<String> out = new ArrayList<>();
        for (Deployment.LogEntry e : deployment.logs()) {
            if (e.hidden()) {
                continue;
            }
            String prefix = "stderr".equals(e.type()) ? "! " : "";
            for (String line : lines(e.output())) {
                out.add(prefix + line);
            }
        }
        return out;
    }

    /** The last {@code n} items of a list. */
    public static List<String> tail(List<String> lines, int n) {
        if (n <= 0 || lines.size() <= n) {
            return lines;
        }
        return new ArrayList<>(lines.subList(lines.size() - n, lines.size()));
    }

    /** Cuts a line to {@code max} characters, with an ellipsis when it was longer. */
    public static String truncate(String line, int max) {
        return line.length() <= max ? line : line.substring(0, Math.max(0, max - 1)) + "…";
    }

    /**
     * Lays lines out as book pages.
     *
     * <p>A written book page holds roughly 14 rows of about 19 characters in the default font. The
     * width depends on the characters, so this is an approximation: long lines are wrapped at
     * {@code width} characters and each page holds at most {@code rows} rows. When there are more
     * than {@code maxPages} pages, the oldest are dropped, because the end of a log matters most.
     */
    public static List<String> bookPages(List<String> lines, int width, int rows, int maxPages) {
        List<String> wrapped = new ArrayList<>();
        for (String line : lines) {
            String rest = line;
            while (rest.length() > width) {
                int cut = rest.lastIndexOf(' ', width);
                if (cut <= width / 2) {
                    cut = width;
                }
                wrapped.add(rest.substring(0, cut));
                rest = rest.substring(cut).stripLeading();
            }
            wrapped.add(rest);
        }
        List<String> pages = new ArrayList<>();
        for (int i = 0; i < wrapped.size(); i += rows) {
            pages.add(String.join("\n", wrapped.subList(i, Math.min(wrapped.size(), i + rows))));
        }
        if (pages.isEmpty()) {
            pages.add("(empty log)");
        }
        if (pages.size() > maxPages) {
            pages = new ArrayList<>(pages.subList(pages.size() - maxPages, pages.size()));
        }
        return pages;
    }
}
