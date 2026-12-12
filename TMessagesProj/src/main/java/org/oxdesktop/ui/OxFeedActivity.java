/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.oxdesktop.OxConfig;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RadialProgressView;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;

/** Channel feed (desktop extera_feed): latest posts of subscribed channels in one list. */
public class OxFeedActivity extends BaseFragment {

    private static final int MAX_CHANNELS = 40;
    private static final int PER_CHANNEL = 10;
    private static final int MAX_POSTS = 300;
    private static final int MENU_REFRESH = 1;
    private static final int MENU_CATEGORIES = 2;

    private final ArrayList<MessageObject> posts = new ArrayList<>();
    private RecyclerListView listView;
    private RadialProgressView progress;
    private TextView emptyView;
    private int loadGeneration;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(getString(R.string.OxFeed));
        actionBar.createMenu().addItem(MENU_CATEGORIES, R.drawable.msg_folders);
        actionBar.createMenu().addItem(MENU_REFRESH, R.drawable.msg_retry);
        updateSubtitle();
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == MENU_REFRESH) {
                    load();
                } else if (id == MENU_CATEGORIES) {
                    OxFeedCategories.showMenu(OxFeedActivity.this, () -> {
                        updateSubtitle();
                        load();
                    });
                }
            }
        });

        final FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        listView = new RecyclerListView(context);
        listView.setLayoutManager(new LinearLayoutManager(context));
        listView.setAdapter(new Adapter());
        listView.setOnItemClickListener((view, position) -> {
            if (position < 0 || position >= posts.size()) {
                return;
            }
            final MessageObject mo = posts.get(position);
            final Bundle args = new Bundle();
            args.putLong("chat_id", -mo.getDialogId());
            args.putInt("message_id", mo.getId());
            presentFragment(new ChatActivity(args));
        });
        listView.setOnItemLongClickListener((view, position) -> {
            if (position < 0 || position >= posts.size() || getParentActivity() == null) {
                return false;
            }
            final long channelId = -posts.get(position).getDialogId();
            showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setItems(new CharSequence[]{getString(R.string.OxFeedHideChannel)}, (d, which) -> {
                    setHidden(channelId, true);
                    for (int i = posts.size() - 1; i >= 0; i--) {
                        if (-posts.get(i).getDialogId() == channelId) {
                            posts.remove(i);
                        }
                    }
                    updateViews(false);
                })
                .create());
            return true;
        });
        root.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        emptyView = new TextView(context);
        emptyView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        emptyView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setText(getString(R.string.OxFeedEmpty));
        emptyView.setVisibility(View.GONE);
        root.addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 32, 0, 32, 0));

        progress = new RadialProgressView(context);
        root.addView(progress, LayoutHelper.createFrame(48, 48, Gravity.CENTER));

        fragmentView = root;
        load();
        return fragmentView;
    }

    private void updateSubtitle() {
        final OxFeedCategories.Category category = OxFeedCategories.current();
        actionBar.setSubtitle(category != null ? OxFeedCategories.title(category) : null);
    }

    /** feed_hidden: comma-separated channel ids left out of the feed. */
    static boolean isHidden(long channelId) {
        for (String item : OxConfig.getString("feed_hidden").split(",")) {
            if (item.trim().equals(String.valueOf(channelId))) {
                return true;
            }
        }
        return false;
    }

    static void setHidden(long channelId, boolean hidden) {
        final StringBuilder sb = new StringBuilder();
        for (String item : OxConfig.getString("feed_hidden").split(",")) {
            final String t = item.trim();
            if (t.isEmpty() || t.equals(String.valueOf(channelId))) {
                continue;
            }
            sb.append(sb.length() > 0 ? "," : "").append(t);
        }
        if (hidden) {
            sb.append(sb.length() > 0 ? "," : "").append(channelId);
        }
        OxConfig.setString("feed_hidden", sb.toString());
    }

    /** Desktop feed_unread_counter: unread posts in the feed's channels, 0 when the counter is off. */
    public static int unreadCount(int account) {
        if (!OxConfig.getBool("feed_unread_counter")) {
            return 0;
        }
        final boolean archived = OxConfig.getBool("feed_include_archived");
        final org.telegram.messenger.MessagesController controller = org.telegram.messenger.MessagesController.getInstance(account);
        int count = 0;
        int channels = 0;
        for (TLRPC.Dialog d : new ArrayList<>(controller.getAllDialogs())) {
            if (d == null || d.id >= 0 || (!archived && d.folder_id == 1)) {
                continue;
            }
            final TLRPC.Chat chat = controller.getChat(-d.id);
            if (chat == null || !ChatObject.isChannelAndNotMegaGroup(chat) || ChatObject.isNotInChat(chat) || isHidden(chat.id) || !OxFeedCategories.allows(chat.id)) {
                continue;
            }
            count += Math.max(0, d.unread_count);
            if (++channels >= MAX_CHANNELS) {
                break;
            }
        }
        return count;
    }

    private ArrayList<TLRPC.Chat> channels() {
        final boolean archived = OxConfig.getBool("feed_include_archived");
        final ArrayList<TLRPC.Chat> result = new ArrayList<>();
        final ArrayList<TLRPC.Dialog> dialogs = new ArrayList<>(getMessagesController().getAllDialogs());
        for (TLRPC.Dialog d : dialogs) {
            if (d == null || d.id >= 0 || (!archived && d.folder_id == 1)) {
                continue;
            }
            final TLRPC.Chat chat = getMessagesController().getChat(-d.id);
            if (chat == null || !ChatObject.isChannelAndNotMegaGroup(chat) || ChatObject.isNotInChat(chat) || isHidden(chat.id) || !OxFeedCategories.allows(chat.id)) {
                continue;
            }
            result.add(chat);
            if (result.size() >= MAX_CHANNELS) {
                break;
            }
        }
        return result;
    }

    private void load() {
        final int generation = ++loadGeneration;
        final ArrayList<TLRPC.Chat> chats = channels();
        posts.clear();
        updateViews(true);
        if (chats.isEmpty()) {
            updateViews(false);
            return;
        }
        final ArrayList<MessageObject> collected = new ArrayList<>();
        final HashSet<Long> seen = new HashSet<>();
        final int[] left = {chats.size()};
        for (TLRPC.Chat chat : chats) {
            final TLRPC.TL_messages_getHistory req = new TLRPC.TL_messages_getHistory();
            req.peer = getMessagesController().getInputPeer(-chat.id);
            req.limit = PER_CHANNEL;
            getConnectionsManager().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                if (generation != loadGeneration) {
                    return;
                }
                if (response instanceof TLRPC.messages_Messages) {
                    final TLRPC.messages_Messages res = (TLRPC.messages_Messages) response;
                    getMessagesController().putUsers(res.users, false);
                    getMessagesController().putChats(res.chats, false);
                    for (TLRPC.Message m : res.messages) {
                        if (m == null || m instanceof TLRPC.TL_messageService || m instanceof TLRPC.TL_messageEmpty) {
                            continue;
                        }
                        final long key = (((long) m.id) << 20) ^ chat.id;
                        if (!seen.add(key)) {
                            continue;
                        }
                        collected.add(new MessageObject(currentAccount, m, false, false));
                    }
                }
                if (--left[0] == 0) {
                    Collections.sort(collected, (a, b) -> Integer.compare(b.messageOwner.date, a.messageOwner.date));
                    posts.clear();
                    posts.addAll(collected.subList(0, Math.min(MAX_POSTS, collected.size())));
                    updateViews(false);
                }
            }));
        }
    }

    private void updateViews(boolean loading) {
        if (listView == null) {
            return;
        }
        listView.getAdapter().notifyDataSetChanged();
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        emptyView.setVisibility(!loading && posts.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private class Adapter extends RecyclerListView.SelectionAdapter {

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return true;
        }

        @Override
        public int getItemCount() {
            return posts.size();
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            final Context context = parent.getContext();
            final LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(10), dp(14), dp(10));
            card.setBackground(Theme.createSelectorWithBackgroundDrawable(Theme.getColor(Theme.key_windowBackgroundWhite), Theme.getColor(Theme.key_listSelector)));

            final LinearLayout header = new LinearLayout(context);
            header.setOrientation(LinearLayout.HORIZONTAL);
            final TextView title = new TextView(context);
            title.setTypeface(AndroidUtilities.bold());
            title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            header.addView(title, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
            final TextView date = new TextView(context);
            date.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            date.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
            header.addView(date, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 8, 0, 0, 0));
            card.addView(header, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

            final TextView text = new TextView(context);
            text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            text.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            text.setMaxLines(6);
            text.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(text, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0));

            final FrameLayout wrapper = new FrameLayout(context);
            wrapper.addView(card, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 0, 0, 0, 6));
            wrapper.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            wrapper.setTag(new TextView[]{title, date, text});
            return new RecyclerListView.Holder(wrapper);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            final TextView[] views = (TextView[]) holder.itemView.getTag();
            final MessageObject mo = posts.get(position);
            final TLRPC.Chat chat = getMessagesController().getChat(-mo.getDialogId());
            views[0].setText(chat != null ? chat.title : "");
            views[1].setText(LocaleController.formatDateTime(mo.messageOwner.date, true));
            CharSequence body;
            if (mo.isPhoto() || mo.isVideo() || mo.getDocument() != null) {
                final String kind = mo.isPhoto() ? getString(R.string.AttachPhoto) : mo.isVideo() ? getString(R.string.AttachVideo) : getString(R.string.AttachDocument);
                body = mo.caption != null && mo.caption.length() > 0 ? kind + "\n" + mo.caption : kind;
            } else {
                body = mo.messageText;
            }
            views[2].setText(body == null ? "" : body);
        }
    }
}
