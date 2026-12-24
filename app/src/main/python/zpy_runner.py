import contextlib
import io
import sys
import traceback

def run_code(source):
    stream = io.StringIO()
    scope = {"__name__": "__main__"}
    try:
        with contextlib.redirect_stdout(stream), contextlib.redirect_stderr(stream):
            exec(compile(source, "<zpy-editor>", "exec"), scope, scope)
    except Exception:
        traceback.print_exc(file=stream)
    result = stream.getvalue()
    return result if result else "Program finished with no output."

def run_command(command):
    parts = command.strip().split()
    if not parts:
        return ""
    if parts[0] in ("clear", "cls"):
        return "Terminal output cleared (use Clear button)."
    if parts[0] in ("python", "python3") and len(parts) >= 2 and parts[1] == "--version":
        return sys.version
    if parts[0] == "pip" or (len(parts) >= 3 and parts[0] in ("python", "python3") and parts[1:3] == ["-m", "pip"]):
        return ("pip is bundled for build-time dependencies in this preview. "
                "Runtime package installation is not enabled yet; it requires a writable package environment.")
    if parts[0] in ("help", "?"):
        return "Commands: python --version, pip install PACKAGE (runtime install coming in next build), clear, help"
    return "Unknown command. Type help."
