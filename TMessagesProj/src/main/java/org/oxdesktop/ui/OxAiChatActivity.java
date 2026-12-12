/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.oxdesktop.OxAi;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

/** AI chat window (desktop extera_ai_chat). */
public class OxAiChatActivity extends BaseFragment {

    private static final int MENU_CLEAR = 1;

    private ScrollView scrollView;
    private LinearLayout messagesLayout;
    private EditTextBoldCursor input;
    private ImageView sendButton;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(getString(R.string.OxAiChat));
        actionBar.setSubtitle(OxAi.PROVIDERS[OxAi.provider()] + " · " + OxAi.modelName());
        actionBar.createMenu().addItem(MENU_CLEAR, R.drawable.msg_delete);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == MENU_CLEAR) {
                    OxAi.clear();
                    rebuild();
                }
            }
        });

        final LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));

        scrollView = new ScrollView(context);
        scrollView.setFillViewport(true);
        messagesLayout = new LinearLayout(context);
        messagesLayout.setOrientation(LinearLayout.VERTICAL);
        messagesLayout.setPadding(dp(10), dp(8), dp(10), dp(8));
        scrollView.addView(messagesLayout, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scrollView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));

        final FrameLayout bottom = new FrameLayout(context);
        bottom.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        input = new EditTextBoldCursor(context);
        input.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        input.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        input.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        input.setHint(getString(R.string.OxAiPlaceholder));
        input.setBackground(null);
        input.setMaxLines(6);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        input.setPadding(dp(14), dp(12), dp(52), dp(12));
        bottom.addView(input, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        sendButton = new ImageView(context);
        sendButton.setImageResource(R.drawable.ic_send);
        sendButton.setScaleType(ImageView.ScaleType.CENTER);
        sendButton.setColorFilter(Theme.getColor(Theme.key_chat_messagePanelSend));
        sendButton.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector)));
        sendButton.setOnClickListener(v -> send());
        bottom.addView(sendButton, LayoutHelper.createFrame(48, 48, Gravity.RIGHT | Gravity.BOTTOM));
        root.addView(bottom, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        fragmentView = root;
        rebuild();
        return fragmentView;
    }

    private void send() {
        if (OxAi.waiting) {
            return;
        }
        if (!OxAi.hasKey()) {
            BulletinFactory.of(this).createErrorBulletin(getString(R.string.OxAiKeyMissingHint)).show();
            return;
        }
        final String text = input.getText() == null ? "" : input.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        input.setText("");
        OxAi.send(text, new OxAi.Callback() {
            @Override
            public void onDone() {
                if (fragmentView != null) {
                    rebuild();
                }
            }

            @Override
            public void onProgress() {
                if (fragmentView != null) {
                    rebuild();
                }
            }
        });
        rebuild();
    }

    private void rebuild() {
        if (messagesLayout == null) {
            return;
        }
        final Context context = messagesLayout.getContext();
        messagesLayout.removeAllViews();
        if (OxAi.history.isEmpty() && !OxAi.waiting) {
            final TextView empty = new TextView(context);
            empty.setText(getString(OxAi.hasKey() ? R.string.OxAiEmpty : R.string.OxAiKeyMissingHint));
            empty.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
            empty.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            empty.setGravity(Gravity.CENTER);
            messagesLayout.addView(empty, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 40, 0, 0));
        }
        for (OxAi.Message m : OxAi.history) {
            messagesLayout.addView(bubble(context, m.text, m.user, m.error));
        }
        if (OxAi.waiting) {
            messagesLayout.addView(bubble(context, OxAi.partial.isEmpty() ? getString(R.string.OxAiThinking) : OxAi.partial, false, false));
        }
        sendButton.setAlpha(OxAi.waiting ? 0.4f : 1f);
        scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
    }

    private View bubble(Context context, String text, boolean user, boolean error) {
        final TextView view = new TextView(context);
        view.setText(text);
        view.setTextIsSelectable(true);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        view.setTextColor(error ? Theme.getColor(Theme.key_text_RedRegular)
            : Theme.getColor(user ? Theme.key_chat_messageTextOut : Theme.key_chat_messageTextIn));
        view.setPadding(dp(12), dp(8), dp(12), dp(8));
        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(Theme.getColor(user ? Theme.key_chat_outBubble : Theme.key_chat_inBubble));
        view.setBackground(bg);
        view.setOnLongClickListener(v -> {
            AndroidUtilities.addToClipboard(text);
            BulletinFactory.of(this).createCopyBulletin(getString(R.string.TextCopied)).show();
            return true;
        });
        final LinearLayout.LayoutParams lp = LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT,
            user ? Gravity.RIGHT : Gravity.LEFT, user ? 48 : 0, 4, user ? 0 : 48, 4);
        view.setLayoutParams(lp);
        return view;
    }
}
