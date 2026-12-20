"""Tkinter compatibility layer for PyDroid Mini.

This is a lightweight Android-native subset, not the desktop Tcl/Tk runtime.
Supported: Tk/Toplevel, Frame, Label, Button, Entry, StringVar, basic pack/grid/place,
config/configure, cget, destroy, title, geometry, after, mainloop, and messagebox.
"""
import threading
import time
import json
from android_window import Window, alert

class TclError(Exception):
    pass

class Event:
    def __init__(self, widget=None, x=0, y=0):
        self.widget, self.x, self.y = widget, x, y

class Variable:
    def __init__(self, master=None, value=None, name=None):
        self._value = value
        self._traces = []
    def get(self):
        return self._value
    def set(self, value):
        self._value = value
        for mode, callback in list(self._traces):
            try: callback("var", "", mode)
            except TypeError: callback()
    def trace_add(self, mode, callback):
        self._traces.append((mode, callback))
        return str(len(self._traces))
    def trace(self, mode, callback):
        return self.trace_add(mode, callback)

class StringVar(Variable):
    def __init__(self, master=None, value="", name=None):
        super().__init__(master, str(value), name)

class IntVar(Variable):
    def __init__(self, master=None, value=0, name=None):
        super().__init__(master, int(value), name)

class BooleanVar(Variable):
    def __init__(self, master=None, value=False, name=None):
        super().__init__(master, bool(value), name)

class DoubleVar(Variable):
    def __init__(self, master=None, value=0.0, name=None):
        super().__init__(master, float(value), name)

class Tk:
    def __init__(self, screenName=None, baseName=None, className="Tk", useTk=True, sync=False, use=None):
        self._window = Window("Tkinter", 340, 480)
        self._children = []
        self._closed = threading.Event()
        self._destroyed = False
        self._title = "Tkinter"
        self._width, self._height = 340, 480
        self._bindings = {}
    def title(self, value=None):
        if value is None: return self._title
        self._title = str(value); self._window.set_title(self._title)
    def geometry(self, value=None):
        if value is None:
            return f"{self._width}x{self._height}"
        import re
        match = re.match(r"^\s*(\d+)x(\d+)", str(value))
        if match:
            self._width = max(220, int(match.group(1)))
            self._height = max(180, int(match.group(2)))
            self._window.geometry(self._width, self._height)
        return f"{self._width}x{self._height}"
    def resizable(self, width=True, height=True): pass
    def configure(self, **kwargs): pass
    config = configure
    def protocol(self, name, func):
        if name == "WM_DELETE_WINDOW": self._close_callback = func
    def bind(self, sequence, func, add=None):
        self._bindings[sequence] = func
    def after(self, ms, func=None, *args):
        if func is None: return None
        timer = threading.Timer(max(0, int(ms))/1000.0, lambda: func(*args))
        timer.daemon = True
        timer.start()
        return timer
    def after_cancel(self, identifier):
        try: identifier.cancel()
        except Exception: pass
    def mainloop(self, n=0):
        while not self._closed.wait(0.1):
            if self._destroyed: break
    def quit(self):
        self._closed.set()
    def destroy(self):
        if not self._destroyed:
            self._destroyed = True
            self._window.close()
            self._closed.set()
    def update(self): time.sleep(0.01)
    def update_idletasks(self): pass
    def withdraw(self): pass
    def deiconify(self): pass
    def lift(self): pass
    def focus_force(self): pass
    def winfo_exists(self): return not self._destroyed
    def winfo_width(self): return self._width
    def winfo_height(self): return self._height
    def winfo_children(self): return list(self._children)
    def register(self, func): return func
    def eval(self, script): raise TclError("Tcl interpreter is not available on Android")

class Toplevel(Tk):
    def __init__(self, master=None, **kwargs):
        super().__init__()
        self._master = master
        self._window.set_title("Toplevel")

class Widget:
    _kind = "label"
    def __init__(self, master=None, **kwargs):
        self.master = master
        self._root = master if isinstance(master, Tk) else getattr(master, "_root", None)
        if self._root is None: raise TclError("Widget requires a Tk root")
        self._id = "w" + str(len(self._root._children) + 1)
        self._options = {}
        self._visible = False
        self._value = ""
        self._command = kwargs.pop("command", None)
        self._variable = kwargs.pop("textvariable", None)
        for k,v in kwargs.items(): self._options[k] = v
        self._root._children.append(self)
        self._create()
    def _text(self):
        if self._variable is not None:
            try: return str(self._variable.get())
            except Exception: pass
        return str(self._options.get("text", self._options.get("label", "")))
    def _create(self):
        if self._kind == "button":
            self._root._window.button(self._text() or "Button", self._invoke, self._id)
        elif self._kind == "entry":
            self._root._window.entry(str(self._options.get("placeholder", self._options.get("hint", ""))), self._text(), self._id)
        else:
            self._root._window.label(self._text(), self._id)
        self._visible = True
    def _invoke(self):
        if self._command:
            try: self._command()
            except Exception as e: alert("Python callback error", str(e))
    def pack(self, **kwargs): return self
    def pack_configure(self, **kwargs): return self.pack(**kwargs)
    def grid(self, **kwargs): return self
    def grid_configure(self, **kwargs): return self.grid(**kwargs)
    def place(self, **kwargs): return self
    def place_configure(self, **kwargs): return self.place(**kwargs)
    def pack_forget(self): pass
    grid_forget = pack_forget
    place_forget = pack_forget
    def configure(self, cnf=None, **kwargs):
        if cnf: kwargs.update(cnf)
        self._options.update(kwargs)
        if "text" in kwargs or "textvariable" in kwargs:
            if self._kind == "entry":
                self._root._window.set_text(self._id, self._text())
            else: self._root._window.set_text(self._id, self._text())
        if "command" in kwargs: self._command = kwargs["command"]
    config = configure
    def cget(self, key):
        if key == "text": return self._text()
        return self._options.get(key, "")
    def __getitem__(self, key): return self.cget(key)
    def __setitem__(self, key, value): self.configure(**{key:value})
    def destroy(self):
        try: self._root._children.remove(self)
        except ValueError: pass
    def bind(self, sequence, func, add=None): return None
    def focus_set(self): pass
    def winfo_exists(self): return self._visible

class Frame(Widget):
    _kind = "label"
    def _text(self): return str(self._options.get("text", ""))
class Label(Widget): _kind = "label"
class Button(Widget): _kind = "button"

class Entry(Widget):
    _kind = "entry"
    def get(self):
        return self._root._window.get_text(self._id)
    def delete(self, first, last=None):
        self._root._window.set_text(self._id, "")
    def insert(self, index, string):
        old = self.get()
        self._root._window.set_text(self._id, old + str(string))
    def icursor(self, index): pass
    def select_range(self, start, end): pass

class TkVersion: pass
RAISED = "raised"
SUNKEN = "sunken"
FLAT = "flat"
GROOVE = "groove"
RIDGE = "ridge"
NORMAL = "normal"
DISABLED = "disabled"
END = "end"
LEFT = "left"
RIGHT = "right"
TOP = "top"
BOTTOM = "bottom"
BOTH = "both"
X = "x"
Y = "y"
YES = True
NO = False
W = "w"; E = "e"; N = "n"; S = "s"
NW = "nw"; NE = "ne"; SW = "sw"; SE = "se"
CENTER = "center"
HORIZONTAL = "horizontal"; VERTICAL = "vertical"

class _Misc:
    pass



# Canvas compatibility: items are rendered by a native Android View.
def _canvas_color(value, default=""):
    if value is None: return default
    value = str(value)
    names = {"black":"#000000", "white":"#FFFFFF", "red":"#FF0000",
             "green":"#008000", "blue":"#0000FF", "yellow":"#FFFF00",
             "orange":"#FFA500", "purple":"#800080", "pink":"#FFC0CB",
             "gray":"#808080", "grey":"#808080", "cyan":"#00FFFF",
             "magenta":"#FF00FF", "lightblue":"#ADD8E6"}
    return names.get(value.lower(), value)

class Canvas(Widget):
    """Android-backed subset of tkinter.Canvas."""
    _kind = "canvas"
    def __init__(self, master=None, **kwargs):
        self._items = {}
        self._next_item = 1
        self._width = int(kwargs.pop("width", 300))
        self._height = int(kwargs.pop("height", 150))
        self._background = _canvas_color(kwargs.pop("background", kwargs.pop("bg", "white")), "#FFFFFF")
        self._scrollregion = kwargs.pop("scrollregion", None)
        self._canvas_options = kwargs
        self.master = master
        self._root = master if isinstance(master, Tk) else getattr(master, "_root", None)
        if self._root is None: raise TclError("Canvas requires a Tk root")
        self._id = "w" + str(len(self._root._children) + 1)
        self._visible = True
        self._root._children.append(self)
        from com.pydroid.mini import WindowBridge
        WindowBridge.addCanvas(self._root._window._id, self._id, self._width, self._height, self._background)
    def _add(self, kind, coords, **options):
        item_id = self._next_item
        self._next_item += 1
        self._items[item_id] = {"id": item_id, "type": kind, "coords": [float(v) for v in coords],
                                "options": options}
        self._redraw()
        return item_id
    def _redraw(self):
        try:
            from com.pydroid.mini import WindowBridge
            scene = {"background": self._background, "items": list(self._items.values())}
            WindowBridge.updateCanvas(self._root._window._id, self._id, json.dumps(scene, ensure_ascii=False))
        except Exception:
            pass
    def create_line(self, *coords, **options): return self._add("line", coords, **options)
    def create_rectangle(self, x1, y1, x2, y2, **options): return self._add("rectangle", (x1,y1,x2,y2), **options)
    def create_oval(self, x1, y1, x2, y2, **options): return self._add("oval", (x1,y1,x2,y2), **options)
    def create_text(self, x, y, **options): return self._add("text", (x,y), **options)
    def create_polygon(self, *coords, **options): return self._add("polygon", coords, **options)
    def create_arc(self, x1, y1, x2, y2, **options):
        # Basic arc compatibility is rendered as an oval outline.
        return self._add("oval", (x1,y1,x2,y2), **options)
    def delete(self, target):
        if target == "all": self._items.clear()
        else:
            try: self._items.pop(int(target), None)
            except Exception: pass
        self._redraw()
    def coords(self, item, *new_coords):
        item = int(item)
        if item not in self._items: return []
        if new_coords:
            self._items[item]["coords"] = [float(v) for v in new_coords]
            self._redraw()
        return list(self._items[item]["coords"])
    def itemconfigure(self, item, cnf=None, **options):
        if cnf: options.update(cnf)
        if item in ("all", None):
            for obj in self._items.values(): obj["options"].update(options)
        else:
            try: self._items[int(item)]["options"].update(options)
            except Exception: pass
        self._redraw()
    itemconfig = itemconfigure
    def move(self, item, dx, dy):
        targets = self._items.values() if item == "all" else [self._items[int(item)]] if int(item) in self._items else []
        for obj in targets:
            c = obj["coords"]
            for i in range(0, len(c)-1, 2): c[i] += float(dx); c[i+1] += float(dy)
        self._redraw()
    def configure(self, cnf=None, **kwargs):
        if cnf: kwargs.update(cnf)
        if "background" in kwargs or "bg" in kwargs:
            self._background = _canvas_color(kwargs.get("background", kwargs.get("bg")), self._background)
        self._canvas_options.update(kwargs)
        self._redraw()
    config = configure
    def cget(self, key):
        if key in ("background", "bg"): return self._background
        return self._canvas_options.get(key, "")
    def winfo_width(self): return self._width
    def winfo_height(self): return self._height
