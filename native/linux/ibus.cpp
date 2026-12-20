// A session-local IBus engine. Only the focused client supplies keystrokes.
#include "../engine.h"
#include <ibus.h>

struct OkkhorIBus {
  IBusEngine parent;
  Input *input;
  bool national;
  bool blocked;
};
struct OkkhorIBusClass { IBusEngineClass parent; };
G_DEFINE_TYPE(OkkhorIBus, okkhor_ibus, IBUS_TYPE_ENGINE)

static OkkhorIBus *self(IBusEngine *engine) {
  return reinterpret_cast<OkkhorIBus *>(engine);
}

static void render(IBusEngine *engine) {
  auto input = self(engine)->input;
  const char *draft = ok_preedit(input);
  if (*ok_commit(input))
    ibus_engine_commit_text(engine, ibus_text_new_from_string(ok_commit(input)));
  auto text = ibus_text_new_from_string(draft);
  const guint length = g_utf8_strlen(draft, -1);
  if (length)
    ibus_text_append_attribute(text, IBUS_ATTR_TYPE_UNDERLINE,
                               IBUS_ATTR_UNDERLINE_SINGLE, 0, length);
  ibus_engine_update_preedit_text(engine, text, length, length != 0);
  if (!ok_candidate(input, 0)) {
    ibus_engine_hide_lookup_table(engine);
    return;
  }

  auto list = ibus_lookup_table_new(9, 0, TRUE, FALSE);
  ibus_lookup_table_set_orientation(list, ok_vertical_suggestions(input)
      ? IBUS_ORIENTATION_VERTICAL : IBUS_ORIENTATION_HORIZONTAL);
  for (guint i = 0; const char *word = ok_candidate(input, i); ++i) {
    ibus_lookup_table_append_candidate(list, ibus_text_new_from_string(word));
    // GNOME substitutes numbered shortcuts for empty labels. Only the word is selectable.
    ibus_lookup_table_append_label(list, ibus_text_new_from_static_string("\u200B"));
  }
  ibus_lookup_table_set_cursor_pos(list, ok_selected(input));
  ibus_engine_update_lookup_table(engine, list, TRUE);
}

static void clear(IBusEngine *engine) {
  auto s = self(engine);
  ok_reset(s->input);
  render(engine);
}

static gboolean process(IBusEngine *engine, guint key, guint, guint state) {
  auto s = self(engine);
  if (s->blocked || !engine->has_focus ||
      (state & (IBUS_RELEASE_MASK | IBUS_SUPER_MASK | IBUS_MOD4_MASK |
                IBUS_META_MASK)))
    return FALSE;
  const int mods = ((state & IBUS_CONTROL_MASK) ? 256 : 0) |
                   ((state & IBUS_MOD1_MASK) ? 512 : 0) |
                   ((state & IBUS_SHIFT_MASK) ? 1024 : 0);
  if (state & IBUS_MOD5_MASK) {
    if (!s->national || mods || key < 33 || key > 126 ||
        !ok_key(s->input, 0x1000 | g_ascii_tolower(key), true))
      return FALSE;
    render(engine);
    return TRUE;
  }
  if (s->national && g_ascii_isalpha(key & 0xff) && key < 128)
    key = state & IBUS_SHIFT_MASK ? g_ascii_toupper(key) : g_ascii_tolower(key);
  int vk = 0;
  if (key >= IBUS_KEY_F1 && key <= IBUS_KEY_F12)
    vk = 112 + key - IBUS_KEY_F1;
  else if (key >= 32 && key <= 126)
    vk = g_ascii_toupper(static_cast<gchar>(key));
  int action = vk ? ok_shortcut(s->input, vk | mods) : 0;
  if (!action) {
    if (mods & 768)
      return FALSE;
    switch (key) {
    case IBUS_KEY_Return:
    case IBUS_KEY_KP_Enter: action = 13; break;
    case IBUS_KEY_BackSpace: action = 8; break;
    case IBUS_KEY_Escape: action = 27; break;
    case IBUS_KEY_Up:
    case IBUS_KEY_Down:
      if (!s->national) {
        action = key == IBUS_KEY_Up ? 256 : 257;
        break;
      }
      [[fallthrough]];
    case IBUS_KEY_Left:
    case IBUS_KEY_Right:
    case IBUS_KEY_Tab:
    case IBUS_KEY_Home:
    case IBUS_KEY_End:
    case IBUS_KEY_Delete:
      if (ok_key(s->input, 260, true))
        render(engine);
      return FALSE;
    default:
      if (key < 32 || key > 126)
        return FALSE;
      action = key;
    }
  }
  if (!ok_key(s->input, action, true))
    return FALSE;
  render(engine);
  return TRUE;
}

static void okkhor_ibus_init(OkkhorIBus *) {}

static void okkhor_ibus_class_init(OkkhorIBusClass *klass) {
  auto c = IBUS_ENGINE_CLASS(klass);
  // The factory sets engine-name during construction, after instance_init.
  G_OBJECT_CLASS(klass)->constructed = [](GObject *object) {
    G_OBJECT_CLASS(okkhor_ibus_parent_class)->constructed(object);
    auto engine = IBUS_ENGINE(object);
    auto s = self(engine);
    s->national = g_strcmp0(ibus_engine_get_name(engine), "okkhor-national") == 0;
    s->input = ok_fixed(s->national);
  };
  c->process_key_event = process;
  c->reset = clear;
  // IBus sends focus signals but its default handlers leave has_focus untouched.
  c->focus_in = [](IBusEngine *engine) { engine->has_focus = TRUE; };
  c->focus_out = [](IBusEngine *engine) {
    engine->has_focus = FALSE;
    clear(engine);
    IBUS_ENGINE_CLASS(okkhor_ibus_parent_class)->focus_out(engine);
  };
  c->disable = [](IBusEngine *engine) {
    clear(engine);
    IBUS_ENGINE_CLASS(okkhor_ibus_parent_class)->disable(engine);
  };
  c->set_content_type = [](IBusEngine *engine, guint purpose, guint hints) {
    // HIDDEN_TEXT is bit 12 since IBus 1.5.34. Support older build headers.
    auto s = self(engine);
    s->blocked = purpose == IBUS_INPUT_PURPOSE_PASSWORD ||
                 purpose == IBUS_INPUT_PURPOSE_PIN ||
                 (hints & (IBUS_INPUT_HINT_PRIVATE | (1u << 12)));
    if (s->blocked)
      clear(engine);
  };
  c->candidate_clicked = [](IBusEngine *engine, guint i, guint button, guint) {
    auto s = self(engine);
    if (button == 1 && engine->has_focus && !s->blocked && ok_select(s->input, i))
      render(engine);
  };
  c->cursor_up = [](IBusEngine *e) { process(e, IBUS_KEY_Up, 0, 0); };
  c->cursor_down = [](IBusEngine *e) { process(e, IBUS_KEY_Down, 0, 0); };
  G_OBJECT_CLASS(klass)->finalize = [](GObject *object) {
    auto s = self(IBUS_ENGINE(object));
    ok_destroy(s->input);
    G_OBJECT_CLASS(okkhor_ibus_parent_class)->finalize(object);
  };
}

int main(int argc, char **argv) {
  if (argc == 2 && g_str_equal(argv[1], "--check"))
    return 0;
  ibus_init();
  auto bus = ibus_bus_new();
  if (!ibus_bus_is_connected(bus))
    return 1;
  g_signal_connect(bus, "disconnected", G_CALLBACK(ibus_quit), nullptr);
  auto factory = ibus_factory_new(ibus_bus_get_connection(bus));
  ibus_factory_add_engine(factory, "okkhor", okkhor_ibus_get_type());
  ibus_factory_add_engine(factory, "okkhor-national", okkhor_ibus_get_type());
  if (ibus_bus_request_name(bus, "org.freedesktop.IBus.Okkhor", 0) != 1)
    return 1;
  ibus_main();
  g_object_unref(factory);
  g_object_unref(bus);
  return 0;
}
