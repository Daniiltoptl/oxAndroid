/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

/**
 * Replies to messages that are still being sent (desktop queue_reply): the reply waits until the
 * replied message gets its server id, then goes out with that id. If the message fails, the reply is
 * sent without the reply link rather than dropped.
 */
public final class OxQueueReply {

    private static final class Pending {
        final int account;
        final int tempId;
        final SendMessagesHelper.SendMessageParams params;

        Pending(int account, int tempId, SendMessagesHelper.SendMessageParams params) {
            this.account = account;
            this.tempId = tempId;
            this.params = params;
        }
    }

    private static final ArrayList<Pending> pending = new ArrayList<>();
    private static final boolean[] observing = new boolean[16];

    private OxQueueReply() {
    }

    /** True if the send was queued until the replied message is on the server. */
    public static boolean defer(int account, SendMessagesHelper.SendMessageParams params) {
        if (params == null || params.replyToMsg == null || params.replyToMsg.getId() >= 0 || params.replyToMsg.scheduled
                || !OxConfig.getBool("queue_reply") || account < 0 || account >= observing.length) {
            return false;
        }
        pending.add(new Pending(account, params.replyToMsg.getId(), params));
        if (!observing[account]) {
            observing[account] = true;
            final NotificationCenter.NotificationCenterDelegate delegate = (id, acc, args) -> {
                if (id == NotificationCenter.messageReceivedByServer && args.length > 2 && args[0] instanceof Integer && args[2] instanceof TLRPC.Message) {
                    release(acc, (Integer) args[0], (TLRPC.Message) args[2]);
                } else if (id == NotificationCenter.messageSendError && args.length > 0 && args[0] instanceof Integer) {
                    release(acc, (Integer) args[0], null);
                }
            };
            NotificationCenter.getInstance(account).addObserver(delegate, NotificationCenter.messageReceivedByServer);
            NotificationCenter.getInstance(account).addObserver(delegate, NotificationCenter.messageSendError);
        }
        return true;
    }

    private static void release(int account, int tempId, TLRPC.Message sent) {
        for (int i = 0; i < pending.size(); i++) {
            final Pending p = pending.get(i);
            if (p.account != account || p.tempId != tempId) {
                continue;
            }
            pending.remove(i);
            i--;
            if (sent != null) {
                p.params.replyToMsg = new MessageObject(account, sent, false, false);
            } else {
                p.params.replyToMsg = null;
                p.params.replyQuote = null;
            }
            AndroidUtilities.runOnUIThread(() -> SendMessagesHelper.getInstance(account).sendMessage(p.params));
        }
    }
}
