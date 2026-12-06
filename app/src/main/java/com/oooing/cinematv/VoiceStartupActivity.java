package com.oooing.cinematv;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;

/** Invoked by the TV's existing startup helper without opening the film library. */
public final class VoiceStartupActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        boolean enabled = GlobalVoiceService.isEnabled(this);
        boolean granted = GlobalVoiceService.hasPermission(this);
        Log.i("CinemaVoice", "startup_wake enabled=" + enabled + " permission=" + granted);
        if (enabled && granted) GlobalVoiceService.sync(this);
        // Theme.NoDisplay must finish before onResume on Android 6.
        finish();
    }
}
