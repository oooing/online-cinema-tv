package io.github.ylsislove.mui.adbkeeper;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

public final class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Keeper.enableAdb(this, "activity");
        BootReceiver.scheduleRetries(this);
        try {
            startActivity(new Intent().setComponent(new ComponentName(
                    "com.oooing.cinematv", "com.oooing.cinematv.VoiceStartupActivity"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            Log.i("MuiAdbKeeper", "Voice startup requested");
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            // The optional cinema app may be absent or an older version; ADB still works.
            Log.i("MuiAdbKeeper", "Voice startup unavailable");
        }
        finish();
    }
}
