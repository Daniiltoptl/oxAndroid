/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import org.telegram.messenger.MessageObject;

/**
 * A ⇄ B loop of the playing track (desktop audio_looper_enabled): the first tap marks A at the current
 * position, the second marks B, the third turns the loop off. Playback past B jumps back to A.
 */
public final class OxAudioLoop {

    private static long dialogId;
    private static int messageId;
    private static long startMs = -1;
    private static long endMs = -1;

    private OxAudioLoop() {
    }

    private static boolean same(MessageObject message) {
        return message != null && message.getDialogId() == dialogId && message.getId() == messageId;
    }

    /** 0 off, 1 A is set, 2 A and B are set (looping). */
    public static int state(MessageObject message) {
        if (!same(message) || startMs < 0) {
            return 0;
        }
        return endMs > startMs ? 2 : 1;
    }

    public static void next(MessageObject message) {
        if (message == null) {
            return;
        }
        final long position = message.audioPositionMs;
        switch (state(message)) {
            case 0:
                dialogId = message.getDialogId();
                messageId = message.getId();
                startMs = Math.max(0, position);
                endMs = -1;
                break;
            case 1:
                if (position > startMs + 500) {
                    endMs = position;
                } else {
                    startMs = Math.max(0, position);
                }
                break;
            default:
                startMs = -1;
                endMs = -1;
                break;
        }
    }

    public static long startMs() {
        return startMs;
    }

    /** True when playback of the message has passed B and should jump back to A. */
    public static boolean shouldJump(MessageObject message, long positionMs) {
        return OxConfig.getBool("audio_looper_enabled") && state(message) == 2 && positionMs >= endMs;
    }
}
