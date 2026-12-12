"""exteraGram-compatible BulletinHelper (oxDesktop for Android)."""

from java import jclass

_OxPlugins = jclass("org.oxdesktop.plugins.OxPlugins")


class BulletinHelper:
    @staticmethod
    def show_info(message, fragment=None):
        _OxPlugins.bulletin(0, str(message))

    @staticmethod
    def show_success(message, fragment=None):
        _OxPlugins.bulletin(1, str(message))

    @staticmethod
    def show_error(message, fragment=None):
        _OxPlugins.bulletin(2, str(message))

    @staticmethod
    def show_simple(message, icon_res_id=0, fragment=None):
        _OxPlugins.bulletin(0, str(message))

    @staticmethod
    def show_copied_to_clipboard(message=None, fragment=None):
        _OxPlugins.bulletin(1, str(message) if message else "Copied")
