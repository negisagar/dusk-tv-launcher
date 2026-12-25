package com.gathin.tvhome;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * Lightweight entry trampoline for LEANBACK_LAUNCHER and OnePlus TV's custom HOME category so
 * launches from OEM keys or app drawers always route into Android's single Home task (Stack #0)
 * instead of spawning a second MainActivity instance in a standard task stack.
 */
public final class HomeAliasActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent home = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .setPackage(getPackageName())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (getPackageManager().resolveActivity(home, 0) == null) {
            home = new Intent(this, MainActivity.class)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        }
        startActivity(home);
        finish();
    }
}
