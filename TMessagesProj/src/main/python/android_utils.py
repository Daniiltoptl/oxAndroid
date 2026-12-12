"""exteraGram-compatible android_utils (oxDesktop for Android)."""

from java import dynamic_proxy, jclass

_AndroidUtilities = jclass("org.telegram.messenger.AndroidUtilities")


def log(obj):
    import ox_plugin_host
    ox_plugin_host.log(obj)


def run_on_ui_thread(fn, delay=0):
    import client_utils
    client_utils.run_on_ui_thread_safe(fn, delay)


def copy_to_clipboard(text):
    return bool(_AndroidUtilities.addToClipboard(str(text)))


class OnClickListener(dynamic_proxy(jclass("android.view.View$OnClickListener"))):
    def __init__(self, fn):
        super().__init__()
        self._fn = fn

    def onClick(self, view):
        self._fn(view)


class R(dynamic_proxy(jclass("java.lang.Runnable"))):
    def __init__(self, fn):
        super().__init__()
        self._fn = fn

    def run(self):
        self._fn()
