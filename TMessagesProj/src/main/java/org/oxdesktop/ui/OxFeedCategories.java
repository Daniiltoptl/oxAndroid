/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.InputType;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.oxdesktop.OxConfig;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.CheckBoxCell;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

import java.util.ArrayList;
import java.util.HashSet;

/**
 * Channel feed categories (desktop feed_categories / feed_category): named lists of channels; the feed
 * shows only the chosen one. Stored like the desktop: a JSON array of {name, emoji, channels[], hidden}.
 */
public final class OxFeedCategories {

    public static final class Category {
        public String name;
        public String emoji = "";
        public final ArrayList<Long> channels = new ArrayList<>();
        public boolean hidden;
    }

    private OxFeedCategories() {
    }

    public static ArrayList<Category> list() {
        final ArrayList<Category> result = new ArrayList<>();
        try {
            final String raw = OxConfig.getString("feed_categories");
            if (raw.isEmpty()) {
                return result;
            }
            final JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                final JSONObject obj = array.optJSONObject(i);
                if (obj == null || obj.optString("name", "").isEmpty()) {
                    continue;
                }
                final Category category = new Category();
                category.name = obj.optString("name", "");
                category.emoji = obj.optString("emoji", "");
                category.hidden = obj.optBoolean("hidden", false);
                final JSONArray channels = obj.optJSONArray("channels");
                if (channels != null) {
                    for (int j = 0; j < channels.length(); j++) {
                        try {
                            category.channels.add(Long.parseLong(channels.optString(j, "0")));
                        } catch (NumberFormatException ignore) {
                        }
                    }
                }
                result.add(category);
            }
        } catch (Exception ignore) {
        }
        return result;
    }

    public static void save(ArrayList<Category> list) {
        final JSONArray array = new JSONArray();
        try {
            for (Category category : list) {
                final JSONArray channels = new JSONArray();
                for (long id : category.channels) {
                    channels.put(String.valueOf(id));
                }
                array.put(new JSONObject()
                    .put("name", category.name)
                    .put("emoji", category.emoji)
                    .put("channels", channels)
                    .put("hidden", category.hidden));
            }
        } catch (Exception ignore) {
        }
        OxConfig.setString("feed_categories", array.toString());
    }

    /** The chosen category, or null for all channels. */
    public static Category current() {
        final int index = OxConfig.getInt("feed_category") - 1;
        final ArrayList<Category> list = list();
        return index >= 0 && index < list.size() ? list.get(index) : null;
    }

    /** Whether the channel belongs to the feed under the chosen category. */
    public static boolean allows(long channelId) {
        final Category category = current();
        return category == null || category.channels.contains(channelId);
    }

    public static String title(Category category) {
        return category.emoji.isEmpty() || category.emoji.startsWith("custom:") ? category.name : category.emoji + " " + category.name;
    }

    /** Menu: all channels, each category, new / edit / delete. */
    public static void showMenu(BaseFragment fragment, Runnable onChanged) {
        if (fragment.getParentActivity() == null) {
            return;
        }
        final ArrayList<Category> list = list();
        final int selected = OxConfig.getInt("feed_category");
        final ArrayList<CharSequence> items = new ArrayList<>();
        items.add((selected <= 0 || selected > list.size() ? "✓ " : "") + getString(R.string.OxFeedAllChannels));
        for (int i = 0; i < list.size(); i++) {
            items.add((selected == i + 1 ? "✓ " : "") + title(list.get(i)));
        }
        final int newIndex = items.size();
        items.add(getString(R.string.OxFeedCategoryNew));
        final boolean hasCurrent = selected > 0 && selected <= list.size();
        final int editIndex = hasCurrent ? items.size() : -1;
        if (hasCurrent) {
            items.add(getString(R.string.OxFeedCategoryEdit));
        }
        final int deleteIndex = hasCurrent ? items.size() : -1;
        if (hasCurrent) {
            items.add(getString(R.string.OxFeedCategoryDelete));
        }
        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
            .setTitle(getString(R.string.OxFeedCategories))
            .setItems(items.toArray(new CharSequence[0]), (d, which) -> {
                if (which == newIndex) {
                    edit(fragment, null, -1, onChanged);
                } else if (which == editIndex) {
                    edit(fragment, list.get(selected - 1), selected - 1, onChanged);
                } else if (which == deleteIndex) {
                    list.remove(selected - 1);
                    save(list);
                    OxConfig.setInt("feed_category", 0);
                    onChanged.run();
                } else if (which <= list.size()) {
                    OxConfig.setInt("feed_category", which);
                    onChanged.run();
                }
            })
            .create());
    }

    private static void edit(BaseFragment fragment, Category existing, int index, Runnable onChanged) {
        final Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        final EditTextBoldCursor field = new EditTextBoldCursor(context);
        field.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        field.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        field.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        field.setHint(getString(R.string.OxFeedCategoryName));
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setSingleLine(true);
        field.setLineColors(Theme.getColor(Theme.key_windowBackgroundWhiteInputField), Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated), Theme.getColor(Theme.key_text_RedRegular));
        if (existing != null) {
            field.setText(existing.name);
            field.setSelection(field.length());
        }
        final EditTextBoldCursor emojiField = new EditTextBoldCursor(context);
        emojiField.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        emojiField.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        emojiField.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        emojiField.setHint(getString(R.string.OxFeedCategoryEmoji));
        emojiField.setSingleLine(true);
        emojiField.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(16)});
        emojiField.setLineColors(Theme.getColor(Theme.key_windowBackgroundWhiteInputField), Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated), Theme.getColor(Theme.key_text_RedRegular));
        final String oldEmoji = existing != null ? existing.emoji : "";
        if (!oldEmoji.startsWith("custom:")) {
            emojiField.setText(oldEmoji);
        }

        final ArrayList<TLRPC.Chat> channels = new ArrayList<>();
        final MessagesController controller = fragment.getMessagesController();
        for (TLRPC.Dialog d : new ArrayList<>(controller.getAllDialogs())) {
            if (d == null || d.id >= 0) {
                continue;
            }
            final TLRPC.Chat chat = controller.getChat(-d.id);
            if (chat != null && ChatObject.isChannelAndNotMegaGroup(chat) && !ChatObject.isNotInChat(chat)) {
                channels.add(chat);
            }
        }
        final HashSet<Long> checked = new HashSet<>();
        if (existing != null) {
            checked.addAll(existing.channels);
        }

        final LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(field, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40, 24, 6, 24, 8));
        content.addView(emojiField, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40, 24, 0, 24, 8));
        final LinearLayout listLayout = new LinearLayout(context);
        listLayout.setOrientation(LinearLayout.VERTICAL);
        for (TLRPC.Chat chat : channels) {
            final CheckBoxCell cell = new CheckBoxCell(context, CheckBoxCell.TYPE_CHECK_BOX_DEFAULT, fragment.getResourceProvider());
            cell.setBackground(Theme.getSelectorDrawable(false));
            cell.setText(chat.title, "", checked.contains(chat.id), false);
            cell.setOnClickListener(v -> {
                final boolean now = !checked.contains(chat.id);
                if (now) {
                    checked.add(chat.id);
                } else {
                    checked.remove(chat.id);
                }
                cell.setChecked(now, true);
            });
            listLayout.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));
        }
        final ScrollView scroll = new ScrollView(context);
        scroll.addView(listLayout);
        content.addView(scroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, Math.min(channels.size() * 48, 320)));

        fragment.showDialog(new AlertDialog.Builder(context, fragment.getResourceProvider())
            .setTitle(getString(existing == null ? R.string.OxFeedCategoryNew : R.string.OxFeedCategoryEdit))
            .setView(content)
            .setPositiveButton(getString(R.string.Save), (d, w) -> {
                final String name = field.getText() == null ? "" : field.getText().toString().trim();
                if (name.isEmpty()) {
                    return;
                }
                final ArrayList<Category> list = list();
                final Category category = existing != null && index >= 0 && index < list.size() ? list.get(index) : new Category();
                category.name = name;
                final String emoji = emojiField.getText() == null ? "" : emojiField.getText().toString().trim();
                category.emoji = emoji.isEmpty() && oldEmoji.startsWith("custom:") ? oldEmoji : emoji;
                category.channels.clear();
                for (TLRPC.Chat chat : channels) {
                    if (checked.contains(chat.id)) {
                        category.channels.add(chat.id);
                    }
                }
                if (existing == null || index < 0 || index >= list.size()) {
                    list.add(category);
                    OxConfig.setInt("feed_category", list.size());
                }
                save(list);
                onChanged.run();
            })
            .setNegativeButton(getString(R.string.Cancel), null)
            .create());
        AndroidUtilities.runOnUIThread(() -> {
            field.requestFocus();
        }, 200);
    }
}
