/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.app.Activity;
import android.os.Build;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.AlertDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Crash handler from the desktop (extera_crash_handler): an uncaught exception is written to
 * files/ox_last_crash.txt, and the next launch offers to send the report to the developer.
 */
public final class OxCrash {

    private static final String FILE = "ox_last_crash.txt";
    private static final String DEVELOPER = "https://t.me/radoqi";
    private static boolean installed;
    private static boolean shown;

    private OxCrash() {
    }

    private static File file() {
        return new File(ApplicationLoader.applicationContext.getFilesDir(), FILE);
    }

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, exception) -> {
            try {
                write(thread, exception);
            } catch (Throwable ignore) {
            }
            if (previous != null) {
                previous.uncaughtException(thread, exception);
            }
        });
    }

    private static void write(Thread thread, Throwable exception) throws Exception {
        final StringWriter sw = new StringWriter();
        final PrintWriter pw = new PrintWriter(sw);
        pw.println("oxDesktop for Android " + BuildVars.BUILD_VERSION_STRING + ", " + ApplicationLoader.applicationContext.getPackageName());
        pw.println("Time: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(new Date()));
        pw.println("Device: " + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        pw.println("Thread: " + thread.getName());
        pw.println();
        exception.printStackTrace(pw);
        pw.flush();
        try (FileOutputStream out = new FileOutputStream(file())) {
            out.write(sw.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Shows the report of the previous crash once, then deletes it. */
    public static void showIfNeeded(Activity activity) {
        if (shown || activity == null || activity.isFinishing()) {
            return;
        }
        shown = true;
        final File f = file();
        if (!f.exists()) {
            return;
        }
        final String report;
        try {
            report = new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            FileLog.e(e);
            return;
        } finally {
            f.delete();
        }
        final String preview = report.length() > 1500 ? report.substring(0, 1500) + "\n…" : report;
        try {
            new AlertDialog.Builder(activity)
                .setTitle(LocaleController.getString(R.string.OxCrashTitle))
                .setMessage(LocaleController.getString(R.string.OxCrashOffer) + "\n\n" + preview)
                .setPositiveButton(LocaleController.getString(R.string.Copy), (d, w) -> AndroidUtilities.addToClipboard(report))
                .setNeutralButton(LocaleController.getString(R.string.OxCrashOpen), (d, w) -> {
                    AndroidUtilities.addToClipboard(report);
                    Browser.openUrl(activity, DEVELOPER);
                })
                .setNegativeButton(LocaleController.getString(R.string.Close), null)
                .show();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
}
