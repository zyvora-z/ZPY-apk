"""ZPY CPython runtime, project workspace and safe pure-Python wheel installer."""
import contextlib, io, json, os, re, shlex, sys, traceback, urllib.request, zipfile, time
from pathlib import Path, PurePosixPath

_BASE = Path.home() / "zpy"
_PROJECTS = _BASE / "projects"
_SITE = _BASE / "site-packages"
_CWD = _PROJECTS
_HISTORY = []

def initialize(files_dir):
    global _BASE, _PROJECTS, _SITE, _CWD
    _BASE = Path(files_dir) / "zpy"
    _PROJECTS = _BASE / "projects"
    _SITE = _BASE / "site-packages"
    _PROJECTS.mkdir(parents=True, exist_ok=True)
    _SITE.mkdir(parents=True, exist_ok=True)
    _CWD = _PROJECTS
    if str(_SITE) not in sys.path:
        sys.path.insert(0, str(_SITE))
    return get_runtime_info()

def _safe_path(value):
    p = Path(value)
    if not p.is_absolute(): p = _CWD / p
    p = p.resolve()
    roots = (_PROJECTS.resolve(), _SITE.resolve())
    if not any(p == root or root in p.parents for root in roots):
        raise ValueError("Access outside ZPY workspace is blocked.")
    return p

def list_files():
    items = []
    for p in sorted(_PROJECTS.rglob("*")):
        if len(items) >= 500: break
        try:
            items.append({"name": str(p.relative_to(_PROJECTS)), "directory": p.is_dir(),
                          "size": p.stat().st_size if p.is_file() else 0})
        except OSError: pass
    return json.dumps(items, ensure_ascii=False)

def read_file(path):
    p = _safe_path(path)
    if not p.is_file(): raise FileNotFoundError(str(p))
    if p.stat().st_size > 2000000: raise ValueError("File exceeds 2 MB editor limit.")
    return p.read_text(encoding="utf-8")

def write_file(path, content):
    p = _safe_path(path)
    if p.suffix.lower() not in (".py", ".txt", ".md", ".json", ".toml", ".yaml", ".yml", ".csv", ".html", ".css", ".js"):
        raise ValueError("Unsupported text file extension.")
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(content, encoding="utf-8")
    return str(p.relative_to(_PROJECTS))

def create_file(path):
    p = _safe_path(path)
    if p.exists(): raise FileExistsError(str(p))
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text("# New Python file\n", encoding="utf-8")
    return str(p.relative_to(_PROJECTS))

def _open_url(url, timeout=25):
    last_error = None
    for attempt in range(3):
        try:
            req = urllib.request.Request(url, headers={
                "User-Agent": "ZPY-Android/1.0",
                "Accept": "application/json, application/octet-stream"
            })
            return urllib.request.urlopen(req, timeout=timeout)
        except Exception as exc:
            last_error = exc
            if attempt < 2:
                time.sleep(1.0 + attempt)
    raise RuntimeError("Network request failed after 3 attempts: " + str(last_error))

def _pypi_json(name):
    with _open_url("https://pypi.org/pypi/" + name + "/json", timeout=20) as r:
        return json.loads(r.read().decode("utf-8"))

def _safe_extract_wheel(payload, destination):
    import io
    with zipfile.ZipFile(io.BytesIO(payload)) as archive:
        for member in archive.infolist():
            name = PurePosixPath(member.filename)
            if name.is_absolute() or ".." in name.parts:
                raise ValueError("Unsafe path in downloaded wheel.")
            target = (destination / str(name)).resolve()
            if destination.resolve() not in target.parents and target != destination.resolve():
                raise ValueError("Unsafe path in downloaded wheel.")
        archive.extractall(destination)

def _install_one(requirement, seen):
    raw = requirement.strip()
    if ";" in raw: raw = raw.split(";", 1)[0].strip()
    match = re.match(r"^([A-Za-z0-9_.-]+)", raw)
    if not match: return "Skipped unsupported requirement: " + requirement
    name = match.group(1)
    normalized = re.sub(r"[-_.]+", "-", name).lower()
    if normalized in seen: return "Already processed " + name
    seen.add(normalized)
    package_data = _pypi_json(name)
    info = package_data["info"]
    wheels = [x for x in package_data["urls"] if x["filename"].endswith("none-any.whl")]
    if not wheels:
        raise RuntimeError(name + ": no universal pure-Python wheel. Native wheels/C extensions are not supported.")
    wheels.sort(key=lambda x: x.get("upload_time_iso_8601", ""), reverse=True)
    with _open_url(wheels[0]["url"], timeout=35) as response:
        payload = response.read()
    staging = _SITE / (".staging-" + normalized)
    if staging.exists():
        import shutil
        shutil.rmtree(staging)
    staging.mkdir(parents=True)
    try:
        _safe_extract_wheel(payload, staging)
        for child in list(staging.iterdir()):
            target = _SITE / child.name
            if target.exists():
                import shutil
                if target.is_dir(): shutil.rmtree(target)
                else: target.unlink()
            child.rename(target)
    finally:
        if staging.exists():
            import shutil
            shutil.rmtree(staging, ignore_errors=True)
    result = ["Installed " + info["name"] + " " + info["version"]]
    for dep in info.get("requires_dist") or []:
        dep = dep.split(";", 1)[0].strip()
        if dep:
            try: result.append(_install_one(dep, seen))
            except Exception as e: result.append("Dependency not installed: " + dep + " (" + str(e) + ")")
    return "\n".join(result)

def pip_command(args):
    if not args or args[0] in ("-h", "--help", "help"):
        return "pip install PACKAGE | pip uninstall PACKAGE | pip list | pip show PACKAGE\nOnly universal pure-Python wheels are supported."
    action = args[0]
    if action == "install":
        names = [x for x in args[1:] if not x.startswith("-")]
        if not names: return "Usage: pip install PACKAGE"
        return "\n".join(_install_one(n, set()) for n in names)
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
        names = [re.sub(r"[-_.]+", "-", x).lower() for x in args[1:] if not x.startswith("-")]
        removed = []
        for p in list(_SITE.iterdir()):
            normalized = re.sub(r"[-_.]+", "-", p.name).lower()
            if any(normalized.startswith(n) for n in names):
                import shutil
                if p.is_dir(): shutil.rmtree(p)
                else: p.unlink()
                removed.append(p.name)
        return "Removed:\n" + "\n".join(removed) if removed else "Package not found."
    if action == "show" and len(args) > 1:
        d = _pypi_json(args[1])["info"]
        return "\n".join(str(k) + ": " + str(d.get(k)) for k in ("name", "version", "summary", "home_page", "license"))
    return "Unsupported pip command. Run: pip --help"

def run_code(source, filename="<zpy-editor>"):
    stream = io.StringIO()
    scope = {"__name__": "__main__", "__file__": filename}
    old_cwd = os.getcwd()
    try:
        os.chdir(str(_CWD))
        with contextlib.redirect_stdout(stream), contextlib.redirect_stderr(stream):
            exec(compile(source, filename, "exec"), scope, scope)
    except Exception: traceback.print_exc(file=stream)
    finally: os.chdir(old_cwd)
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
            return "Commands: python FILE | python -c CODE | pip install/uninstall/list/show | ls | pwd | cd DIR | cat FILE | mkdir DIR | touch FILE | echo TEXT | clear"
        if cmd in ("clear", "cls"): return "\x1b[2J\x1b[H"
        if cmd in ("python", "python3"):
            if not a or a[0] in ("--version", "-V"): return sys.version
            if a[0] == "-c" and len(a) > 1: return run_code(a[1], "<terminal>")
            p = _safe_path(a[0])
            return run_code(p.read_text(encoding="utf-8"), str(p)) if p.is_file() else "File not found: " + str(p)
        if cmd == "pip": return pip_command(a)
        if cmd == "pwd": return str(_CWD)
        if cmd == "ls": return "\n".join(("d " if p.is_dir() else "f ") + p.name for p in sorted(_CWD.iterdir())) or "(empty)"
        if cmd == "cd":
            target = _safe_path(a[0] if a else str(_PROJECTS))
            if target.is_dir(): _CWD = target; return str(_CWD)
            return "Directory not found."
        if cmd == "cat" and a: return read_file(a[0])
        if cmd == "mkdir" and a: _safe_path(a[0]).mkdir(parents=True, exist_ok=True); return "Directory created."
        if cmd == "touch" and a: return create_file(a[0])
        if cmd == "echo": return " ".join(a)
        return "Command not found: " + cmd + ". Type help."
    except Exception as e: return "ERROR: " + str(e)

def get_runtime_info():
    return {"version": sys.version, "site_packages": str(_SITE),
            "working_directory": str(_CWD), "packages": len(list(_SITE.glob("*.dist-info")))}
