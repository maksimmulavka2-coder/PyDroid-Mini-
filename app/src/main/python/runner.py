import io
import sys
import traceback

class StopRequested(Exception):
    pass

def run_script(source, cancel_flag):
    output = io.StringIO()
    old_stdout, old_stderr, old_trace = sys.stdout, sys.stderr, sys.gettrace()
    def trace(frame, event, arg):
        if cancel_flag.get():
            raise StopRequested('Выполнение остановлено пользователем')
        return trace
    namespace = {'__name__': '__main__', '__file__': '<editor>'}
    try:
        sys.stdout = output
        sys.stderr = output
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
    return (text + ('\n' if text else '') + status).strip()
