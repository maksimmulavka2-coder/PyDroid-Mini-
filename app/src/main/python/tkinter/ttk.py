"""ttk aliases backed by PyDroid Mini's native Android widgets."""
from tkinter import Frame, Label, Button, Entry, Widget

class Style:
    def __init__(self, master=None): pass
    def theme_use(self, theme=None): return "default"
    def configure(self, *args, **kwargs): pass
    def map(self, *args, **kwargs): pass

class Combobox(Entry):
    def __init__(self, master=None, values=(), **kwargs):
        self.values = list(values)
        super().__init__(master, **kwargs)
    def current(self, index=None):
        if index is None: return -1
        if 0 <= index < len(self.values): self.delete(0, "end"); self.insert(0, self.values[index])
    def get(self): return super().get()

class Separator(Frame): pass
class Checkbutton(Button): pass
class Radiobutton(Button): pass
class Progressbar(Frame): pass
class Scale(Entry): pass
class Spinbox(Entry): pass
