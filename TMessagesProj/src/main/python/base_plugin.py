"""
exteraGram-compatible plugin base (oxDesktop for Android).

Supported: on_plugin_load/on_plugin_unload, on_send_message_hook, add_hook with
pre_request_hook/post_request_hook, on_app_event, create_settings, get_setting/set_setting.
Not yet: Java method hooking (hook_method & co. log a notice and return None), menu items.
"""

from dataclasses import dataclass
from typing import Any, Callable, Dict, Optional

import ox_plugin_host as _host


class HookStrategy:
    DEFAULT = "DEFAULT"
    CANCEL = "CANCEL"
    MODIFY = "MODIFY"
    MODIFY_FINAL = "MODIFY_FINAL"
    NONE = DEFAULT


class HookResult:
    __slots__ = ("strategy", "request", "response", "update", "updates", "params", "result")

    def __init__(self, strategy=HookStrategy.DEFAULT, request=None, response=None,
                 update=None, updates=None, params=None, result=None):
        self.strategy = strategy
        self.request = request
        self.response = response
        self.update = update
        self.updates = updates
        self.params = params
        self.result = result

    @classmethod
    def cancel(cls):
        return cls(strategy=HookStrategy.CANCEL)

    @classmethod
    def default(cls):
        return cls(strategy=HookStrategy.DEFAULT)

    @classmethod
    def modify(cls, params=None, request=None, response=None, update=None, result=None):
        return cls(strategy=HookStrategy.MODIFY, params=params, request=request,
                   response=response, update=update, result=result)

    def __repr__(self):
        return "HookResult(strategy=%r)" % self.strategy


class AppEvent:
    START = "START"
    STOP = "STOP"
    PAUSE = "PAUSE"
    RESUME = "RESUME"


class MenuItemType:
    MESSAGE_CONTEXT_MENU = "MESSAGE_CONTEXT_MENU"
    DRAWER_MENU = "DRAWER_MENU"
    MAIN_MENU = "MAIN_MENU"
    CHAT_ACTION_MENU = "CHAT_ACTION_MENU"
    PROFILE_ACTION_MENU = "PROFILE_ACTION_MENU"


@dataclass
class MenuItemData:
    menu_type: str
    text: str
    on_click: Optional[Callable[[Dict[str, Any]], None]] = None
    item_id: Optional[str] = None
    icon: Optional[str] = None
    subtext: Optional[str] = None
    condition: Optional[str] = None
    priority: int = 0


class MethodHook:
    def before_hooked_method(self, param):
        pass

    def after_hooked_method(self, param):
        pass


class MethodReplacement:
    def replace_hooked_method(self, param):
        return None


XposedHook = MethodHook


class _PluginLogger:
    def __init__(self, plugin):
        self._plugin = plugin

    def _write(self, level, message, args):
        try:
            text = str(message) % args if args else str(message)
        except Exception:
            text = "%s %r" % (message, args)
        self._plugin.log("%s: %s" % (level, text))

    def debug(self, message, *args):
        self._write("DEBUG", message, args)

    def info(self, message, *args):
        self._write("INFO", message, args)

    def warning(self, message, *args):
        self._write("WARNING", message, args)

    def error(self, message, *args):
        self._write("ERROR", message, args)

    def exception(self, message, *args):
        import traceback
        self._write("ERROR", str(message) + "\n" + traceback.format_exc(limit=6), args)


class BasePlugin:
    MenuType = MenuItemType
    id: Optional[str] = None

    def on_plugin_load(self):
        fallback = getattr(self, "on_load", None)
        if callable(fallback):
            return fallback()

    def on_plugin_unload(self):
        fallback = getattr(self, "on_unload", None)
        if callable(fallback):
            return fallback()

    def on_app_event(self, event_type):
        pass

    def create_settings(self):
        return None

    def pre_request_hook(self, request_name, account, request):
        return None

    def post_request_hook(self, request_name, account, response, error):
        return None

    def on_send_message_hook(self, account, params):
        return None

    def on_update_hook(self, update_name, account, update):
        return None

    def on_updates_hook(self, container_name, account, updates):
        return None

    def _ox_attach(self, plugin_id):
        self.id = plugin_id
        self.__dict__.setdefault("_ox_unsupported", [])

    @property
    def plugin_id(self):
        return self.id

    def log(self, msg):
        _host.log("[%s] %s" % (self.id or "?", msg))

    @property
    def logger(self):
        if "_ox_logger" not in self.__dict__:
            self.__dict__["_ox_logger"] = _PluginLogger(self)
        return self.__dict__["_ox_logger"]

    # Settings

    def get_setting(self, key, default=None):
        import plugin_settings
        return plugin_settings.get_setting(self.id, key, default)

    def set_setting(self, key, value, reload_settings=False):
        import plugin_settings
        plugin_settings.set_setting(self.id, key, value)

    def export_settings(self):
        import plugin_settings
        return plugin_settings.get_settings(self.id)

    def import_settings(self, settings, reload_settings=True):
        import plugin_settings
        for key, value in dict(settings or {}).items():
            plugin_settings.set_setting(self.id, key, value)

    # Request and send hooks

    def add_hook(self, name, match_substring=False, priority=0):
        if str(name) == "on_send_message_hook":
            self.add_on_send_message_hook(priority)
            return
        _host.add_request_hook(self.id, str(name), bool(match_substring), int(priority or 0))

    def remove_hook(self, name):
        if str(name) == "on_send_message_hook":
            _host.remove_send_hook(self.id)
            return
        _host.remove_request_hook(self.id, str(name))

    def add_on_send_message_hook(self, priority=0):
        _host.add_send_hook(self.id, int(priority or 0))

    def remove_on_send_message_hook(self):
        _host.remove_send_hook(self.id)

    # Not supported yet on Android: reported on the plugin's page

    def _ox_unsupported_api(self, what):
        notes = self.__dict__.setdefault("_ox_unsupported", [])
        if what not in notes and len(notes) < 32:
            notes.append(what)
        self.log("%s is not supported in oxDesktop for Android yet" % what)

    def add_menu_item(self, menu_item_data=None, *args, **kwargs):
        self._ox_unsupported_api("add_menu_item")
        return None

    def remove_menu_item(self, item_id):
        pass

    def hook_method(self, method, handler=None, priority=50, **kwargs):
        self._ox_unsupported_api("hook_method")
        return None

    def hook_all_methods(self, clazz, method_name, handler=None, priority=50, **kwargs):
        self._ox_unsupported_api("hook_all_methods")
        return []

    def hook_all_constructors(self, clazz, handler=None, priority=50, **kwargs):
        self._ox_unsupported_api("hook_all_constructors")
        return []

    def unhook_method(self, unhook_obj):
        pass

    @property
    def client(self):
        import client_utils
        return client_utils.AccountClient(None)
