/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.View;

import org.oxdesktop.OxAntiDelete;
import org.oxdesktop.OxBadges;
import org.oxdesktop.OxConfig;
import org.oxdesktop.OxGhost;
import org.oxdesktop.OxLastSeen;
import org.oxdesktop.OxProfile;
import org.oxdesktop.OxText;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** "oxDesktop" section of the settings. Sections follow the desktop client. */
public class OxSettingsActivity extends UniversalFragment {

    private static final String SOURCE_URL = "https://github.com/Daniiltoptl/oxAndroid";
    private static final String DESKTOP_URL = "https://github.com/nanodevmc/oxDesktop";

    private static final int ID_BADGES = 1;
    private static final int ID_EXTERA_BADGES = 2;
    private static final int ID_GHOST = 20;
    private static final int ID_GHOST_ONLINE = 21;
    private static final int ID_GHOST_READ_CHANNELS = 22;
    private static final int ID_GHOST_READ_GROUPS = 23;
    private static final int ID_GHOST_READ_PMS = 24;
    private static final int ID_GHOST_TYPING = 25;
    private static final int ID_ANTI_DELETE = 40;
    private static final int ID_LOCAL_LAST_SEEN = 42;
    private static final int ID_HIDE_SHARE = 43;
    private static final int ID_COMMA_MENTION = 44;
    private static final int ID_HIDE_COPY_TOAST = 45;
    private static final int ID_DISABLE_MARKDOWN = 46;
    private static final int ID_EDITED_ICON = 47;
    private static final int ID_FORWARD_COUNT = 48;
    private static final int ID_STICKER_TIME = 49;
    private static final int ID_MENU_REPORT = 53;
    private static final int ID_HIDE_STORIES = 54;
    private static final int ID_TAP_IN = 55;
    private static final int ID_TAP_OUT = 56;
    private static final int ID_ONLINE_DOT = 57;
    private static final int ID_REMOVE_TAIL = 58;
    private static final int ID_POLLS_PM = 59;
    private static final int ID_SEND_HD = 63;
    private static final int ID_HIDE_ALL_CHATS = 64;
    private static final int ID_SEEK_STEP = 65;
    private static final int ID_AMOLED = 66;
    private static final int ID_HIDE_REACT_PM = 67;
    private static final int ID_HIDE_REACT_GROUPS = 68;
    private static final int ID_HIDE_REACT_CHANNELS = 69;
    private static final int ID_FOLDER_COUNTER = 70;
    private static final int ID_BOTTOM_BUTTON = 71;
    private static final int ID_FORWARD_MODE = 72;
    private static final int ID_QUOTE_REPLY = 73;
    private static final int ID_HIDE_SEND_AS = 74;
    private static final int ID_CHARS_COUNTER = 75;
    private static final int ID_NAME_ACCENT = 76;
    private static final int ID_UNLIMITED_STICKERS = 77;
    private static final int ID_DELETED_MARK = 78;
    private static final int ID_CHECK_UPDATES = 79;
    private static final int ID_AUTO_UPDATE = 80;
    private static final int ID_LINK_DEVELOPER = 81;
    private static final int ID_LINK_CHANNEL = 82;
    private static final int ID_LINK_CHANGELOG = 83;
    private static final int ID_PAUSE_VIDEO = 84;
    private static final int ID_PAUSE_VOICE = 85;
    private static final int ID_PAUSE_ROUND = 86;
    private static final int ID_OCR_ENABLED = 87;
    private static final int ID_OCR_BUTTON = 88;
    private static final int ID_DELETED_OPACITY = 89;
    private static final int ID_STREAMER = 90;
    private static final int ID_AVATAR_CORNERS = 92;
    private static final int ID_MONET = 93;
    private static final int ID_MENU_REPEAT = 94;
    private static final int ID_MENU_DETAILS = 95;
    private static final int ID_MENU_COPY_PHOTO = 96;
    private static final int ID_MENU_CLEAN_LINK = 97;
    private static final int ID_PITCH = 98;
    private static final int ID_STREAMER_PHONE = 99;
    private static final int ID_STREAMER_USERNAME = 112;
    private static final int ID_AI_OPEN = 113;
    private static final int ID_AI_PROVIDER = 114;
    private static final int ID_AI_KEY = 115;
    private static final int ID_AI_MODEL = 116;
    private static final int ID_AI_ROLE = 117;
    private static final int ID_AI_HISTORY = 118;
    private static final int ID_AI_URL = 119;
    private static final int ID_AI_TEMPERATURE = 120;
    private static final int ID_FEED_OPEN = 121;
    private static final int ID_FEED_ARCHIVED = 122;
    private static final int ID_FEED_RESET_HIDDEN = 123;
    private static final int ID_FEED_IN_MENU = 124;
    private static final int ID_STREAMER_OWN_NAME = 125;
    private static final int ID_STREAMER_OWN_AVATAR = 126;
    private static final int ID_STREAMER_ID = 127;
    private static final int ID_BUG_HELPER = 128;
    private static final int ID_STATIC_REACTIONS = 129;
    private static final int ID_STATIC_REACTIONS_LIST = 130;
    private static final int ID_GIF_BOT = 131;
    private static final int ID_HIDE_STATUS = 132;
    private static final int ID_ORIGINAL_QUALITY = 133;
    private static final int ID_TRANSLATE_PROVIDER = 134;
    private static final int ID_QUOTE_DELETED_TEXT = 135;
    private static final int ID_QUOTE_DELETED_AUTHOR = 136;
    private static final int ID_STREAMER_FULL = 137;
    private static final int ID_STREAMER_PROFILE = 138;
    private static final int ID_FEED_COUNTER = 139;
    private static final int ID_SINGLE_CORNER = 140;
    private static final int ID_SYSTEM_EMOJI = 141;
    private static final int ID_AUDIO_LOOPER = 142;
    private static final int ID_SHADOW_DRAFTS = 143;
    private static final int ID_FULL_MEMBERS = 144;
    private static final int ID_AI_STREAMING = 145;
    private static final int ID_POLL_RESULTS = 146;
    private static final int ID_MINI_AVATARS = 147;
    private static final int ID_INLINE_MATH = 148;
    private static final int ID_MENU_HISTORY = 149;
    private static final int ID_DELETED_COLOR = 150;
    private static final int ID_QUEUE_REPLY = 151;
    private static final int ID_QUICK_ROW = 152;
    private static final int ID_WIDE_POSTS = 153;
    private static final int ID_WS_PROXY = 154;
    private static final int ID_MD3_SWITCHES = 155;
    private static final int ID_MD3_SLIDERS = 156;
    private static final int ID_WS_PROXY_AUTO = 157;
    private static final int ID_PLUGINS = 158;
    private static final int ID_STREAMER_CAPTURE = 91;
    private static final int ID_STREAMER_PART = 100; // 100..111: kind * 3 + part
    private static final int ID_DISABLE_AI = 50;
    private static final int ID_AI_EDITOR = 51;
    private static final int ID_AI_SUMMARIES = 52;

    private static final int ID_NUMBER_ROUNDING = 30;
    private static final int ID_TIME_SECONDS = 31;
    private static final int ID_SHOW_ID_DC = 32;
    private static final int ID_HIDE_PHONE = 33;
    private static final int ID_FILTER_ZALGO = 34;
    private static final int ID_HIDE_ARCHIVE = 35;
    private static final int ID_RELATIVE_LAST_SEEN = 36;
    private static final int ID_DOWNLOAD_BOOST = 37;
    private static final int ID_UPLOAD_BOOST = 38;
    private static final int ID_NO_NOTIFY_DELAY = 39;
    private static final int ID_GREETING_WAVE = 41;

    private static final int ID_EXPORT = 60;
    private static final int ID_IMPORT = 61;
    private static final int ID_RESET = 62;

    private static final int ID_SOURCE = 10;
    private static final int ID_DESKTOP = 11;

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.OxSettings);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.OxGeneralHeader)));
        items.add(UItem.asCheck(ID_NUMBER_ROUNDING, getString(R.string.OxNumberRounding)).setChecked(OxConfig.getBool("disable_number_rounding")));
        items.add(UItem.asCheck(ID_TIME_SECONDS, getString(R.string.OxTimeSeconds)).setChecked(OxConfig.getBool("time_with_seconds")));
        items.add(UItem.asCheck(ID_RELATIVE_LAST_SEEN, getString(R.string.OxRelativeLastSeen)).setChecked(OxConfig.getBool("relative_last_seen")));
        items.add(UItem.asCheck(ID_HIDE_PHONE, getString(R.string.OxHidePhone)).setChecked(OxConfig.getBool(OxProfile.KEY_HIDE_PHONE)));
        items.add(UItem.asButton(ID_SHOW_ID_DC, getString(R.string.OxShowIdDc), idModeName()));
        items.add(UItem.asShadow(getString(R.string.OxShowIdAbout)));
        items.add(UItem.asCheck(ID_FILTER_ZALGO, getString(R.string.OxFilterZalgo)).setChecked(OxConfig.getBool(OxText.KEY_FILTER_ZALGO)));
        items.add(UItem.asShadow(getString(R.string.OxFilterZalgoInfo)));
        items.add(UItem.asCheck(ID_NO_NOTIFY_DELAY, getString(R.string.OxNoNotifyDelay)).setChecked(OxConfig.getBool("disable_notification_delay")));
        items.add(UItem.asCheck(ID_REMOVE_TAIL, getString(R.string.OxRemoveTail)).setChecked(OxConfig.getBool("remove_message_tail")));
        items.add(UItem.asCheck(ID_WIDE_POSTS, getString(R.string.OxWidePosts)).setChecked(OxConfig.getBool("wide_posts")));
        items.add(UItem.asButton(ID_BOTTOM_BUTTON, getString(R.string.OxBottomButton), getString(OxConfig.getInt("bottom_button") == 2 ? R.string.OxBottomHidden : OxConfig.getInt("bottom_button") == 1 ? R.string.OxBottomDiscuss : R.string.OxBottomMute)));
        items.add(UItem.asCheck(ID_ONLINE_DOT, getString(R.string.OxOnlineIndicator)).setChecked(OxConfig.getBool("online_indicator")));
        items.add(UItem.asButton(ID_FOLDER_COUNTER, getString(R.string.OxFolderCounter), getString(OxConfig.getInt("folder_counter") == 1 ? R.string.OxCounterUnmuted : R.string.OxCounterAll)));
        items.add(UItem.asCheck(ID_HIDE_ALL_CHATS, getString(R.string.OxHideAllChats)).setChecked(OxConfig.getBool("hide_all_chats")));
        items.add(UItem.asCheck(ID_HIDE_STORIES, getString(R.string.OxHideStories)).setChecked(OxConfig.getBool("hide_stories")));
        items.add(UItem.asCheck(ID_HIDE_ARCHIVE, getString(R.string.OxHideArchive)).setChecked(OxConfig.getBool("hide_archive")));
        items.add(UItem.asShadow(getString(R.string.OxHideArchiveInfo)));
        items.add(UItem.asButton(ID_DOWNLOAD_BOOST, getString(R.string.OxDownloadBoost), boostName()));
        items.add(UItem.asCheck(ID_UPLOAD_BOOST, getString(R.string.OxUploadBoost)).setChecked(OxConfig.getBool("upload_boost")));
        items.add(UItem.asShadow(getString(R.string.OxBoostInfo)));
        items.add(UItem.asCheck(ID_WS_PROXY, getString(R.string.OxWsProxy)).setChecked(OxConfig.getBool("ws_proxy")));
        if (!OxConfig.getBool("ws_proxy")) {
            items.add(UItem.asCheck(ID_WS_PROXY_AUTO, getString(R.string.OxWsProxyAuto)).setChecked(OxConfig.getBool("ws_proxy_auto")));
        }
        items.add(UItem.asShadow(getString(R.string.OxWsProxyInfo)));

        items.add(UItem.asHeader(getString(R.string.OxStickerSize)));
        items.add(UItem.asIntSlideView(1, 4, OxConfig.getInt("sticker_size"), 20, v -> "" + v, v -> OxConfig.setInt("sticker_size", v)));
        items.add(UItem.asCheck(ID_UNLIMITED_STICKERS, getString(R.string.OxUnlimitedStickers)).setChecked(OxConfig.getBool("unlimited_recent_stickers")));
        final int stickerTime = OxConfig.getInt("sticker_time");
        items.add(UItem.asButton(ID_STICKER_TIME, getString(R.string.OxStickerTime),
            getString(stickerTime == 2 ? R.string.OxStickerTimeHiddenShort : stickerTime == 1 ? R.string.OxStickerTimeSide : R.string.OxStickerTimeDefault)));
        items.add(UItem.asShadow(null));

        items.add(UItem.asButton(ID_SEEK_STEP, getString(R.string.OxSeekStep), org.telegram.messenger.LocaleController.formatString(R.string.OxSeconds, OxConfig.getInt("video_seek_step"))));
        items.add(UItem.asButton(ID_FORWARD_MODE, getString(R.string.OxForwardMode), forwardModeName(OxConfig.getInt("default_forward_mode"))));
        items.add(UItem.asCheck(ID_SEND_HD, getString(R.string.OxSendHd)).setChecked(OxConfig.getBool("always_send_hd")));
        items.add(UItem.asCheck(ID_CHARS_COUNTER, getString(R.string.OxCharsCounter)).setChecked(OxConfig.getBool("chars_counter")));
        items.add(UItem.asCheck(ID_QUOTE_REPLY, getString(R.string.OxQuoteReply)).setChecked(OxConfig.getBool("quote_reply")));
        items.add(UItem.asCheck(ID_POLLS_PM, getString(R.string.OxPollsInPm)).setChecked(OxConfig.getBool("polls_in_pm")));
        items.add(UItem.asCheck(ID_POLL_RESULTS, getString(R.string.OxPollResultsBeforeVoting)).setChecked(OxConfig.getBool("poll_results_before_voting")));
        items.add(UItem.asShadow(getString(R.string.OxPollsInPmInfo)));

        items.add(UItem.asCheck(ID_HIDE_SEND_AS, getString(R.string.OxHideSendAs)).setChecked(OxConfig.getBool("hide_send_as")));
        items.add(UItem.asShadow(getString(R.string.OxHideSendAsInfo)));

        items.add(UItem.asButton(ID_AVATAR_CORNERS, getString(R.string.OxAvatarCorners), String.valueOf(OxConfig.getInt("avatar_corners"))));
        items.add(UItem.asCheck(ID_MINI_AVATARS, getString(R.string.OxSenderMiniAvatars)).setChecked(OxConfig.getBool("sender_mini_avatars")));
        items.add(UItem.asCheck(ID_SINGLE_CORNER, getString(R.string.OxSingleCorner)).setChecked(OxConfig.getBool("single_corner_radius")));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(getString(R.string.OxStreamer)));
        items.add(UItem.asCheck(ID_STREAMER, getString(R.string.OxStreamerEnable)).setChecked(OxConfig.getBool("streamer_mode")));
        items.add(UItem.asCheck(ID_STREAMER_CAPTURE, getString(R.string.OxStreamerCapture)).setChecked(OxConfig.getInt("streamer_capture") != 0));
        if (OxConfig.getBool("streamer_mode")) {
            items.add(UItem.asCheck(ID_STREAMER_FULL, getString(R.string.OxStreamerFull)).setChecked(OxConfig.getBool("streamer_full")));
            items.add(UItem.asCheck(ID_STREAMER_PROFILE, getString(R.string.OxStreamerProfile)).setChecked(OxConfig.getBool("streamer_profile")));
            items.add(UItem.asCheck(ID_STREAMER_OWN_NAME, getString(R.string.OxStreamerOwnName)).setChecked(OxConfig.getBool("streamer_name")));
            items.add(UItem.asCheck(ID_STREAMER_OWN_AVATAR, getString(R.string.OxStreamerOwnAvatar)).setChecked(OxConfig.getBool("streamer_avatar")));
            final int phoneMode = OxConfig.getInt("streamer_phone");
            items.add(UItem.asButton(ID_STREAMER_PHONE, getString(R.string.OxStreamerPhone),
                getString(phoneMode == 0 ? R.string.OxStreamerUnknownNumber : phoneMode == 1 ? R.string.OxStreamerMasked : R.string.OxStreamerShown)));
            items.add(UItem.asButton(ID_STREAMER_USERNAME, getString(R.string.OxStreamerUsername),
                getString(OxConfig.getInt("streamer_username") == 2 ? R.string.OxStreamerShown : R.string.OxStreamerMasked)));
            final int idMode = OxConfig.getInt("streamer_id");
            items.add(UItem.asButton(ID_STREAMER_ID, getString(R.string.OxStreamerId),
                getString(idMode == 0 ? R.string.OxStreamerIdMiddle : idMode == 1 ? R.string.OxStreamerIdFull : R.string.OxStreamerShown)));
            final int[] kindTitles = {R.string.OxStreamerPrivate, R.string.OxStreamerBots, R.string.OxStreamerGroups, R.string.OxStreamerChannels};
            final int[] partTitles = {R.string.OxStreamerAvatar, R.string.OxStreamerName, R.string.OxStreamerText};
            for (int k = 0; k < org.oxdesktop.OxStreamer.KINDS.length; k++) {
                items.add(UItem.asShadow(null));
                items.add(UItem.asHeader(getString(kindTitles[k])));
                for (int p = 0; p < org.oxdesktop.OxStreamer.PARTS.length; p++) {
                    items.add(UItem.asCheck(ID_STREAMER_PART + k * 3 + p, getString(partTitles[p]))
                        .setChecked(OxConfig.getBool("streamer_" + org.oxdesktop.OxStreamer.KINDS[k] + "_" + org.oxdesktop.OxStreamer.PARTS[p])));
                }
            }
        }
        items.add(UItem.asShadow(getString(R.string.OxStreamerInfo)));

        items.add(UItem.asHeader(getString(R.string.OxOcrTitle)));
        items.add(UItem.asCheck(ID_OCR_ENABLED, getString(R.string.OxOcrEnabled)).setChecked(OxConfig.getBool("ocr_enabled")));
        items.add(UItem.asCheck(ID_OCR_BUTTON, getString(R.string.OxOcrShowButton)).setChecked(OxConfig.getBool("ocr_show_button")).setEnabled(OxConfig.getBool("ocr_enabled")));
        items.add(UItem.asShadow(getString(R.string.OxOcrInfo)));

        items.add(UItem.asHeader(getString(R.string.OxPauseMinimize)));
        items.add(UItem.asCheck(ID_PAUSE_VIDEO, getString(R.string.OxPauseVideo)).setChecked(OxConfig.getBool("pause_on_minimize_video")));
        items.add(UItem.asCheck(ID_PAUSE_VOICE, getString(R.string.OxPauseVoice)).setChecked(OxConfig.getBool("pause_on_minimize_voice")));
        items.add(UItem.asCheck(ID_PAUSE_ROUND, getString(R.string.OxPauseRound)).setChecked(OxConfig.getBool("pause_on_minimize_round")));
        items.add(UItem.asShadow(null));
        items.add(UItem.asCheck(ID_PITCH, getString(R.string.OxPitchPreserved)).setChecked(OxConfig.getBool("pitch_preserved_speed")));
        items.add(UItem.asShadow(getString(R.string.OxPitchPreservedInfo)));

        items.add(UItem.asHeader(getString(R.string.OxHideReactions)));
        items.add(UItem.asCheck(ID_HIDE_REACT_PM, getString(R.string.OxHideReactionsPrivate)).setChecked(OxConfig.getBool("hide_reactions_private")));
        items.add(UItem.asCheck(ID_HIDE_REACT_GROUPS, getString(R.string.OxHideReactionsGroups)).setChecked(OxConfig.getBool("hide_reactions_groups")));
        items.add(UItem.asCheck(ID_HIDE_REACT_CHANNELS, getString(R.string.OxHideReactionsChannels)).setChecked(OxConfig.getBool("hide_reactions_channels")));
        items.add(UItem.asShadow(getString(R.string.OxHideReactionsInfo)));

        items.add(UItem.asHeader(getString(R.string.OxDoubleTapHeader)));
        items.add(UItem.asButton(ID_TAP_IN, getString(R.string.OxDoubleTapIncoming), actionName(OxConfig.getInt("double_click_incoming"))));
        items.add(UItem.asButton(ID_TAP_OUT, getString(R.string.OxDoubleTapOutgoing), actionName(OxConfig.getInt("double_click_outgoing"))));
        items.add(UItem.asShadow(getString(R.string.OxDoubleTapInfo)));

        items.add(UItem.asCheck(ID_NAME_ACCENT, getString(R.string.OxNameAccent)).setChecked(OxConfig.getBool("name_accent")));
        items.add(UItem.asCheck(ID_AMOLED, getString(R.string.OxAmoled)).setChecked(OxConfig.getBool("amoled_pure_black")));
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            items.add(UItem.asCheck(ID_MONET, getString(R.string.OxMonet)).setChecked(OxConfig.getBool("monet_colors")));
        }
        items.add(UItem.asCheck(ID_MD3_SWITCHES, getString(R.string.OxMd3Switches)).setChecked(OxConfig.getBool("md3_switches")));
        items.add(UItem.asCheck(ID_MD3_SLIDERS, getString(R.string.OxMd3Sliders)).setChecked(OxConfig.getBool("md3_sliders")));
        items.add(UItem.asShadow(getString(R.string.OxAmoledInfo)));

        items.add(UItem.asHeader(getString(R.string.OxChatsHeader)));
        items.add(UItem.asCheck(ID_COMMA_MENTION, getString(R.string.OxCommaMention)).setChecked(OxConfig.getBool("comma_after_mention")));
        items.add(UItem.asCheck(ID_HIDE_COPY_TOAST, getString(R.string.OxHideCopyToast)).setChecked(OxConfig.getBool("hide_copy_toast")));
        items.add(UItem.asCheck(ID_DISABLE_MARKDOWN, getString(R.string.OxDisableMarkdown)).setChecked(OxConfig.getBool("disable_markdown")));
        items.add(UItem.asCheck(ID_EDITED_ICON, getString(R.string.OxEditedIcon)).setChecked(OxConfig.getBool("edited_icon")));
        items.add(UItem.asCheck(ID_FORWARD_COUNT, getString(R.string.OxForwardCount)).setChecked(OxConfig.getBool("forward_count")));
        items.add(UItem.asCheck(ID_MENU_REPORT, getString(R.string.OxMenuReport)).setChecked(OxConfig.getBool("show_report_button")));
        items.add(UItem.asCheck(ID_QUOTE_DELETED_TEXT, getString(R.string.OxQuoteDeletedText)).setChecked(OxConfig.getBool("quote_deleted_text")));
        if (OxConfig.getBool("quote_deleted_text")) {
            items.add(UItem.asCheck(ID_QUOTE_DELETED_AUTHOR, getString(R.string.OxQuoteDeletedAuthor)).setChecked(OxConfig.getBool("quote_deleted_author")));
        }
        items.add(UItem.asButton(ID_TRANSLATE_PROVIDER, getString(R.string.OxTranslateProvider), OxConfig.getInt("translate_provider") == 1 ? "Google" : "Telegram"));
        items.add(UItem.asCheck(ID_AUDIO_LOOPER, getString(R.string.OxAudioLooper)).setChecked(OxConfig.getBool("audio_looper_enabled")));
        items.add(UItem.asCheck(ID_ORIGINAL_QUALITY, getString(R.string.OxOriginalQuality)).setChecked(OxConfig.getBool("prefer_original_quality")));
        items.add(UItem.asCheck(ID_HIDE_STATUS, getString(R.string.OxHideStatus)).setChecked(OxConfig.getBool("hide_status")));
        items.add(UItem.asButton(ID_GIF_BOT, getString(R.string.OxGifBot), OxConfig.getString("gif_bot").isEmpty() ? "@gif" : OxConfig.getString("gif_bot")));
        items.add(UItem.asCheck(ID_SYSTEM_EMOJI, getString(R.string.OxSystemEmoji)).setChecked(org.telegram.messenger.SharedConfig.useSystemEmoji));
        items.add(UItem.asCheck(ID_STATIC_REACTIONS, getString(R.string.OxStaticReactions)).setChecked(OxConfig.getBool("static_reactions_enabled")));
        if (OxConfig.getBool("static_reactions_enabled")) {
            items.add(UItem.asButton(ID_STATIC_REACTIONS_LIST, getString(R.string.OxStaticReactionsList), OxConfig.getString("static_reactions_list").replace(",", "")));
        }
        items.add(UItem.asCheck(ID_FULL_MEMBERS, getString(R.string.OxFullMembers)).setChecked(OxConfig.getBool("full_members")));
        items.add(UItem.asCheck(ID_QUEUE_REPLY, getString(R.string.OxQueueReply)).setChecked(OxConfig.getBool("queue_reply")));
        items.add(UItem.asCheck(ID_INLINE_MATH, getString(R.string.OxInlineMath)).setChecked(OxConfig.getBool("inline_math")));
        items.add(UItem.asCheck(ID_SHADOW_DRAFTS, getString(R.string.OxDraftHistory)).setChecked(OxConfig.getBool("shadow_drafts_enabled")));
        items.add(UItem.asCheck(ID_BUG_HELPER, getString(R.string.OxBugHelperSetting)).setChecked(OxConfig.getBool("smart_bug_report_helper")));
        items.add(UItem.asCheck(ID_QUICK_ROW, getString(R.string.OxQuickRow)).setChecked(OxConfig.getBool("menu_quick_row")));
        items.add(UItem.asCheck(ID_MENU_HISTORY, getString(R.string.OxEditHistory)).setChecked(OxConfig.getBool("menu_history")));
        items.add(UItem.asCheck(ID_MENU_REPEAT, getString(R.string.OxMenuRepeat)).setChecked(OxConfig.getBool("menu_repeat")));
        items.add(UItem.asCheck(ID_MENU_DETAILS, getString(R.string.OxMenuDetails)).setChecked(OxConfig.getBool("menu_details")));
        items.add(UItem.asCheck(ID_MENU_COPY_PHOTO, getString(R.string.OxMenuCopyPhoto)).setChecked(OxConfig.getBool("menu_copy_photo")));
        items.add(UItem.asCheck(ID_MENU_CLEAN_LINK, getString(R.string.OxMenuCleanLink)).setChecked(OxConfig.getBool("menu_clean_link")));
        items.add(UItem.asCheck(ID_HIDE_SHARE, getString(R.string.OxHideShare)).setChecked(OxConfig.getBool("hide_share_button")));
        items.add(UItem.asCheck(ID_GREETING_WAVE, getString(R.string.OxGreetingWave)).setChecked(OxConfig.getBool("disable_greeting_sticker")));
        items.add(UItem.asShadow(getString(R.string.OxDisableMarkdownInfo)));

        final boolean ai = !OxConfig.getBool("disable_telegram_ai");
        items.add(UItem.asCheck(ID_DISABLE_AI, getString(R.string.OxDisableAi)).setChecked(!ai));
        items.add(UItem.asCheck(ID_AI_EDITOR, getString(R.string.OxAiEditor)).setChecked(OxConfig.getBool("telegram_ai_editor")).setEnabled(ai));
        items.add(UItem.asCheck(ID_AI_SUMMARIES, getString(R.string.OxAiSummaries)).setChecked(OxConfig.getBool("telegram_ai_summaries")).setEnabled(ai));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(getString(R.string.OxFeed)));
        items.add(UItem.asButton(ID_FEED_OPEN, getString(R.string.OxFeedOpen)));
        items.add(UItem.asCheck(ID_FEED_ARCHIVED, getString(R.string.OxFeedArchived)).setChecked(OxConfig.getBool("feed_include_archived")));
        items.add(UItem.asCheck(ID_FEED_COUNTER, getString(R.string.OxFeedCounter)).setChecked(OxConfig.getBool("feed_unread_counter")));
        items.add(UItem.asCheck(ID_FEED_IN_MENU, getString(R.string.OxFeedInMenu)).setChecked(OxConfig.getBool("feed_in_menu")));
        if (!OxConfig.getString("feed_hidden").isEmpty()) {
            items.add(UItem.asButton(ID_FEED_RESET_HIDDEN, getString(R.string.OxFeedShowHidden), String.valueOf(OxConfig.getString("feed_hidden").split(",").length)));
        }
        items.add(UItem.asShadow(getString(R.string.OxFeedAbout)));

        items.add(UItem.asHeader(getString(R.string.OxAiChat)));
        items.add(UItem.asButton(ID_AI_OPEN, getString(R.string.OxAiOpen)));
        items.add(UItem.asButton(ID_AI_PROVIDER, getString(R.string.OxAiService), org.oxdesktop.OxAi.PROVIDERS[org.oxdesktop.OxAi.provider()]));
        items.add(UItem.asButton(ID_AI_KEY, getString(R.string.OxAiKey), getString(org.oxdesktop.OxAi.hasKey() ? R.string.OxAiKeySet : R.string.OxAiKeyMissing)));
        items.add(UItem.asButton(ID_AI_MODEL, getString(R.string.OxAiModel), org.oxdesktop.OxAi.modelName()));
        if (org.oxdesktop.OxAi.provider() == 5) {
            final String url = OxConfig.getString(org.oxdesktop.OxAi.KEY_CUSTOM_URL);
            items.add(UItem.asButton(ID_AI_URL, getString(R.string.OxAiUrl), url.isEmpty() ? getString(R.string.OxAiKeyMissing) : url));
        }
        final int role = OxConfig.getInt(org.oxdesktop.OxAi.KEY_ROLE);
        items.add(UItem.asButton(ID_AI_ROLE, getString(R.string.OxAiRole), getString(role == 1 ? R.string.OxAiRoleTranslator : role == 2 ? R.string.OxAiRoleEditor : role == 3 ? R.string.OxAiRoleSummary : R.string.OxAiRoleAssistant)));
        final int history = OxConfig.getInt(org.oxdesktop.OxAi.KEY_HISTORY);
        items.add(UItem.asButton(ID_AI_HISTORY, getString(R.string.OxAiHistory), getString(history == 0 ? R.string.OxAiHistoryNone : history == 1 ? R.string.OxAiHistory10 : history == 2 ? R.string.OxAiHistory30 : R.string.OxAiHistoryAll)));
        final int temperature = OxConfig.getInt(org.oxdesktop.OxAi.KEY_TEMPERATURE);
        items.add(UItem.asButton(ID_AI_TEMPERATURE, getString(R.string.OxAiTemperature), (temperature / 10) + "." + (temperature % 10)));
        items.add(UItem.asCheck(ID_AI_STREAMING, getString(R.string.OxAiStreaming)).setChecked(OxConfig.getBool("ai_chat_streaming")));
        items.add(UItem.asShadow(getString(R.string.OxAiAbout)));

        items.add(UItem.asHeader(getString(R.string.OxPlugins)));
        items.add(UItem.asButton(ID_PLUGINS, getString(R.string.OxPluginsOpen), getString(org.oxdesktop.plugins.OxPlugins.engineEnabled() ? (org.oxdesktop.plugins.OxPlugins.safeMode() ? R.string.OxPluginsSafeModeShort : R.string.OxPluginsOn) : R.string.OxPluginsOff)));
        items.add(UItem.asShadow(getString(R.string.OxPluginsAbout)));

        items.add(UItem.asHeader(getString(R.string.OxGhostHeader)));
        final boolean ghost = OxGhost.enabled();
        items.add(UItem.asCheck(ID_GHOST, getString(R.string.OxGhostMode)).setChecked(ghost));
        items.add(UItem.asCheck(ID_GHOST_ONLINE, getString(R.string.OxGhostHideOnline)).setChecked(OxConfig.getBool(OxGhost.KEY_HIDE_ONLINE)).setEnabled(ghost));
        items.add(UItem.asCheck(ID_GHOST_READ_PMS, getString(R.string.OxGhostHideReadPms)).setChecked(OxConfig.getBool(OxGhost.KEY_HIDE_READ_PMS)).setEnabled(ghost));
        items.add(UItem.asCheck(ID_GHOST_READ_GROUPS, getString(R.string.OxGhostHideReadGroups)).setChecked(OxConfig.getBool(OxGhost.KEY_HIDE_READ_GROUPS)).setEnabled(ghost));
        items.add(UItem.asCheck(ID_GHOST_READ_CHANNELS, getString(R.string.OxGhostHideReadChannels)).setChecked(OxConfig.getBool(OxGhost.KEY_HIDE_READ_CHANNELS)).setEnabled(ghost));
        items.add(UItem.asCheck(ID_GHOST_TYPING, getString(R.string.OxGhostHideTyping)).setChecked(OxConfig.getBool(OxGhost.KEY_HIDE_TYPING)).setEnabled(ghost));
        items.add(UItem.asShadow(getString(R.string.OxGhostInfo)));

        items.add(UItem.asCheck(ID_LOCAL_LAST_SEEN, getString(R.string.OxLocalLastSeen)).setChecked(OxLastSeen.enabled()));
        items.add(UItem.asShadow(getString(R.string.OxLocalLastSeenInfo)));

        items.add(UItem.asCheck(ID_ANTI_DELETE, getString(R.string.OxAntiDelete)).setChecked(OxAntiDelete.enabled()));
        items.add(UItem.asButton(ID_DELETED_MARK, getString(R.string.OxDeletedMark), deletedMarkLabel()));
        items.add(UItem.asButton(ID_DELETED_COLOR, getString(R.string.OxDeletedMarkColor), OxConfig.getString("deleted_mark_color")));
        items.add(UItem.asButton(ID_DELETED_OPACITY, getString(R.string.OxDeletedOpacity), OxConfig.getInt("deleted_opacity") + "%"));
        items.add(UItem.asShadow(getString(R.string.OxAntiDeleteInfo)));

        items.add(UItem.asHeader(getString(R.string.OxBadgesHeader)));
        final boolean badges = OxConfig.badgesEnabled();
        items.add(UItem.asCheck(ID_BADGES, getString(R.string.OxBadgesShow)).setChecked(badges));
        items.add(UItem.asCheck(ID_EXTERA_BADGES, getString(R.string.OxBadgesExtera)).setChecked(OxConfig.exteraBadgesEnabled()).setEnabled(badges));
        items.add(UItem.asShadow(getString(R.string.OxBadgesInfo)));

        items.add(UItem.asHeader(getString(R.string.OxUpdates)));
        items.add(UItem.asButton(ID_CHECK_UPDATES, getString(R.string.OxCheckUpdates), BuildVars.BUILD_VERSION_STRING));
        items.add(UItem.asCheck(ID_AUTO_UPDATE, getString(R.string.OxAutoUpdate)).setChecked(org.oxdesktop.OxUpdate.autoEnabled()));
        items.add(UItem.asShadow(getString(R.string.OxUpdatesInfo)));

        items.add(UItem.asHeader(getString(R.string.OxBackupHeader)));
        items.add(UItem.asButton(ID_EXPORT, getString(R.string.OxExport)));
        items.add(UItem.asButton(ID_IMPORT, getString(R.string.OxImport)));
        items.add(UItem.asButton(ID_RESET, getString(R.string.OxReset)).red());
        items.add(UItem.asShadow(getString(R.string.OxBackupInfo)));

        items.add(UItem.asHeader(getString(R.string.OxAboutHeader)));
        items.add(UItem.asButton(ID_LINK_DEVELOPER, getString(R.string.OxDeveloper), "@radoqi"));
        items.add(UItem.asButton(ID_LINK_CHANNEL, getString(R.string.OxChannel), "@oxDesktop"));
        items.add(UItem.asButton(ID_LINK_CHANGELOG, getString(R.string.OxChangelog), "@oxDesktop_Cl"));
        items.add(UItem.asButton(ID_SOURCE, getString(R.string.OxSourceCode), "GitHub"));
        items.add(UItem.asButton(ID_DESKTOP, getString(R.string.OxDesktopClient), "GitHub"));
        items.add(UItem.asShadow("oxDesktop for Android " + BuildVars.BUILD_VERSION_STRING));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= ID_STREAMER_PART && item.id < ID_STREAMER_PART + 12) {
            final int k = (item.id - ID_STREAMER_PART) / 3, p = (item.id - ID_STREAMER_PART) % 3;
            OxConfig.toggle("streamer_" + org.oxdesktop.OxStreamer.KINDS[k] + "_" + org.oxdesktop.OxStreamer.PARTS[p]);
            getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
            listView.adapter.update(true);
            return;
        }
        switch (item.id) {
            case ID_NUMBER_ROUNDING:
                OxConfig.toggle("disable_number_rounding");
                listView.adapter.update(true);
                break;
            case ID_TIME_SECONDS:
                OxConfig.toggle("time_with_seconds");
                listView.adapter.update(true);
                break;
            case ID_HIDE_PHONE:
                OxConfig.toggle(OxProfile.KEY_HIDE_PHONE);
                listView.adapter.update(true);
                break;
            case ID_SHOW_ID_DC:
                OxProfile.cycleIdMode();
                listView.adapter.update(true);
                break;
            case ID_DOWNLOAD_BOOST:
                OxConfig.setInt("download_boost", (OxConfig.getInt("download_boost") + 1) % 3);
                listView.adapter.update(true);
                break;
            case ID_NO_NOTIFY_DELAY:
                OxConfig.toggle("disable_notification_delay");
                listView.adapter.update(true);
                break;
            case ID_UPLOAD_BOOST:
                OxConfig.toggle("upload_boost");
                listView.adapter.update(true);
                break;
            case ID_RELATIVE_LAST_SEEN:
                OxConfig.toggle("relative_last_seen");
                listView.adapter.update(true);
                break;
            case ID_FILTER_ZALGO:
                OxConfig.toggle(OxText.KEY_FILTER_ZALGO);
                listView.adapter.update(true);
                break;
            case ID_HIDE_ARCHIVE:
                OxConfig.toggle("hide_archive");
                getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
                listView.adapter.update(true);
                break;
            case ID_DISABLE_AI:
                OxConfig.toggle("disable_telegram_ai");
                listView.adapter.update(true);
                break;
            case ID_PLUGINS:
                presentFragment(new OxPluginsActivity());
                break;
            case ID_FEED_OPEN:
                presentFragment(new OxFeedActivity());
                break;
            case ID_FEED_RESET_HIDDEN:
                OxConfig.setString("feed_hidden", "");
                listView.adapter.update(true);
                break;
            case ID_FULL_MEMBERS:
                OxConfig.toggle("full_members");
                listView.adapter.update(true);
                break;
            case ID_SHADOW_DRAFTS:
                OxConfig.toggle("shadow_drafts_enabled");
                listView.adapter.update(true);
                break;
            case ID_AUDIO_LOOPER:
                OxConfig.toggle("audio_looper_enabled");
                listView.adapter.update(true);
                break;
            case ID_SYSTEM_EMOJI:
                // oxDesktop system_emoji: the base's own (hidden) useSystemEmoji switch
                org.telegram.messenger.SharedConfig.useSystemEmoji = !org.telegram.messenger.SharedConfig.useSystemEmoji;
                org.telegram.messenger.MessagesController.getGlobalMainSettings().edit()
                    .putBoolean("useSystemEmoji", org.telegram.messenger.SharedConfig.useSystemEmoji).apply();
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.emojiLoaded);
                listView.adapter.update(true);
                break;
            case ID_SINGLE_CORNER:
                OxConfig.toggle("single_corner_radius");
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogsNeedReload);
                listView.adapter.update(true);
                break;
            case ID_FEED_COUNTER:
                OxConfig.toggle("feed_unread_counter");
                listView.adapter.update(true);
                break;
            case ID_FEED_IN_MENU:
                OxConfig.toggle("feed_in_menu");
                listView.adapter.update(true);
                break;
            case ID_FEED_ARCHIVED:
                OxConfig.toggle("feed_include_archived");
                listView.adapter.update(true);
                break;
            case ID_AI_OPEN:
                presentFragment(new OxAiChatActivity());
                break;
            case ID_AI_PROVIDER:
                OxConfig.setInt(org.oxdesktop.OxAi.KEY_PROVIDER, (org.oxdesktop.OxAi.provider() + 1) % org.oxdesktop.OxAi.PROVIDERS.length);
                listView.adapter.update(true);
                break;
            case ID_AI_KEY:
                showTextDialog(R.string.OxAiKey, org.oxdesktop.OxAi.KEY_API_KEY, 256, true);
                break;
            case ID_AI_MODEL:
                if (org.oxdesktop.OxAi.provider() == 0) {
                    OxConfig.setInt(org.oxdesktop.OxAi.KEY_MODEL, (OxConfig.getInt(org.oxdesktop.OxAi.KEY_MODEL) + 1) % org.oxdesktop.OxAi.GEMINI_MODELS.length);
                    listView.adapter.update(true);
                } else {
                    showTextDialog(R.string.OxAiModel, org.oxdesktop.OxAi.KEY_CUSTOM_MODEL, 128, false);
                }
                break;
            case ID_AI_URL:
                showTextDialog(R.string.OxAiUrl, org.oxdesktop.OxAi.KEY_CUSTOM_URL, 512, false);
                break;
            case ID_AI_ROLE:
                OxConfig.setInt(org.oxdesktop.OxAi.KEY_ROLE, (OxConfig.getInt(org.oxdesktop.OxAi.KEY_ROLE) + 1) % 4);
                listView.adapter.update(true);
                break;
            case ID_MENU_HISTORY:
                OxConfig.toggle("menu_history");
                listView.adapter.update(true);
                break;
            case ID_MD3_SLIDERS:
                OxConfig.toggle("md3_sliders");
                listView.adapter.update(true);
                listView.invalidateViews();
                break;
            case ID_MD3_SWITCHES:
                OxConfig.toggle("md3_switches");
                listView.adapter.update(true);
                listView.invalidateViews();
                break;
            case ID_WS_PROXY_AUTO:
                OxConfig.toggle("ws_proxy_auto");
                listView.adapter.update(true);
                break;
            case ID_WS_PROXY:
                OxConfig.toggle("ws_proxy");
                org.oxdesktop.OxWsProxy.reapply();
                listView.adapter.update(true);
                break;
            case ID_WIDE_POSTS:
                OxConfig.toggle("wide_posts");
                listView.adapter.update(true);
                break;
            case ID_QUICK_ROW:
                OxConfig.toggle("menu_quick_row");
                listView.adapter.update(true);
                break;
            case ID_QUEUE_REPLY:
                OxConfig.toggle("queue_reply");
                listView.adapter.update(true);
                break;
            case ID_INLINE_MATH:
                OxConfig.toggle("inline_math");
                listView.adapter.update(true);
                break;
            case ID_MINI_AVATARS:
                OxConfig.toggle("sender_mini_avatars");
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogsNeedReload);
                listView.adapter.update(true);
                break;
            case ID_POLL_RESULTS:
                OxConfig.toggle("poll_results_before_voting");
                listView.adapter.update(true);
                break;
            case ID_AI_STREAMING:
                OxConfig.toggle("ai_chat_streaming");
                listView.adapter.update(true);
                break;
            case ID_AI_TEMPERATURE: {
                final int t = OxConfig.getInt(org.oxdesktop.OxAi.KEY_TEMPERATURE);
                OxConfig.setInt(org.oxdesktop.OxAi.KEY_TEMPERATURE, t >= 20 ? 0 : Math.min(20, (t / 5 + 1) * 5));
                listView.adapter.update(true);
                break;
            }
            case ID_AI_HISTORY:
                OxConfig.setInt(org.oxdesktop.OxAi.KEY_HISTORY, (OxConfig.getInt(org.oxdesktop.OxAi.KEY_HISTORY) + 1) % 4);
                listView.adapter.update(true);
                break;
            case ID_AI_EDITOR:
            case ID_AI_SUMMARIES:
                if (OxConfig.getBool("disable_telegram_ai")) {
                    return;
                }
                OxConfig.toggle(item.id == ID_AI_EDITOR ? "telegram_ai_editor" : "telegram_ai_summaries");
                listView.adapter.update(true);
                break;
            case ID_EXPORT:
                AndroidUtilities.addToClipboard(OxConfig.exportJson());
                BulletinFactory.of(this).createSuccessBulletin(getString(R.string.OxExported)).show();
                break;
            case ID_IMPORT: {
                CharSequence clip = null;
                try {
                    final ClipboardManager cm = (ClipboardManager) ApplicationLoader.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE);
                    final ClipData data = cm != null ? cm.getPrimaryClip() : null;
                    if (data != null && data.getItemCount() > 0) {
                        clip = data.getItemAt(0).coerceToText(ApplicationLoader.applicationContext);
                    }
                } catch (Exception ignore) {
                }
                if (clip != null && OxConfig.importJson(clip.toString()) > 0) {
                    OxBadges.onSettingsChanged();
                    listView.adapter.update(true);
                    BulletinFactory.of(this).createSuccessBulletin(getString(R.string.OxImported)).show();
                } else {
                    BulletinFactory.of(this).createErrorBulletin(getString(R.string.OxImportFailed)).show();
                }
                break;
            }
            case ID_RESET:
                new AlertDialog.Builder(getContext(), getResourceProvider())
                    .setTitle(getString(R.string.OxReset))
                    .setMessage(getString(R.string.OxResetSure))
                    .setPositiveButton(getString(R.string.OxReset), (d, w) -> {
                        OxConfig.reset();
                        OxBadges.onSettingsChanged();
                        listView.adapter.update(true);
                    })
                    .setNegativeButton(getString(R.string.Cancel), null)
                    .makeRed(AlertDialog.BUTTON_POSITIVE)
                    .show();
                break;
            case ID_TAP_IN:
            case ID_TAP_OUT: {
                final String key = item.id == ID_TAP_IN ? "double_click_incoming" : "double_click_outgoing";
                OxConfig.setInt(key, (OxConfig.getInt(key) + 1) % 6);
                listView.adapter.update(true);
                break;
            }
            case ID_HIDE_REACT_PM:
            case ID_HIDE_REACT_GROUPS:
            case ID_HIDE_REACT_CHANNELS:
                OxConfig.toggle(item.id == ID_HIDE_REACT_PM ? "hide_reactions_private" : item.id == ID_HIDE_REACT_GROUPS ? "hide_reactions_groups" : "hide_reactions_channels");
                listView.adapter.update(true);
                break;
            case ID_QUOTE_DELETED_TEXT:
            case ID_QUOTE_DELETED_AUTHOR:
                OxConfig.toggle(item.id == ID_QUOTE_DELETED_TEXT ? "quote_deleted_text" : "quote_deleted_author");
                listView.adapter.update(true);
                break;
            case ID_TRANSLATE_PROVIDER:
                OxConfig.setInt("translate_provider", OxConfig.getInt("translate_provider") == 1 ? 0 : 1);
                listView.adapter.update(true);
                break;
            case ID_ORIGINAL_QUALITY:
                OxConfig.toggle("prefer_original_quality");
                listView.adapter.update(true);
                break;
            case ID_HIDE_STATUS:
                OxConfig.toggle("hide_status");
                listView.adapter.update(true);
                break;
            case ID_GIF_BOT:
                showTextDialog(R.string.OxGifBot, "gif_bot", 64, false);
                break;
            case ID_STATIC_REACTIONS:
                OxConfig.toggle("static_reactions_enabled");
                listView.adapter.update(true);
                break;
            case ID_STATIC_REACTIONS_LIST:
                showTextDialog(R.string.OxStaticReactionsList, "static_reactions_list", 200, false);
                break;
            case ID_BUG_HELPER:
                OxConfig.toggle("smart_bug_report_helper");
                listView.adapter.update(true);
                break;
            case ID_MENU_REPEAT:
            case ID_MENU_DETAILS:
            case ID_MENU_COPY_PHOTO:
            case ID_MENU_CLEAN_LINK:
                OxConfig.toggle(item.id == ID_MENU_REPEAT ? "menu_repeat" : item.id == ID_MENU_DETAILS ? "menu_details" : item.id == ID_MENU_COPY_PHOTO ? "menu_copy_photo" : "menu_clean_link");
                listView.adapter.update(true);
                break;
            case ID_MONET:
                OxConfig.toggle("monet_colors");
                Theme.setOxMonet(OxConfig.getBool("monet_colors"));
                if (getParentLayout() != null) {
                    getParentLayout().rebuildAllFragmentViews(false, false);
                }
                listView.adapter.update(true);
                break;
            case ID_AMOLED:
                OxConfig.toggle("amoled_pure_black");
                Theme.setOxAmoledBlack(OxConfig.getBool("amoled_pure_black"));
                if (getParentLayout() != null) {
                    getParentLayout().rebuildAllFragmentViews(false, false);
                }
                break;
            case ID_SEEK_STEP: {
                final int[] steps = {5, 10, 15, 30};
                final int current = OxConfig.getInt("video_seek_step");
                int next = steps[0];
                for (int i = 0; i < steps.length; i++) {
                    if (steps[i] == current) {
                        next = steps[(i + 1) % steps.length];
                        break;
                    }
                }
                OxConfig.setInt("video_seek_step", next);
                listView.adapter.update(true);
                break;
            }
            case ID_CHECK_UPDATES:
                org.oxdesktop.OxUpdate.check(getParentActivity(), true);
                break;
            case ID_AUTO_UPDATE:
                OxConfig.setInt(org.oxdesktop.OxUpdate.KEY_AUTO, org.oxdesktop.OxUpdate.autoEnabled() ? 2 : 0);
                listView.adapter.update(true);
                break;
            case ID_AVATAR_CORNERS: {
                final int v = OxConfig.getInt("avatar_corners");
                OxConfig.setInt("avatar_corners", v >= 28 ? 0 : Math.min(28, v + 4));
                getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
                getParentLayout().rebuildAllFragmentViews(false, false);
                listView.adapter.update(true);
                break;
            }
            case ID_STREAMER:
            case ID_STREAMER_CAPTURE:
                if (item.id == ID_STREAMER) {
                    OxConfig.toggle("streamer_mode");
                } else {
                    OxConfig.setInt("streamer_capture", OxConfig.getInt("streamer_capture") != 0 ? 0 : 1);
                }
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.didSetPasscode);
                getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
                listView.adapter.update(true);
                break;
            case ID_DELETED_OPACITY:
                OxConfig.setInt("deleted_opacity", (OxConfig.getInt("deleted_opacity") + 10) % 90);
                getNotificationCenter().postNotificationName(NotificationCenter.oxMessagesDeleted);
                listView.adapter.update(true);
                break;
            case ID_DELETED_COLOR:
                showTextDialog(R.string.OxDeletedMarkColor, "deleted_mark_color", 9, false);
                break;
            case ID_DELETED_MARK:
                showDeletedMarkDialog();
                break;
            case ID_UNLIMITED_STICKERS:
                OxConfig.toggle("unlimited_recent_stickers");
                listView.adapter.update(true);
                break;
            case ID_NAME_ACCENT:
                OxConfig.toggle("name_accent");
                listView.adapter.update(true);
                break;
            case ID_CHARS_COUNTER:
                OxConfig.toggle("chars_counter");
                listView.adapter.update(true);
                break;
            case ID_HIDE_SEND_AS:
                OxConfig.toggle("hide_send_as");
                listView.adapter.update(true);
                break;
            case ID_QUOTE_REPLY:
                OxConfig.toggle("quote_reply");
                listView.adapter.update(true);
                break;
            case ID_FORWARD_MODE:
                OxConfig.setInt("default_forward_mode", (OxConfig.getInt("default_forward_mode") + 1) % 3);
                listView.adapter.update(true);
                break;
            case ID_BOTTOM_BUTTON:
                OxConfig.setInt("bottom_button", (OxConfig.getInt("bottom_button") + 1) % 3);
                listView.adapter.update(true);
                break;
            case ID_FOLDER_COUNTER:
                OxConfig.setInt("folder_counter", OxConfig.getInt("folder_counter") == 1 ? 0 : 1);
                getMessagesStorage().updateMutedDialogsFiltersCounters();
                listView.adapter.update(true);
                break;
            case ID_HIDE_ALL_CHATS:
                OxConfig.toggle("hide_all_chats");
                getNotificationCenter().postNotificationName(NotificationCenter.dialogFiltersUpdated);
                listView.adapter.update(true);
                break;
            case ID_SEND_HD:
                OxConfig.toggle("always_send_hd");
                listView.adapter.update(true);
                break;
            case ID_POLLS_PM:
                OxConfig.toggle("polls_in_pm");
                listView.adapter.update(true);
                break;
            case ID_REMOVE_TAIL:
                OxConfig.toggle("remove_message_tail");
                listView.adapter.update(true);
                break;
            case ID_ONLINE_DOT:
                OxConfig.toggle("online_indicator");
                listView.adapter.update(true);
                break;
            case ID_HIDE_STORIES:
                OxConfig.toggle("hide_stories");
                getNotificationCenter().postNotificationName(NotificationCenter.storiesUpdated);
                listView.adapter.update(true);
                break;
            case ID_MENU_REPORT:
                OxConfig.toggle("show_report_button");
                listView.adapter.update(true);
                break;
            case ID_STICKER_TIME:
                OxConfig.setInt("sticker_time", (OxConfig.getInt("sticker_time") + 1) % 3);
                listView.adapter.update(true);
                break;
            case ID_EDITED_ICON:
            case ID_FORWARD_COUNT:
                OxConfig.toggle(item.id == ID_EDITED_ICON ? "edited_icon" : "forward_count");
                listView.adapter.update(true);
                break;
            case ID_COMMA_MENTION:
            case ID_HIDE_COPY_TOAST:
            case ID_DISABLE_MARKDOWN:
                OxConfig.toggle(item.id == ID_COMMA_MENTION ? "comma_after_mention" : item.id == ID_HIDE_COPY_TOAST ? "hide_copy_toast" : "disable_markdown");
                listView.adapter.update(true);
                break;
            case ID_HIDE_SHARE:
                OxConfig.toggle("hide_share_button");
                listView.adapter.update(true);
                break;
            case ID_GREETING_WAVE:
                OxConfig.toggle("disable_greeting_sticker");
                listView.adapter.update(true);
                break;
            case ID_LOCAL_LAST_SEEN:
                OxConfig.toggle(OxLastSeen.KEY_ENABLED);
                listView.adapter.update(true);
                break;
            case ID_ANTI_DELETE:
                OxConfig.toggle(OxAntiDelete.KEY_ENABLED);
                listView.adapter.update(true);
                break;
            case ID_GHOST:
                OxConfig.toggle(OxGhost.KEY_ENABLED);
                listView.adapter.update(true);
                break;
            case ID_GHOST_ONLINE:
            case ID_GHOST_READ_PMS:
            case ID_GHOST_READ_GROUPS:
            case ID_GHOST_READ_CHANNELS:
            case ID_GHOST_TYPING:
                if (!OxGhost.enabled()) {
                    return;
                }
                OxConfig.toggle(ghostKey(item.id));
                listView.adapter.update(true);
                break;
            case ID_BADGES:
                OxConfig.toggle(OxConfig.KEY_BADGES_ENABLED);
                OxBadges.onSettingsChanged();
                listView.adapter.update(true);
                break;
            case ID_EXTERA_BADGES:
                if (!OxConfig.badgesEnabled()) {
                    return;
                }
                OxConfig.toggle(OxConfig.KEY_EXTERA_BADGES);
                OxBadges.onSettingsChanged();
                listView.adapter.update(true);
                break;
            case ID_OCR_ENABLED:
            case ID_OCR_BUTTON:
                if (item.id == ID_OCR_BUTTON && !OxConfig.getBool("ocr_enabled")) {
                    break;
                }
                OxConfig.toggle(item.id == ID_OCR_ENABLED ? "ocr_enabled" : "ocr_show_button");
                listView.adapter.update(true);
                break;
            case ID_STREAMER_PROFILE:
                OxConfig.toggle("streamer_profile");
                listView.adapter.update(true);
                break;
            case ID_STREAMER_FULL:
                OxConfig.toggle("streamer_full");
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogsNeedReload);
                listView.adapter.update(true);
                break;
            case ID_STREAMER_ID:
                OxConfig.setInt("streamer_id", (OxConfig.getInt("streamer_id") + 1) % 3);
                listView.adapter.update(true);
                break;
            case ID_STREAMER_OWN_NAME:
            case ID_STREAMER_OWN_AVATAR:
                OxConfig.toggle(item.id == ID_STREAMER_OWN_NAME ? "streamer_name" : "streamer_avatar");
                listView.adapter.update(true);
                break;
            case ID_STREAMER_USERNAME:
                OxConfig.setInt("streamer_username", OxConfig.getInt("streamer_username") == 2 ? 0 : 2);
                listView.adapter.update(true);
                break;
            case ID_STREAMER_PHONE:
                OxConfig.setInt("streamer_phone", (OxConfig.getInt("streamer_phone") + 1) % 3);
                listView.adapter.update(true);
                break;
            case ID_PITCH:
                OxConfig.toggle("pitch_preserved_speed");
                listView.adapter.update(true);
                break;
            case ID_PAUSE_VIDEO:
            case ID_PAUSE_VOICE:
            case ID_PAUSE_ROUND:
                OxConfig.toggle(item.id == ID_PAUSE_VIDEO ? "pause_on_minimize_video" : item.id == ID_PAUSE_VOICE ? "pause_on_minimize_voice" : "pause_on_minimize_round");
                listView.adapter.update(true);
                break;
            case ID_LINK_DEVELOPER:
                Browser.openUrl(getContext(), "https://t.me/radoqi");
                break;
            case ID_LINK_CHANNEL:
                Browser.openUrl(getContext(), "https://t.me/oxDesktop");
                break;
            case ID_LINK_CHANGELOG:
                Browser.openUrl(getContext(), "https://t.me/oxDesktop_Cl");
                break;
            case ID_SOURCE:
                Browser.openUrl(getContext(), SOURCE_URL);
                break;
            case ID_DESKTOP:
                Browser.openUrl(getContext(), DESKTOP_URL);
                break;
        }
    }

    private static String deletedMarkLabel() {
        final String text = OxConfig.getString(OxAntiDelete.KEY_MARK_TEXT);
        return text.isEmpty() ? getString(R.string.OxDeletedMarkDefault) : text;
    }

    /** Text setting editor; secret = API key: not prefilled, hidden input, empty keeps the old value. */
    private void showTextDialog(int title, String key, int maxLength, boolean secret) {
        final Context context = getContext();
        if (context == null) {
            return;
        }
        final org.telegram.ui.Components.EditTextBoldCursor editText = new org.telegram.ui.Components.EditTextBoldCursor(context);
        if (!secret) {
            editText.setText(OxConfig.getString(key));
        } else {
            editText.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            editText.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
            editText.setHint(getString(org.oxdesktop.OxAi.hasKey() ? R.string.OxAiKeySet : R.string.OxAiKeyMissing));
        }
        editText.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 16);
        editText.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider()));
        editText.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText, getResourceProvider()));
        editText.setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider()));
        editText.setLineColors(Theme.getColor(Theme.key_windowBackgroundWhiteInputField, getResourceProvider()), Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, getResourceProvider()), Theme.getColor(Theme.key_text_RedRegular, getResourceProvider()));
        editText.setSingleLine(true);
        editText.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(maxLength)});
        editText.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8));
        final android.widget.FrameLayout container = new android.widget.FrameLayout(context);
        container.addView(editText, org.telegram.ui.Components.LayoutHelper.createFrame(org.telegram.ui.Components.LayoutHelper.MATCH_PARENT, org.telegram.ui.Components.LayoutHelper.WRAP_CONTENT, android.view.Gravity.TOP, 24, 8, 24, 8));
        final AlertDialog.Builder builder = new AlertDialog.Builder(context, getResourceProvider())
            .setTitle(getString(title))
            .setView(container)
            .setPositiveButton(getString(R.string.Save), (d, w) -> {
                final String value = editText.getText() == null ? "" : editText.getText().toString().trim();
                if (!secret || !value.isEmpty()) {
                    OxConfig.setString(key, value);
                }
                listView.adapter.update(true);
            })
            .setNegativeButton(getString(R.string.Cancel), null);
        if (secret) {
            final int provider = org.oxdesktop.OxAi.provider();
            if (org.oxdesktop.OxAi.KEY_PAGES[provider] != null) {
                builder.setNeutralButton(getString(R.string.OxAiGetKey), (d, w) -> Browser.openUrl(getContext(), org.oxdesktop.OxAi.KEY_PAGES[provider]));
            }
            if (org.oxdesktop.OxAi.hasKey()) {
                builder.setNegativeButton(getString(R.string.Delete), (d, w) -> {
                    OxConfig.setString(key, "");
                    listView.adapter.update(true);
                });
            }
        }
        builder.show();
    }

    private void showDeletedMarkDialog() {
        final Context context = getContext();
        if (context == null) {
            return;
        }
        final org.telegram.ui.Components.EditTextBoldCursor editText = new org.telegram.ui.Components.EditTextBoldCursor(context);
        editText.setText(OxConfig.getString(OxAntiDelete.KEY_MARK_TEXT));
        editText.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 16);
        editText.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider()));
        editText.setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider()));
        editText.setLineColors(Theme.getColor(Theme.key_windowBackgroundWhiteInputField, getResourceProvider()), Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, getResourceProvider()), Theme.getColor(Theme.key_text_RedRegular, getResourceProvider()));
        editText.setSingleLine(true);
        editText.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});
        editText.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8));
        final android.widget.FrameLayout container = new android.widget.FrameLayout(context);
        container.addView(editText, org.telegram.ui.Components.LayoutHelper.createFrame(org.telegram.ui.Components.LayoutHelper.MATCH_PARENT, org.telegram.ui.Components.LayoutHelper.WRAP_CONTENT, android.view.Gravity.TOP, 24, 8, 24, 8));
        new AlertDialog.Builder(context, getResourceProvider())
            .setTitle(getString(R.string.OxDeletedMark))
            .setView(container)
            .setPositiveButton(getString(R.string.Save), (d, w) -> {
                OxConfig.setString(OxAntiDelete.KEY_MARK_TEXT, editText.getText() == null ? "" : editText.getText().toString().trim());
                getNotificationCenter().postNotificationName(NotificationCenter.oxMessagesDeleted);
                listView.adapter.update(true);
            })
            .setNegativeButton(getString(R.string.Cancel), null)
            .show();
    }

    private static String forwardModeName(int mode) {
        return getString(mode == 1 ? R.string.OxForwardNoAuthor : mode == 2 ? R.string.OxForwardNoCaption : R.string.OxForwardStandard);
    }

    private static String actionName(int action) {
        switch (action) {
            case 1: return getString(R.string.OxActionReaction);
            case 2: return getString(R.string.OxActionEdit);
            case 3: return getString(R.string.OxActionCopy);
            case 4: return getString(R.string.OxActionForward);
            case 5: return getString(R.string.OxActionNone);
            default: return getString(R.string.OxActionReply);
        }
    }

    private static String boostName() {
        switch (OxConfig.getInt("download_boost")) {
            case 1: return getString(R.string.OxBoostMedium);
            case 2: return getString(R.string.OxBoostMax);
            default: return getString(R.string.OxBoostOff);
        }
    }

    private static String idModeName() {
        switch (OxProfile.idMode()) {
            case OxProfile.ID_HIDDEN: return getString(R.string.OxIdHidden);
            case OxProfile.ID_BOT: return getString(R.string.OxIdBot);
            default: return getString(R.string.OxIdTelegram);
        }
    }

    private static String ghostKey(int id) {
        switch (id) {
            case ID_GHOST_ONLINE: return OxGhost.KEY_HIDE_ONLINE;
            case ID_GHOST_READ_PMS: return OxGhost.KEY_HIDE_READ_PMS;
            case ID_GHOST_READ_GROUPS: return OxGhost.KEY_HIDE_READ_GROUPS;
            case ID_GHOST_READ_CHANNELS: return OxGhost.KEY_HIDE_READ_CHANNELS;
            default: return OxGhost.KEY_HIDE_TYPING;
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
