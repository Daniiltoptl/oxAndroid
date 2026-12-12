"""
Settings items returned by BasePlugin.create_settings() (exteraGram API).
Shown by OxPluginSettingsActivity; values are stored with plugin_settings.
"""


class _Item:
    def __init__(self, **kwargs):
        for key, value in kwargs.items():
            setattr(self, key, value)

    def __repr__(self):
        return "%s(%r)" % (type(self).__name__, self.__dict__)


class Header(_Item):
    def __init__(self, text="", **kwargs):
        super().__init__(text=text, **kwargs)


class Divider(_Item):
    def __init__(self, text=None, **kwargs):
        super().__init__(text=text, **kwargs)


class Switch(_Item):
    def __init__(self, key=None, text="", default=False, subtext=None, icon=None,
                 on_change=None, on_long_click=None, **kwargs):
        super().__init__(key=key, text=text, default=default, subtext=subtext, icon=icon,
                         on_change=on_change, on_long_click=on_long_click, **kwargs)


class Selector(_Item):
    def __init__(self, key=None, text="", default=0, items=None, icon=None,
                 on_change=None, on_long_click=None, **kwargs):
        super().__init__(key=key, text=text, default=default, items=list(items or []),
                         icon=icon, on_change=on_change, on_long_click=on_long_click, **kwargs)


class Input(_Item):
    def __init__(self, key=None, text="", default="", subtext=None, icon=None,
                 on_change=None, on_long_click=None, **kwargs):
        super().__init__(key=key, text=text, default=default, subtext=subtext, icon=icon,
                         on_change=on_change, on_long_click=on_long_click, **kwargs)


class EditText(_Item):
    def __init__(self, key=None, hint="", default="", multiline=False, max_length=None,
                 mask=None, on_change=None, **kwargs):
        super().__init__(key=key, hint=hint, default=default, multiline=multiline,
                         max_length=max_length, mask=mask, on_change=on_change, **kwargs)


class Text(_Item):
    def __init__(self, text="", icon=None, accent=False, red=False, on_click=None,
                 create_sub_fragment=None, on_long_click=None, **kwargs):
        super().__init__(text=text, icon=icon, accent=accent, red=red, on_click=on_click,
                         create_sub_fragment=create_sub_fragment, on_long_click=on_long_click,
                         **kwargs)
