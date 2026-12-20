import io
import sys
import traceback

class StopRequested(Exception):
    pass

def run_script(source, cancel_flag):
    output = io.StringIO()
    old_stdout, old_stderr, old_trace = sys.stdout, sys.stderr, sys.gettrace()
    checks = 0

    def trace(frame, event, arg):
        nonlocal checks
        # Crossing from Python into the Android AtomicBoolean is relatively
        # expensive. Check periodically instead of on every traced event.
        if event == 'line':
            checks += 1
            if checks >= 128:
                checks = 0
                if cancel_flag.get():
                    raise StopRequested('Выполнение остановлено пользовователем')
        return trace

    namespace = {'__name__': '__main__', '__file__': '<editor>'}
    try:
        sys.stdout = output
        sys.stderr = output
        if cancel_flag.get():
            raise StopRequested('Выполнение остановлено пользователем')
        sys.settrace(trace)
        exec(compile(source, '<editor>', 'exec'), namespace, namespace)
        status = 'Выполнение завершено.'
    except StopRequested as exc:
        status = str(exc)
    except BaseException:
        traceback.print_exc(file=output)
        status = 'Скрипт завершился с ошибкой.'
    finally:
        sys.settrace(old_trace)
        sys.stdout, sys.stderr = old_stdout, old_stderr
    text = output.getvalue()
    return (text + ('\\n' if text else '') + status).strip()
