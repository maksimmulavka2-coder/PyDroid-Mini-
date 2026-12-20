import importlib.util
import importlib.metadata

def check_imports(*names):
    if len(names) == 1 and isinstance(names[0], (list, tuple)):
        names = names[0]
    rows = []
    for name in names:
        name = str(name).strip()
        if not name:
            continue
        try:
            found = importlib.util.find_spec(name) is not None
        except (ImportError, ValueError, AttributeError):
            found = False
        rows.append(("OK  " if found else "MISS ") + name)
    return "\\n".join(rows) if rows else "Передай имя модуля: pip check requests"

def list_installed():
    try:
        items = sorted({(d.metadata.get("Name") or d.name) + " " + d.version for d in importlib.metadata.distributions()}, key=str.lower)
        return "\\n".join(items) if items else "Метаданные пакетов не найдены. Используй команду imports для проверки модулей."
    except Exception as exc:
        return "Не удалось прочитать метаданные: " + str(exc)
