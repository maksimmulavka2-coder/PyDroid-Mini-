"""Simple Android dialog replacements for tkinter.messagebox."""
from android_window import alert

def showinfo(title, message, **kwargs):
    alert(str(title), str(message)); return "ok"
def showwarning(title, message, **kwargs):
    alert(str(title), str(message)); return "ok"
def showerror(title, message, **kwargs):
    alert(str(title), str(message)); return "ok"
def askyesno(title, message, **kwargs):
    alert(str(title), str(message) + "\n\n(Диалог подтверждения пока отображается как уведомление.)")
    return True
def askokcancel(title, message, **kwargs): return askyesno(title, message, **kwargs)
def askretrycancel(title, message, **kwargs): return askyesno(title, message, **kwargs)
def askquestion(title, message, **kwargs): return "yes" if askyesno(title, message, **kwargs) else "no"
