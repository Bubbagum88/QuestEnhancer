package io.github.bubbagum88.questshell.settings;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;

import io.github.bubbagum88.questshell.core.Root;

import java.util.Map;

/**
 * A settings section that drives a root tool (spec 06). Opening it checks
 * root, then the tool, then reads the tool's status, all off the main
 * thread. Quest Shell keeps no state of its own: every change runs the
 * tool and the controls are rebuilt from a fresh status.
 */
abstract class RootSection implements SettingsSection {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** The tool to look for with {@code command -v}, or null for none. */
    abstract String tool();

    /** What to tell the user when the tool is missing. */
    abstract String missingToolText();

    /** The command that prints {@code key=value} status lines. */
    abstract String statusCommand();

    /** Turns the status command's output into keys and values. */
    Map<String, String> parse(String output) { return Root.keyValues(output); }

    /** Adds the controls for this status to {@code box}. */
    abstract void fill(Context context, LinearLayout box, Map<String, String> status);

    private LinearLayout box;
    private Context context;

    @Override
    public final View createView(Context context) {
        this.context = context;
        box = Ui.column(context);
        refresh(null);
        return box;
    }

    /**
     * Runs a command as root, then re-reads the status. The command's output
     * is shown when it fails, or always with {@code showOutput}.
     */
    final void run(String command, long timeoutSeconds, boolean showOutput) {
        if (command == null) return;
        box.removeAllViews();
        box.addView(Ui.text(context, "Working..."));
        new Thread(() -> {
            Root.Result result = Root.run(command, timeoutSeconds);
            String note = !result.ok()
                    ? "Failed (exit " + result.code + "):\n" + result.output.trim()
                    : showOutput ? result.output.trim() : null;
            MAIN.post(() -> refresh(note));
        }, "questshell-root").start();
    }

    final void run(String command) { run(command, 30, false); }

    private void refresh(String note) {
        box.removeAllViews();
        box.addView(Ui.text(context, "Checking root..."));
        new Thread(() -> {
            String problem = null;
            Map<String, String> status = null;
            if (!Root.available()) {
                problem = "Needs root. Allow Quest Shell in Magisk's prompt and pick \"Forever\" "
                        + "(a \"Once\" grant is lost at reboot), then open this again.";
            } else if (tool() != null && !Root.hasTool(tool())) {
                problem = missingToolText();
            } else {
                Root.Result result = Root.run(statusCommand(), 30);
                if (result.ok()) status = parse(result.output);
                else problem = "Couldn't read the status (exit " + result.code + "):\n" + result.output.trim();
            }
            String shownProblem = problem;
            Map<String, String> shownStatus = status;
            MAIN.post(() -> {
                box.removeAllViews();
                if (note != null) box.addView(Ui.text(context, note));
                if (shownProblem != null) box.addView(Ui.text(context, shownProblem));
                else fill(context, box, shownStatus);
            });
        }, "questshell-root").start();
    }
}
