"""Per-plugin settings: one JSON file per plugin id in <plugins>/settings."""

import json
import os
import threading

_dir = None
_cache = {}
_lock = threading.RLock()


def init(settings_dir):
    global _dir
    _dir = settings_dir
    _cache.clear()


def _path(plugin_id):
    return os.path.join(_dir, "%s.json" % plugin_id)


def get_settings(plugin_id):
    with _lock:
        if plugin_id not in _cache:
            try:
                with open(_path(plugin_id), encoding="utf-8") as f:
                    data = json.load(f)
            except Exception:
                data = {}
            _cache[plugin_id] = data if isinstance(data, dict) else {}
        return dict(_cache[plugin_id])


def get_setting(plugin_id, key, default=None):
    if not plugin_id or key is None:
        return default
    return get_settings(plugin_id).get(str(key), default)


def set_setting(plugin_id, key, value):
    if not plugin_id or key is None:
        return
    with _lock:
        data = get_settings(plugin_id)
        data[str(key)] = value
        _cache[plugin_id] = data
        tmp = _path(plugin_id) + ".tmp"
        with open(tmp, "w", encoding="utf-8") as f:
            json.dump(data, f, ensure_ascii=False)
        os.replace(tmp, _path(plugin_id))
