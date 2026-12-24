"""ZPY runtime: isolated Python workspace and a pure-Python PyPI wheel installer."""
import contextlib, io, json, os, re, shlex, sys, traceback, urllib.request, zipfile
from pathlib import Path

_ROOT = Path(os.environ.get("HOME", "/"))
_SITE = Path(os.environ.get("ZPY_SITE", str(_ROOT / "site-packages")))
_SITE.mkdir(parents=True, exist_ok=True)
if str(_SITE) not in sys.path:
    sys.path.insert(0, str(_SITE))
_CWD = Path(os.environ.get("ZPY_WORK", str(_ROOT / "projects")))
_CWD.mkdir(parents=True, exist_ok=True)
_HISTORY = []

def _pypi_json(name):
    req = urllib.request.Request("https://pypi.org/pypi/" + name + "/json",
                                headers={"User-Agent": "ZPY-Android/1.0"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.loads(r.read().decode("utf-8"))

def _install_one(name, seen):
    name = re.split(r"[<=>!~\[]", name.strip(), 1)[0].strip()
    if not name or name.lower() in seen:
        return "Skipping " + name
    seen.add(name.lower())
    data = _pypi_json(name)
    info = data["info"]
    files = data["urls"]
    wheels = [x for x in files if x["filename"].endswith(".whl")]
    # Pure Python wheels are portable across Android ABIs.
    wheels = [x for x in wheels if x["filename"].endswith("none-any.whl")]
    if not wheels:
        raise RuntimeError(name + ": no universal pure-Python wheel found. Native/OS-specific wheels are not supported by this installer.")
    wheel = sorted(wheels, key=lambda x: x.get("upload_time_iso_8601", ""), reverse=True)[0]
    req = urllib.request.Request(wheel["url"], headers={"User-Agent": "ZPY-Android/1.0"})
    with urllib.request.urlopen(req, timeout=60) as response:
        payload = response.read()
    import tempfile
    temp = _SITE / (".install-" + name.replace("/", "_"))
    temp.mkdir(parents=True, exist_ok=True)
    import io as _io
    with zipfile.ZipFile(_io.BytesIO(payload)) as z:
        z.extractall(temp)
    for child in list(temp.iterdir()):
        target = _SITE / child.name
        if target.exists():
            import shutil
            if target.is_dir(): shutil.rmtree(target)
            else: target.unlink()
        child.rename(target)
    temp.rmdir()
    result = ["Installed " + info["name"] + " " + info["version"]]
    for dep in info.get("requires_dist") or []:
        dep = dep.split(";", 1)[0].strip()
        if dep and not dep.startswith(("extra", "python")):
            try: result.append(_install_one(dep, seen))
            except Exception as e: result.append("Dependency skipped: " + dep + " (" + str(e) + ")")
    return "\n".join(result)

def pip_command(args):
    if not args or args[0] in ("-h", "--help", "help"):
        return "pip install PACKAGE | pip uninstall PACKAGE | pip list | pip show PACKAGE\nRuntime installer supports universal pure-Python wheels from PyPI."
    action = args[0]
    if action == "install":
        names = [x for x in args[1:] if not x.startswith("-")]
        if not names: return "Usage: pip install PACKAGE"
        results = []
        for name in names:
            try: results.append(_install_one(name, set()))
            except Exception as e: results.append("ERROR: " + str(e))
        return "\n".join(results)
    if action == "list":
        found = []
        for p in _SITE.glob("*.dist-info"):
            try:
                meta = (p / "METADATA").read_text(errors="replace")
                n = re.search(r"(?m)^Name: (.+)$", meta)
                v = re.search(r"(?m)^Version: (.+)$", meta)
                if n: found.append((n.group(1), v.group(1) if v else "?"))
            except Exception: pass
        return "Package\tVersion\n" + "\n".join(n + "\t" + v for n, v in sorted(found)) if found else "No packages installed."
    if action == "uninstall":
        names = [x.lower().replace("-", "_") for x in args[1:] if not x.startswith("-")]
        removed = []
        for p in list(_SITE.iterdir()):
            if any(p.name.lower().replace("-", "_").startswith(n) for n in names):
                import shutil
                if p.is_dir(): shutil.rmtree(p)
                else: p.unlink()
                removed.append(p.name)
        return "Removed:\n" + "\n".join(removed) if removed else "Package not found."
    if action == "show" and len(args) > 1:
        try:
            d = _pypi_json(args[1])["info"]
            return "\n".join(f"{k}: {d.get(k)}" for k in ("name","version","summary","home_page","license"))
        except Exception as e: return "ERROR: " + str(e)
    return "Unsupported pip command. Run: pip --help"

def run_code(source):
    stream = io.StringIO()
    scope = {"__name__": "__main__", "__file__": "<zpy-editor>"}
    try:
        with contextlib.redirect_stdout(stream), contextlib.redirect_stderr(stream):
            exec(compile(source, "<zpy-editor>", "exec"), scope, scope)
    except Exception:
        traceback.print_exc(file=stream)
    result = stream.getvalue()
    return result if result else "Process finished with exit code 0."

def run_command(command):
    global _CWD
    command = command.strip()
    if not command: return ""
    _HISTORY.append(command)
    try: args = shlex.split(command)
    except ValueError as e: return "SyntaxError: " + str(e)
    if not args: return ""
    cmd, a = args[0], args[1:]
    try:
        if cmd in ("help", "?"):
            return "ZPY terminal commands:\npython --version | python FILE | pip install/uninstall/list/show | ls | pwd | cd DIR | cat FILE | mkdir DIR | touch FILE | echo TEXT | clear"
        if cmd in ("clear", "cls"): return "\x1b[2J\x1b[H"
        if cmd in ("python", "python3"):
            if not a or a[0] in ("--version", "-V"): return sys.version
            if a[0] == "-c" and len(a)>1: return run_code(a[1])
            p = (_CWD / a[0]).resolve()
            if p.is_file(): return run_code(p.read_text())
            return "File not found: " + str(p)
        if cmd == "pip": return pip_command(a)
        if cmd == "pwd": return str(_CWD)
        if cmd == "ls":
            return "\n".join(("d " if p.is_dir() else "f ") + p.name for p in sorted(_CWD.iterdir())) or "(empty)"
        if cmd == "cd":
            target = (_CWD / (a[0] if a else str(Path.home()))).resolve()
            if target.is_dir(): _CWD = target; return str(_CWD)
            return "Directory not found."
        if cmd == "cat" and a: return (_CWD / a[0]).read_text()
        if cmd == "mkdir" and a: (_CWD / a[0]).mkdir(parents=True, exist_ok=True); return "Directory created."
        if cmd == "touch" and a: (_CWD / a[0]).touch(exist_ok=True); return "File created."
        if cmd == "echo": return " ".join(a)
        return "Command not found: " + cmd + ". Type help."
    except Exception as e:
        return "ERROR: " + str(e)

def get_runtime_info():
    return {"version": sys.version, "executable": sys.executable, "site_packages": str(_SITE), "working_directory": str(_CWD)}
