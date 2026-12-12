"""
exteraGram-compatible client_utils (oxDesktop for Android).

Controllers are the real Telegram-Android objects (Chaquopy proxies), as on exteraGram.
"""

from java import dynamic_proxy, jclass

_OxPlugins = jclass("org.oxdesktop.plugins.OxPlugins")
_UserConfig = jclass("org.telegram.messenger.UserConfig")
_AccountInstance = jclass("org.telegram.messenger.AccountInstance")
_RequestDelegate = jclass("org.telegram.tgnet.RequestDelegate")
_Runnable = jclass("java.lang.Runnable")

PLUGINS_QUEUE = "pluginsQueue"
STAGE_QUEUE = "stageQueue"
GLOBAL_QUEUE = "globalQueue"
CACHE_CLEAR_QUEUE = "cacheClearQueue"
SEARCH_QUEUE = "searchQueue"
PHONE_BOOK_QUEUE = "phoneBookQueue"
THEME_QUEUE = "themeQueue"
EXTERNAL_NETWORK_QUEUE = "externalNetworkQueue"


class _Run(dynamic_proxy(_Runnable)):
    def __init__(self, fn):
        super().__init__()
        self._fn = fn

    def run(self):
        try:
            self._fn()
        except Exception:
            import traceback
            import ox_plugin_host
            ox_plugin_host.log("queued task failed:\n" + traceback.format_exc(limit=8))


def _account(account=None):
    return int(_UserConfig.selectedAccount if account is None else account)


def get_selected_account():
    return _account()


def run_on_queue(fn, queue_name=PLUGINS_QUEUE, delay=0):
    _OxPlugins.postToQueue(str(queue_name), _Run(fn), int(delay or 0))


def get_queue_by_name(name):
    return _OxPlugins.queueByName(str(name))


def get_account_instance(account=None):
    return _AccountInstance.getInstance(_account(account))


def get_messages_controller(account=None):
    return get_account_instance(account).getMessagesController()


def get_contacts_controller(account=None):
    return get_account_instance(account).getContactsController()


def get_media_data_controller(account=None):
    return get_account_instance(account).getMediaDataController()


def get_connections_manager(account=None):
    return get_account_instance(account).getConnectionsManager()


def get_location_controller(account=None):
    return get_account_instance(account).getLocationController()


def get_notifications_controller(account=None):
    return get_account_instance(account).getNotificationsController()


def get_messages_storage(account=None):
    return get_account_instance(account).getMessagesStorage()


def get_send_messages_helper(account=None):
    return get_account_instance(account).getSendMessagesHelper()


def get_file_loader(account=None):
    return get_account_instance(account).getFileLoader()


def get_secret_chat_helper(account=None):
    return get_account_instance(account).getSecretChatHelper()


def get_download_controller(account=None):
    return get_account_instance(account).getDownloadController()


def get_notification_center(account=None):
    return get_account_instance(account).getNotificationCenter()


def get_media_controller():
    return jclass("org.telegram.messenger.MediaController").getInstance()


def get_user_config(account=None):
    return get_account_instance(account).getUserConfig()


def get_last_fragment():
    return jclass("org.telegram.ui.LaunchActivity").getLastFragment()


class RequestCallback(dynamic_proxy(_RequestDelegate)):
    """RequestDelegate implemented in Python: fn(response, error)."""

    def __init__(self, fn):
        super().__init__()
        self._fn = fn

    def run(self, response, error):
        try:
            self._fn(response, error)
        except Exception:
            import traceback
            import ox_plugin_host
            ox_plugin_host.log("request callback failed:\n" + traceback.format_exc(limit=8))


def send_request(request, fn=None, account=None):
    """Sends a TLObject; fn(response, error) is called on Telegram's stage queue."""
    callback = fn if isinstance(fn, RequestCallback) else RequestCallback(fn or (lambda r, e: None))
    return get_connections_manager(account).sendRequest(request, callback)


def _send_params(params):
    params_class = jclass("org.telegram.messenger.SendMessagesHelper$SendMessageParams")
    if isinstance(params, params_class):
        return params
    data = dict(params or {})
    message = data.get("message", data.get("text"))
    peer = int(data.get("peer", data.get("peer_id", 0)))
    result = params_class.of(None if message is None else str(message), peer)
    reply = data.get("replyToMsg")
    if reply is not None:
        result.replyToMsg = reply
        result.replyToTopMsg = data.get("replyToTopMsg")
    if data.get("entities") is not None:
        result.entities = data["entities"]
    if "notify" in data:
        result.notify = bool(data["notify"])
    if data.get("scheduleDate"):
        result.scheduleDate = int(data["scheduleDate"])
    return result


def send_message(params, account=None):
    """Sends SendMessageParams or a dict (peer, message, replyToMsg, entities, notify...)."""
    built = _send_params(params)
    helper = get_send_messages_helper(account)
    run_on_ui_thread_safe(lambda: helper.sendMessage(built))


def send_text(peer_id, text, replyToMsg=None, account=None, **kwargs):
    send_message({"peer": peer_id, "message": text, "replyToMsg": replyToMsg}, account=account)


def run_on_ui_thread_safe(fn, delay=0):
    jclass("org.telegram.messenger.AndroidUtilities").runOnUIThread(_Run(fn), int(delay or 0))


class AccountClient:
    def __init__(self, account=None):
        self._account = account

    def __call__(self, account=None):
        return AccountClient(account)

    @property
    def account(self):
        return _account(self._account)

    def get_account_instance(self):
        return get_account_instance(self._account)

    def get_messages_controller(self):
        return get_messages_controller(self._account)

    def get_contacts_controller(self):
        return get_contacts_controller(self._account)

    def get_media_data_controller(self):
        return get_media_data_controller(self._account)

    def get_connections_manager(self):
        return get_connections_manager(self._account)

    def get_messages_storage(self):
        return get_messages_storage(self._account)

    def get_send_messages_helper(self):
        return get_send_messages_helper(self._account)

    def get_file_loader(self):
        return get_file_loader(self._account)

    def get_user_config(self):
        return get_user_config(self._account)

    def send_request(self, request, fn=None):
        return send_request(request, fn, self._account)

    def send_message(self, params):
        return send_message(params, self._account)

    def send_text(self, peer_id, text, replyToMsg=None, **kwargs):
        return send_text(peer_id, text, replyToMsg, self._account)
