/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.app.Activity;
import android.graphics.Bitmap;
import android.util.SparseArray;

import com.google.android.gms.vision.Frame;
import com.google.android.gms.vision.text.TextBlock;
import com.google.android.gms.vision.text.TextRecognizer;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.BulletinFactory;

/**
 * Text recognition from images (desktop: ocr_enabled / ocr_show_button).
 * Uses the on-device Play Services Vision text recognizer, nothing is uploaded.
 */
public final class OxOcr {

    private OxOcr() {
    }

    public static boolean enabled() {
        return OxConfig.getBool("ocr_enabled") && OxConfig.getBool("ocr_show_button");
    }

    public static void recognize(Activity activity, Bitmap source) {
        if (activity == null) {
            return;
        }
        if (source == null || source.isRecycled()) {
            BulletinFactory.global().createErrorBulletin(LocaleController.getString(R.string.OxOcrNoImage)).show();
            return;
        }
        final Bitmap bitmap;
        try {
            bitmap = source.copy(Bitmap.Config.ARGB_8888, false);
        } catch (Throwable e) {
            BulletinFactory.global().createErrorBulletin(LocaleController.getString(R.string.OxOcrNoImage)).show();
            return;
        }
        final AlertDialog progress = new AlertDialog(activity, AlertDialog.ALERT_TYPE_SPINNER);
        progress.setCanCancel(false);
        progress.show();
        Utilities.globalQueue.postRunnable(() -> {
            String text = null;
            boolean failed = false;
            TextRecognizer recognizer = null;
            try {
                recognizer = new TextRecognizer.Builder(activity.getApplicationContext()).build();
                if (!recognizer.isOperational()) {
                    failed = true;
                } else {
                    final SparseArray<TextBlock> blocks = recognizer.detect(new Frame.Builder().setBitmap(bitmap).build());
                    final StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < blocks.size(); i++) {
                        final TextBlock block = blocks.valueAt(i);
                        if (block == null || block.getValue() == null) {
                            continue;
                        }
                        if (sb.length() > 0) {
                            sb.append('\n');
                        }
                        sb.append(block.getValue());
                    }
                    text = sb.toString().trim();
                }
            } catch (Throwable e) {
                FileLog.e(e);
                failed = true;
            } finally {
                if (recognizer != null) {
                    try {
                        recognizer.release();
                    } catch (Throwable ignore) {
                    }
                }
                bitmap.recycle();
            }
            final String result = text;
            final boolean error = failed;
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    progress.dismiss();
                } catch (Throwable ignore) {
                }
                if (activity.isFinishing()) {
                    return;
                }
                if (error) {
                    BulletinFactory.global().createErrorBulletin(LocaleController.getString(R.string.OxOcrFailed)).show();
                } else if (result == null || result.isEmpty()) {
                    BulletinFactory.global().createErrorBulletin(LocaleController.getString(R.string.OxOcrEmpty)).show();
                } else {
                    showResult(activity, result);
                }
            });
        });
    }

    private static void showResult(Activity activity, String text) {
        new AlertDialog.Builder(activity)
            .setTitle(LocaleController.getString(R.string.OxOcrTitle))
            .setMessage(text)
            .setPositiveButton(LocaleController.getString(R.string.OxOcrCopy), (d, w) -> {
                AndroidUtilities.addToClipboard(text);
                BulletinFactory.global().createCopyBulletin(LocaleController.getString(R.string.OxOcrCopied)).show();
            })
            .setNegativeButton(LocaleController.getString(R.string.Close), null)
            .show();
    }
}
