"""Simple in-app floating windows for PyDroid Mini.

Example:
    import android_window as win
    w = win.Window("Demo", width=300, height=220)
    w.label("Hello!", id="message")
    w.entry("Your name", id="name")
    w.button("Greet", lambda: w.set_text("message", "Hi " + w.get_text("name")))
"""
from com.pydroid.mini import WindowBridge

class Window:
    def __init__(self, title="Python window", width=300, height=240, x=24, y=90):
        self._id = int(WindowBridge.createWindow(str(title), int(width), int(height), int(x), int(y)))
        self._counter = 0
        if self._id < 0:
            raise RuntimeError("Window host is not ready")

    def _key(self, key):
        if key is None:
            self._counter += 1
            return "item_" + str(self._counter)
        return str(key)

    def label(self, text, id=None):
        key = self._key(id)
        WindowBridge.addLabel(self._id, key, str(text))
        return key

    def button(self, text, on_click=None, id=None):
        key = self._key(id)
        WindowBridge.addButton(self._id, key, str(text), on_click)
        return key

    def entry(self, hint="", text="", id=None):
        key = self._key(id)
        WindowBridge.addEntry(self._id, key, str(hint), str(text))
        return key

    def set_text(self, id, text):
        WindowBridge.setText(self._id, str(id), str(text))

    def get_text(self, id):
        return str(WindowBridge.getText(self._id, str(id)))

    def set_title(self, title):
        WindowBridge.setTitle(self._id, str(title))

    def geometry(self, width, height):
        WindowBridge.resizeWindow(self._id, int(width), int(height))

    def close(self):
        WindowBridge.closeWindow(self._id)

def toast(message):
    WindowBridge.toast(str(message))

def alert(title, message):
    WindowBridge.alert(str(title), str(message))
