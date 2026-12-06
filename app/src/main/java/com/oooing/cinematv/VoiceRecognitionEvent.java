package com.oooing.cinematv;

import java.util.LinkedHashSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A final, physical-remote recognition event from the Xiaomi voice process. */
final class VoiceRecognitionEvent {
    private static final Pattern EVENT = Pattern.compile(
            "^\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2}\\.\\d{3}\\s+\\d+\\s+\\d+\\s+I\\s+"
                    + "=vc=en=arp=\\s*:\\s*NEAR_FIELD_callback\\s*\\|\\s*\\[performance\\]:\\s*"
                    + "onAsrResult:\\s*(.*?)\\s*,\\s*isFinal\\s*=\\s*true\\s*,\\s*"
                    + "isNlpRequest\\s*=\\s*false\\s*,\\s*dialogId\\s*=\\s*([^\\s,]+)\\s*$");
    private static final Pattern FINAL = Pattern.compile("isFinal\\s*=\\s*true(?:\\s*,|\\s*$)");
    final String query;
    final String dialogId;

    private VoiceRecognitionEvent(String query, String dialogId) {
        this.query = query;
        this.dialogId = dialogId;
    }

    static VoiceRecognitionEvent parse(String line) {
        if (line == null) return null;
        Matcher match = EVENT.matcher(line);
        if (!match.matches()) return null;
        String query = match.group(1).trim();
        String dialogId = match.group(2).trim();
        if (query.isEmpty() || dialogId.equals("null")) return null;
        return new VoiceRecognitionEvent(query, dialogId);
    }

    static boolean isIncompleteFinalLine(String line) {
        return line != null && line.contains("=vc=en=arp=")
                && line.contains("NEAR_FIELD_callback") && line.contains("onAsrResult:")
                && FINAL.matcher(line).find()
                && !line.matches(".*isNlpRequest\\s*=\\s*true.*") && parse(line) == null;
    }

    /** Keep only a bounded set of recent session IDs, never recognition text. */
    static final class RecentDialogs {
        private final LinkedHashSet<String> ids = new LinkedHashSet<>();

        boolean accept(VoiceRecognitionEvent event) {
            if (!ids.add(event.dialogId)) return false;
            if (ids.size() > 64) ids.remove(ids.iterator().next());
            return true;
        }
    }
}
