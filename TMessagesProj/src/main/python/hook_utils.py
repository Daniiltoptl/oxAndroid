"""
exteraGram-compatible hook_utils (oxDesktop for Android): class lookup and reflection.
Java method hooking (Xposed-style) is not available yet; see base_plugin.hook_method.
"""

from java import jclass


def find_class(name):
    try:
        return jclass(str(name))
    except Exception:
        return None


def _java_class(obj):
    if obj is None:
        return None
    try:
        return obj.getClass()
    except Exception:
        return None


def _field(clazz, name):
    current = clazz
    while current is not None:
        try:
            field = current.getDeclaredField(name)
            field.setAccessible(True)
            return field
        except Exception:
            current = current.getSuperclass()
    return None


def get_private_field(obj, name):
    field = _field(_java_class(obj), name)
    if field is None:
        return None
    try:
        return field.get(obj)
    except Exception:
        return None


def set_private_field(obj, name, value):
    field = _field(_java_class(obj), name)
    if field is None:
        return False
    try:
        field.set(obj, value)
        return True
    except Exception:
        return False


def get_static_private_field(clazz, name):
    try:
        cls = jclass("java.lang.Class").forName(clazz.getName() if hasattr(clazz, "getName") else str(clazz))
    except Exception:
        return None
    field = _field(cls, name)
    try:
        return field.get(None) if field is not None else None
    except Exception:
        return None


def set_static_private_field(clazz, name, value):
    try:
        cls = jclass("java.lang.Class").forName(clazz.getName() if hasattr(clazz, "getName") else str(clazz))
    except Exception:
        return False
    field = _field(cls, name)
    if field is None:
        return False
    try:
        field.set(None, value)
        return True
    except Exception:
        return False


get_field = get_private_field
set_field = set_private_field
