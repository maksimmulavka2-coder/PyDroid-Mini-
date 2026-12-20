import android_window as win

window = win.Window("Окно из Python", width=320, height=260, x=30, y=100)
window.label("Это настоящее мини-окно внутри PyDroid Mini.", id="info")
window.entry("Как тебя зовут?", id="name")
window.button(
    "Поздороваться",
    lambda: window.set_text("info", "Привет, " + (window.get_text("name") or "разработчик") + "!"),
    id="hello"
)
window.button("Закрыть окно", window.close, id="close")
win.toast("Мини-окно создано")
print("Окно создано. Его можно перетаскивать за заголовок.")
