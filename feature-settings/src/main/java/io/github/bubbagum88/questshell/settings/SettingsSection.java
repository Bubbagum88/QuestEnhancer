package io.github.bubbagum88.questshell.settings;

import android.content.Context;
import android.view.View;

/** One section of the Settings feature. Each is self-contained (spec 05). */
interface SettingsSection {
    String title();

    /** Builds the section's view fresh each time it opens. */
    View createView(Context context);
}
