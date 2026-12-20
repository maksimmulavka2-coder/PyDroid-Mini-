import os
import sys
import io
import time
import traceback
import threading

class StopRequested(Exception):
    pass

class OutputBuffer:
    def __init__(self):
        self.parts = []
        self.lock = threading.RLock()
    def write(self, value):
        if value:
            with self.lock:
                self.parts.append(str(value))
        return len(value)
    def flush(self):
        pass
    def getvalue(self):
        with self.lock:
            return "".join(self.parts)

def run_script(source, cancel_flag, log_path=None, timeout_seconds=120):
    output = OutputBuffer()
    old_stdout, old_stderr, old_trace = sys.stdout, sys.stderr, sys.gettrace()
    started = time.monotonic()
    deadline = started + max(1, int(timeout_seconds))
    checks = 0
    error_text = ""
    final_status = "SUCCESS"
    def trace(frame, event, arg):
        nonlocal checks
        if event == "line":
            checks += 1
            if checks >= 128:
                checks = 0
                if cancel_flag.get():
                    raise StopRequested("Выполнение остановлено пользователем")
                if time.monotonic() >= deadline:
                    raise StopRequested("Превышено время выполнения (таймаут)")
        return trace
    namespace = {"__name__": "__main__", "__file__": "<editor>"}
    try:
        sys.stdout = output
        sys.stderr = output
        if cancel_flag.get():
            raise StopRequested("Выполнение остановлено пользователем")
        sys.settrace(trace)
        exec(compile(source, "<editor>", "exec"), namespace, namespace)
    except StopRequested as exc:
        final_status = "STOPPED"
        output.write("\\n" + str(exc) + "\\n")
    except BaseException:
        final_status = "ERROR"
        error_text = traceback.format_exc()
        output.write("\\n" + error_text)
    finally:
        sys.settrace(old_trace)
        sys.stdout, sys.stderr = old_stdout, old_stderr
    elapsed = time.monotonic() - started
    text = output.getvalue()
    summary = "\\n[PROCESS " + final_status + " | " + format(elapsed, ".2f") + " s]"
    if log_path:
        try:
            with open(log_path, "w", encoding="utf-8") as log:
                log.write(text)
                log.write(summary + "\\n")
        except Exception:
            pass
    return text + summary
