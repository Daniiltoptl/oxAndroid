"""
oxDesktop for Android: Python plugin host (exteraGram-compatible .plugin files).

Java side: org.oxdesktop.plugins.OxPlugins. Every call from Java goes through the functions
in the "Java API" section; they take and return plain values or JSON strings, except the hooks,
which receive the real Java objects (SendMessageParams, TLObject) like on exteraGram.

Security model (as on the desktop, PLUGIN_ISOLATION_STATUS.md): plugins run inside the app
process with the app's permissions. This is not a sandbox; the trust check and the review
screen before installing are the protection.
"""

import ast
import hashlib
import io
import json
import os
import re
import shutil
import sys
import threading
import traceback
import types
import zipfile

from java import jclass

_OxPlugins = jclass("org.oxdesktop.plugins.OxPlugins")

PLUGIN_EXT = ".plugin"
ELYX_EXT = ".elyx"
META_KEYS = ("id", "name", "description", "author", "version", "icon", "app_version",
             "sdk_version", "min_version", "requirements", "permissions")
_ID_PATTERN = re.compile(r"^[A-Za-z][A-Za-z0-9_-]{1,31}$")
_RESERVED_IDS = {"sys", "os", "java", "base_plugin", "client_utils", "hook_utils",
                 "android_utils", "ui", "ox_plugin_host", "plugin_settings"}
MAX_PLUGIN_SIZE = 8 * 1024 * 1024

_lock = threading.RLock()
_plugins_dir = None
_safe_mode = False
_unknown_sources = False
_records = {}          # id -> Record
_send_hooks = {}       # id -> priority
_request_hooks = {}    # id -> [(name, match_substring, priority)]
_setting_callbacks = {}  # (plugin_id, index) -> item
_state = None
_trusted = None


def log(message):
    try:
        _OxPlugins.log(str(message))
    except Exception:
        pass


# Files and state

def _settings_dir():
    path = os.path.join(_plugins_dir, "settings")
    os.makedirs(path, exist_ok=True)
    return path


def _read_json(path, default):
    try:
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    except Exception:
        return default


def _write_json(path, value):
    tmp = path + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        json.dump(value, f, ensure_ascii=False)
    os.replace(tmp, path)


def _state_data():
    global _state
    if _state is None:
        _state = _read_json(os.path.join(_plugins_dir, "_state.json"), {})
        if not isinstance(_state, dict):
            _state = {}
    return _state


def _save_state():
    _write_json(os.path.join(_plugins_dir, "_state.json"), _state_data())


def is_enabled(plugin_id):
    return bool(_state_data().get(plugin_id, {}).get("enabled", True))


def _set_enabled_state(plugin_id, enabled):
    _state_data().setdefault(plugin_id, {})["enabled"] = bool(enabled)
    _save_state()


def file_sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def _trusted_hashes():
    global _trusted
    if _trusted is None:
        data = _read_json(os.path.join(_plugins_dir, "_trusted.json"), [])
        _trusted = set(data) if isinstance(data, list) else set()
    return _trusted


def _add_trusted(digest):
    hashes = _trusted_hashes()
    if digest and digest not in hashes:
        hashes.add(digest)
        _write_json(os.path.join(_plugins_dir, "_trusted.json"), sorted(hashes))


def _is_verified(digest):
    """Listed in oxDesktop's trusted_hashes.json (OxBadges)."""
    try:
        return bool(_OxPlugins.isVerifiedHash(digest))
    except Exception:
        return False


# Metadata

def _literal(node):
    try:
        return ast.literal_eval(node)
    except Exception:
        return None


def _parse_plugin_source(source):
    tree = ast.parse(source)
    meta = {}
    for node in tree.body:
        targets = []
        if isinstance(node, ast.Assign):
            targets = [t for t in node.targets if isinstance(t, ast.Name)]
            value = node.value
        elif isinstance(node, ast.AnnAssign) and isinstance(node.target, ast.Name):
            targets = [node.target]
            value = node.value
        for target in targets:
            name = target.id
            if name.startswith("__") and name.endswith("__") and name[2:-2] in META_KEYS:
                literal = _literal(value) if value is not None else None
                if literal is not None:
                    meta[name[2:-2]] = literal
    return meta


def _simple_yaml(text):
    """Flat "key: value" YAML (refmap/metainfo of .elyx); lists as "- item" lines."""
    result = {}
    current = None
    for raw in text.splitlines():
        line = raw.split(" #", 1)[0].rstrip()
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        stripped = line.strip()
        if stripped.startswith("- ") and current is not None:
            if not isinstance(result.get(current), list):
                result[current] = []
            result[current].append(_yaml_scalar(stripped[2:]))
            continue
        if ":" in stripped and not line.startswith((" ", "\t")):
            key, value = stripped.split(":", 1)
            current = key.strip()
            value = value.strip()
            result[current] = _yaml_scalar(value) if value else None
    return result


def _yaml_scalar(value):
    value = value.strip()
    if len(value) >= 2 and value[0] == value[-1] and value[0] in "'\"":
        return value[1:-1]
    if value.startswith("[") and value.endswith("]"):
        return [_yaml_scalar(v) for v in value[1:-1].split(",") if v.strip()]
    if value.lower() in ("true", "false"):
        return value.lower() == "true"
    try:
        return int(value)
    except ValueError:
        return value


def _structured(name, data):
    text = data.decode("utf-8-sig")
    if name.lower().endswith(".json"):
        return json.loads(text)
    return _simple_yaml(text)


def _elyx_layout(archive):
    names = archive.namelist()
    refmap_name = None
    for candidate in ("refmap.yaml", "refmap.yml", "refmap.json"):
        found = sorted((n for n in names if os.path.basename(n).lower() == candidate),
                       key=lambda n: (n.count("/"), n))
        if found:
            refmap_name = found[0]
            break
    if refmap_name is None:
        raise ValueError("refmap.yaml / refmap.json is missing from the archive")
    prefix = os.path.dirname(refmap_name)
    prefix = prefix + "/" if prefix else ""
    refmap = _structured(refmap_name, archive.read(refmap_name)) or {}
    main = str(refmap.get("main") or "main.py").replace("\\", "/").strip("/")
    meta_name = str(refmap.get("metainfo") or "").replace("\\", "/").strip("/")
    if not meta_name:
        for candidate in ("metainfo.yaml", "metainfo.yml", "metainfo.json"):
            if prefix + candidate in names:
                meta_name = candidate
                break
    if prefix + main not in names:
        raise ValueError("entry module %r is missing" % main)
    if not meta_name or prefix + meta_name not in names:
        raise ValueError("metainfo file is missing")
    return prefix, main, meta_name


def _read_meta(path):
    if os.path.getsize(path) > MAX_PLUGIN_SIZE:
        raise ValueError("file is larger than 8 MB")
    if path.lower().endswith(ELYX_EXT):
        with zipfile.ZipFile(path) as archive:
            prefix, main, meta_name = _elyx_layout(archive)
            info = _structured(meta_name, archive.read(prefix + meta_name)) or {}
            source = archive.read(prefix + main).decode("utf-8-sig")
        meta = {}
        for key, value in info.items():
            key = str(key).strip("_")
            if key in META_KEYS:
                meta[key] = value
        meta["elyx"] = True
        return meta, source
    with open(path, "rb") as f:
        source = f.read().decode("utf-8-sig")
    meta = _parse_plugin_source(source)
    return meta, source


def _validate_meta(meta):
    plugin_id = meta.get("id")
    if not isinstance(plugin_id, str) or not _ID_PATTERN.match(plugin_id):
        raise ValueError("__id__ is missing or invalid (letters, digits, _ and -, 2-32 chars)")
    if plugin_id in _RESERVED_IDS or plugin_id in sys.builtin_module_names:
        raise ValueError("__id__ %r is reserved" % plugin_id)
    if not isinstance(meta.get("name"), str) or not meta.get("name").strip():
        meta["name"] = plugin_id
    for key in ("version", "author", "description"):
        value = meta.get(key)
        meta[key] = "" if value is None else str(value)
    return meta


# Capability scan (static, informational: shown on the review screen)

_CAPABILITIES = (
    ("network", r"\b(requests|urllib|http\.client|socket|aiohttp|websocket)\b|OkHttp|HttpURLConnection"),
    ("files", r"\bopen\s*\(|\bos\.(remove|unlink|rename|makedirs|listdir)|\bshutil\b|get_files_dir|FileOutputStream"),
    ("process", r"\bsubprocess\b|\bos\.(system|popen|exec\w*|spawn\w*)\b|Runtime\.getRuntime"),
    ("dynamic_code", r"\b(exec|eval|compile|__import__)\s*\(|\bmarshal\b|\bimportlib\b"),
    ("obfuscation", r"(b64decode|b85decode|zlib\.decompress|codecs\.decode)[^\n]{0,80}\b(exec|eval)\b|\b(exec|eval)\s*\([^\n]{0,80}(b64decode|zlib|marshal)"),
    ("send_messages", r"\bsend_(text|message|photo|document|video|audio|request)\b|sendMessage\b"),
    ("requests", r"\badd_hook\s*\(|pre_request_hook|post_request_hook"),
    ("method_hooks", r"\bhook_(method|all_methods|all_constructors)\b|XposedHook|MethodHook|MethodReplacement"),
    ("java", r"\bfind_class\b|\bjclass\b|get_private_field|set_private_field|getDeclared(Field|Method)"),
)


def _scan(source):
    found = []
    for key, pattern in _CAPABILITIES:
        try:
            if re.search(pattern, source):
                found.append(key)
        except re.error:
            pass
    return found


# Records

class Record:
    def __init__(self, path, meta, digest):
        self.path = path
        self.meta = meta
        self.id = meta["id"]
        self.sha256 = digest
        self.elyx = bool(meta.get("elyx"))
        self.module = None
        self.instance = None
        self.error = None
        self.blocked = None

    def info(self):
        has_settings = False
        if self.instance is not None:
            has_settings = type(self.instance).create_settings is not _base().BasePlugin.create_settings
        return {
            "id": self.id,
            "name": self.meta.get("name") or self.id,
            "version": self.meta.get("version") or "",
            "author": self.meta.get("author") or "",
            "description": self.meta.get("description") or "",
            "file": os.path.basename(self.path),
            "elyx": self.elyx,
            "enabled": is_enabled(self.id),
            "loaded": self.instance is not None,
            "error": self.error or "",
            "blocked": self.blocked or "",
            "sha256": self.sha256,
            "verified": _is_verified(self.sha256),
            "trusted": self.sha256 in _trusted_hashes(),
            "has_settings": has_settings,
            "send_hook": self.id in _send_hooks,
            "request_hooks": [h[0] for h in _request_hooks.get(self.id, [])],
            "unsupported": list(getattr(self.instance, "_ox_unsupported", None) or []),
        }


def _base():
    import base_plugin
    return base_plugin


def _notify_hooks():
    names = []
    for hooks in _request_hooks.values():
        for name, substring, _ in hooks:
            names.append(("~" if substring else "=") + name)
    try:
        _OxPlugins.onHooksChanged(len(_send_hooks), json.dumps(sorted(set(names))))
    except Exception as e:
        log("hooks update failed: %s" % e)


def _clear_plugin(plugin_id):
    _send_hooks.pop(plugin_id, None)
    _request_hooks.pop(plugin_id, None)
    for key in [k for k in _setting_callbacks if k[0] == plugin_id]:
        _setting_callbacks.pop(key, None)
    _notify_hooks()


def _blocked_reason(record):
    caps = _scan(_read_meta(record.path)[1])
    if "obfuscation" in caps and not _is_verified(record.sha256):
        return "OBFUSCATED"
    if not _unknown_sources and not _is_verified(record.sha256) \
            and record.sha256 not in _trusted_hashes():
        return "UNKNOWN_SOURCE"
    return None


def _elyx_dir(plugin_id):
    return os.path.join(_plugins_dir, "elyx", plugin_id)


def _instantiate(record, source):
    base = _base()
    module = types.ModuleType(record.id)
    module.__file__ = record.path
    module.__ox_plugin__ = True
    if record.elyx:
        target = _elyx_dir(record.id)
        shutil.rmtree(target, ignore_errors=True)
        os.makedirs(target, exist_ok=True)
        with zipfile.ZipFile(record.path) as archive:
            prefix, main, _ = _elyx_layout(archive)
            for name in archive.namelist():
                if not name.startswith(prefix) or name.endswith("/"):
                    continue
                relative = os.path.normpath(name[len(prefix):])
                if relative.startswith("..") or os.path.isabs(relative):
                    continue
                destination = os.path.join(target, relative)
                os.makedirs(os.path.dirname(destination), exist_ok=True)
                with archive.open(name) as src, open(destination, "wb") as dst:
                    shutil.copyfileobj(src, dst)
        if target not in sys.path:
            sys.path.insert(0, target)
        module.__file__ = os.path.join(target, main)
    sys.modules[record.id] = module
    code = compile(source, module.__file__, "exec")
    exec(code, module.__dict__)
    record.module = module
    plugin_class = None
    for value in list(module.__dict__.values()):
        if (isinstance(value, type) and issubclass(value, base.BasePlugin)
                and value is not base.BasePlugin and value.__module__ == module.__name__):
            plugin_class = value
    if plugin_class is None:
        raise RuntimeError("No BasePlugin subclass found")
    instance = plugin_class()
    instance._ox_attach(record.id)
    for key in ("name", "version", "author", "description", "icon"):
        if key not in instance.__dict__ and not hasattr(type(instance), key):
            setattr(instance, key, record.meta.get(key) or "")
    record.instance = instance


def _activate(record):
    record.error = None
    record.blocked = None
    if _safe_mode:
        return
    try:
        blocked = _blocked_reason(record)
    except Exception as e:
        blocked = "UNREADABLE: %s" % e
    if blocked:
        record.blocked = blocked
        log("plugin %s blocked: %s" % (record.id, blocked))
        return
    try:
        meta, source = _read_meta(record.path)
        _instantiate(record, source)
        record.instance.on_plugin_load()
        log("plugin %s loaded" % record.id)
    except BaseException:
        record.error = traceback.format_exc(limit=8)
        log("plugin %s failed:\n%s" % (record.id, record.error))
        _deactivate(record, call_unload=False)
        _set_enabled_state(record.id, False)


def _deactivate(record, call_unload=True):
    instance = record.instance
    if instance is not None and call_unload:
        try:
            instance.on_plugin_unload()
        except Exception:
            log("plugin %s unload failed:\n%s" % (record.id, traceback.format_exc(limit=6)))
    record.instance = None
    record.module = None
    sys.modules.pop(record.id, None)
    if record.elyx:
        target = _elyx_dir(record.id)
        if target in sys.path:
            sys.path.remove(target)
        for name in [n for n, m in list(sys.modules.items())
                     if getattr(m, "__file__", None) and str(m.__file__).startswith(target + os.sep)]:
            sys.modules.pop(name, None)
    _clear_plugin(record.id)


def _scan_dir():
    found = {}
    for name in sorted(os.listdir(_plugins_dir)):
        path = os.path.join(_plugins_dir, name)
        if not os.path.isfile(path) or not name.lower().endswith((PLUGIN_EXT, ELYX_EXT)):
            continue
        try:
            meta = _validate_meta(_read_meta(path)[0])
            found[meta["id"]] = Record(path, meta, file_sha256(path))
        except Exception as e:
            log("skipping %s: %s" % (name, e))
    return found


# Java API

def init(plugins_dir, safe_mode, unknown_sources):
    global _plugins_dir, _safe_mode, _unknown_sources
    with _lock:
        _plugins_dir = str(plugins_dir)
        os.makedirs(_plugins_dir, exist_ok=True)
        _safe_mode = bool(safe_mode)
        _unknown_sources = bool(unknown_sources)
        import plugin_settings
        plugin_settings.init(_settings_dir())
        log("host ready (Python %s, safe mode %s)" % (sys.version.split()[0], _safe_mode))


def set_options(safe_mode, unknown_sources):
    global _safe_mode, _unknown_sources
    with _lock:
        _safe_mode = bool(safe_mode)
        _unknown_sources = bool(unknown_sources)


def load_all():
    """Loads every enabled plugin; returns the number of loaded ones."""
    with _lock:
        for record in list(_records.values()):
            if record.instance is not None:
                _deactivate(record)
        _records.clear()
        _records.update(_scan_dir())
        for record in _records.values():
            if is_enabled(record.id):
                _activate(record)
        _notify_hooks()
        return sum(1 for r in _records.values() if r.instance is not None)


def unload_all():
    with _lock:
        for record in _records.values():
            if record.instance is not None:
                _deactivate(record)
        _notify_hooks()


def list_plugins():
    with _lock:
        if not _records:
            _records.update(_scan_dir())
        return json.dumps([r.info() for r in sorted(
            _records.values(), key=lambda r: str(r.meta.get("name") or r.id).lower())])


def inspect(path):
    """Metadata, hash, trust and capabilities of a file before installing it."""
    try:
        meta, source = _read_meta(path)
        meta = _validate_meta(meta)
        digest = file_sha256(path)
        existing = _records.get(meta["id"])
        return json.dumps({
            "ok": True,
            "id": meta["id"],
            "name": meta["name"],
            "version": meta.get("version", ""),
            "author": meta.get("author", ""),
            "description": meta.get("description", ""),
            "elyx": bool(meta.get("elyx")),
            "sha256": digest,
            "verified": _is_verified(digest),
            "trusted": digest in _trusted_hashes(),
            "capabilities": _scan(source),
            "update_from": existing.meta.get("version", "") if existing else None,
        })
    except Exception as e:
        return json.dumps({"ok": False, "error": "%s: %s" % (type(e).__name__, e)})


def install(path, trust):
    """Copies a reviewed file into the plugins folder and enables it. Returns info JSON."""
    with _lock:
        meta = _validate_meta(_read_meta(path)[0])
        digest = file_sha256(path)
        if trust:
            _add_trusted(digest)
        plugin_id = meta["id"]
        old = _records.pop(plugin_id, None)
        if old is not None:
            if old.instance is not None:
                _deactivate(old)
            if os.path.abspath(old.path) != os.path.abspath(path):
                try:
                    os.remove(old.path)
                except OSError:
                    pass
        ext = ELYX_EXT if meta.get("elyx") else PLUGIN_EXT
        target = os.path.join(_plugins_dir, plugin_id + ext)
        if os.path.abspath(path) != os.path.abspath(target):
            shutil.copyfile(path, target)
        record = Record(target, meta, digest)
        _records[plugin_id] = record
        _set_enabled_state(plugin_id, True)
        _activate(record)
        _notify_hooks()
        return json.dumps(record.info())


def set_enabled(plugin_id, enabled):
    with _lock:
        record = _records.get(plugin_id)
        if record is None:
            return json.dumps({"error": "not installed"})
        _set_enabled_state(plugin_id, enabled)
        if enabled and record.instance is None:
            _activate(record)
        elif not enabled and record.instance is not None:
            _deactivate(record)
        _notify_hooks()
        return json.dumps(record.info())


def trust(plugin_id):
    with _lock:
        record = _records.get(plugin_id)
        if record is not None:
            _add_trusted(record.sha256)


def delete(plugin_id):
    with _lock:
        record = _records.pop(plugin_id, None)
        if record is None:
            return False
        if record.instance is not None:
            _deactivate(record)
        try:
            os.remove(record.path)
        except OSError:
            pass
        shutil.rmtree(_elyx_dir(plugin_id), ignore_errors=True)
        try:
            os.remove(os.path.join(_settings_dir(), plugin_id + ".json"))
        except OSError:
            pass
        _state_data().pop(plugin_id, None)
        _save_state()
        _notify_hooks()
        return True


def plugin_path(plugin_id):
    record = _records.get(plugin_id)
    return record.path if record else None


def plugin_error(plugin_id):
    record = _records.get(plugin_id)
    return (record.error or record.blocked or "") if record else ""


# Hooks (called with real Java objects)

def _call(record, name, *args):
    method = getattr(record.instance, name, None)
    if method is None:
        return None
    try:
        return method(*args)
    except Exception:
        log("plugin %s crashed in %s:\n%s" % (record.id, name, traceback.format_exc(limit=8)))
        return None


def send_hook(account, params):
    """on_send_message_hook of every registered plugin, by priority. -> default|modify|cancel"""
    base = _base()
    modified = False
    for plugin_id, _ in sorted(_send_hooks.items(), key=lambda item: -item[1]):
        record = _records.get(plugin_id)
        if record is None or record.instance is None:
            continue
        result = _call(record, "on_send_message_hook", account, params)
        if result is None:
            continue
        strategy = getattr(result, "strategy", base.HookStrategy.DEFAULT)
        new_params = getattr(result, "params", None)
        if new_params is not None and new_params is not params:
            for field in ("message", "caption", "entities", "peer"):
                if hasattr(new_params, field):
                    try:
                        setattr(params, field, getattr(new_params, field))
                    except Exception:
                        pass
        if strategy == base.HookStrategy.CANCEL:
            return "cancel"
        if strategy in (base.HookStrategy.MODIFY, base.HookStrategy.MODIFY_FINAL):
            modified = True
            if strategy == base.HookStrategy.MODIFY_FINAL:
                break
    return "modify" if modified else "default"


def _request_plugins(name):
    matches = []
    for plugin_id, hooks in _request_hooks.items():
        for hook_name, substring, priority in hooks:
            if hook_name == name or (substring and hook_name in name):
                matches.append((priority, plugin_id))
                break
    matches.sort(key=lambda item: -item[0])
    return [plugin_id for _, plugin_id in matches]


def pre_request(account, name, request):
    """-> (strategy, request): strategy default|modify|cancel."""
    base = _base()
    current = request
    strategy_out = "default"
    for plugin_id in _request_plugins(name):
        record = _records.get(plugin_id)
        if record is None or record.instance is None:
            continue
        result = _call(record, "pre_request_hook", name, account, current)
        if result is None:
            continue
        strategy = getattr(result, "strategy", base.HookStrategy.DEFAULT)
        if strategy == base.HookStrategy.CANCEL:
            return ["cancel", None]
        if strategy in (base.HookStrategy.MODIFY, base.HookStrategy.MODIFY_FINAL):
            if getattr(result, "request", None) is not None:
                current = result.request
            strategy_out = "modify"
            if strategy == base.HookStrategy.MODIFY_FINAL:
                break
    return [strategy_out, current]


def post_request(account, name, response, error):
    """-> replacement response, or None to keep the original one."""
    base = _base()
    current = response
    changed = False
    for plugin_id in _request_plugins(name):
        record = _records.get(plugin_id)
        if record is None or record.instance is None:
            continue
        result = _call(record, "post_request_hook", name, account, current, error)
        if result is None:
            continue
        strategy = getattr(result, "strategy", base.HookStrategy.DEFAULT)
        if strategy in (base.HookStrategy.MODIFY, base.HookStrategy.MODIFY_FINAL):
            if getattr(result, "response", None) is not None:
                current = result.response
                changed = True
            if strategy == base.HookStrategy.MODIFY_FINAL:
                break
    return current if changed else None


def app_event(event):
    for record in list(_records.values()):
        if record.instance is not None:
            _call(record, "on_app_event", event)


# Registration (called from base_plugin)

def add_send_hook(plugin_id, priority=0):
    _send_hooks[plugin_id] = int(priority or 0)
    _notify_hooks()


def remove_send_hook(plugin_id):
    _send_hooks.pop(plugin_id, None)
    _notify_hooks()


def add_request_hook(plugin_id, name, match_substring=False, priority=0):
    hooks = _request_hooks.setdefault(plugin_id, [])
    hooks[:] = [h for h in hooks if h[0] != name]
    hooks.append((str(name), bool(match_substring), int(priority or 0)))
    _notify_hooks()


def remove_request_hook(plugin_id, name):
    hooks = _request_hooks.get(plugin_id)
    if hooks:
        hooks[:] = [h for h in hooks if h[0] != name]
        _notify_hooks()


# Plugin settings screen

def _item_type(item):
    return type(item).__name__.lower()


def settings_items(plugin_id):
    """create_settings() as JSON for OxPluginSettingsActivity."""
    import plugin_settings
    record = _records.get(plugin_id)
    if record is None or record.instance is None:
        return "[]"
    for key in [k for k in _setting_callbacks if k[0] == plugin_id]:
        _setting_callbacks.pop(key, None)
    try:
        items = record.instance.create_settings() or []
    except Exception:
        log("plugin %s crashed in create_settings:\n%s" % (plugin_id, traceback.format_exc(limit=6)))
        return json.dumps([{"type": "text", "text": "create_settings() failed", "red": True}])
    result = []
    for index, item in enumerate(items):
        kind = _item_type(item)
        entry = {"index": index, "type": kind,
                 "text": str(getattr(item, "text", "") or ""),
                 "subtext": str(getattr(item, "subtext", "") or "")}
        key = getattr(item, "key", None)
        if kind == "switch":
            entry["value"] = bool(plugin_settings.get_setting(plugin_id, key, bool(item.default)))
        elif kind == "selector":
            entry["items"] = [str(x) for x in (getattr(item, "items", None) or [])]
            entry["value"] = int(plugin_settings.get_setting(plugin_id, key, int(item.default or 0)) or 0)
        elif kind in ("input", "edittext"):
            value = plugin_settings.get_setting(plugin_id, key, item.default or "")
            entry["value"] = "" if value is None else str(value)
            entry["hint"] = str(getattr(item, "hint", "") or "")
            entry["multiline"] = bool(getattr(item, "multiline", False))
            if kind == "edittext" and not entry["text"]:
                entry["text"] = entry["hint"] or str(key)
        elif kind == "text":
            entry["red"] = bool(getattr(item, "red", False))
            entry["accent"] = bool(getattr(item, "accent", False))
        elif kind not in ("header", "divider"):
            entry["type"] = "unsupported"
        _setting_callbacks[(plugin_id, index)] = item
        result.append(entry)
    return json.dumps(result)


def setting_changed(plugin_id, index, value_json):
    import plugin_settings
    item = _setting_callbacks.get((plugin_id, int(index)))
    if item is None:
        return
    value = json.loads(value_json)
    key = getattr(item, "key", None)
    if key:
        plugin_settings.set_setting(plugin_id, key, value)
    callback = getattr(item, "on_change", None)
    if callable(callback):
        try:
            callback(value)
        except Exception:
            log("plugin %s on_change failed:\n%s" % (plugin_id, traceback.format_exc(limit=6)))


def setting_click(plugin_id, index):
    item = _setting_callbacks.get((plugin_id, int(index)))
    callback = getattr(item, "on_click", None) if item is not None else None
    if callable(callback):
        try:
            try:
                callback(None)
            except TypeError:
                callback()
        except Exception:
            log("plugin %s on_click failed:\n%s" % (plugin_id, traceback.format_exc(limit=6)))
