package com.oooing.cinematv;

import org.junit.Test;

import static org.junit.Assert.*;

public class VoiceRecognitionEventTest {
    private String event(String text, String dialog) {
        return "11-15 12:40:01.123  4087  6359 I =vc=en=arp=: NEAR_FIELD_callback | [performance]: onAsrResult: "
                + text + ", isFinal = true, isNlpRequest = false, dialogId = " + dialog;
    }

    @Test public void acceptsBareFilmNameWithoutACommandPrefix() {
        VoiceRecognitionEvent result = VoiceRecognitionEvent.parse(event("  沙丘  ", "dialog-1"));
        assertNotNull(result);
        assertEquals("沙丘", result.query);
        assertEquals("dialog-1", result.dialogId);
        assertEquals("搜索", VoiceRecognitionEvent.parse(event("搜索", "dialog-2")).query);
    }

    @Test public void preservesWholeTitlesIncludingSearchWords() {
        assertEquals("搜索者", VoiceRecognitionEvent.parse(event("搜索者", "a")).query);
        assertEquals("搜索", VoiceRecognitionEvent.parse(event("搜索", "b")).query);
        assertEquals("星际穿越", VoiceRecognitionEvent.parse(event("星际穿越", "c")).query);
    }

    @Test public void onlyAcceptsFinalPhysicalRemoteRecognition() {
        String line = event("沙丘", "a");
        assertNull(VoiceRecognitionEvent.parse(line.replace("isFinal = true", "isFinal = false")));
        assertNull(VoiceRecognitionEvent.parse(line.replace("isNlpRequest = false", "isNlpRequest = true")));
        assertNull(VoiceRecognitionEvent.parse(line.replace("NEAR_FIELD_callback", "FAR_FIELD_callback")));
        assertNull(VoiceRecognitionEvent.parse(line.replace("=vc=en=arp=", "other-tag")));
        assertNull(VoiceRecognitionEvent.parse("onAsrResult: 沙丘, isFinal = true, isNlpRequest = false, dialogId = a"));
    }

    @Test public void rejectsMissingTextAndTruncatedEvents() {
        assertNull(VoiceRecognitionEvent.parse(event("", "a")));
        assertNull(VoiceRecognitionEvent.parse(event("沙丘", "null")));
        String truncated = event("沙丘", "a").replace(", dialogId = a", "");
        assertNull(VoiceRecognitionEvent.parse(truncated));
        assertTrue(VoiceRecognitionEvent.isIncompleteFinalLine(truncated));
        assertFalse(VoiceRecognitionEvent.isIncompleteFinalLine(event("沙丘", "a").replace("isFinal = true", "isFinal = false")));
        assertFalse(VoiceRecognitionEvent.isIncompleteFinalLine(event("沙丘", "a").replace("isNlpRequest = false", "isNlpRequest = true")));
    }

    @Test public void suppressesDuplicateDialogButAllowsRepeatingTheSameFilm() {
        VoiceRecognitionEvent.RecentDialogs recent = new VoiceRecognitionEvent.RecentDialogs();
        assertTrue(recent.accept(VoiceRecognitionEvent.parse(event("沙丘", "first"))));
        assertFalse(recent.accept(VoiceRecognitionEvent.parse(event("沙丘", "first"))));
        assertTrue(recent.accept(VoiceRecognitionEvent.parse(event("沙丘", "second"))));
    }
}
