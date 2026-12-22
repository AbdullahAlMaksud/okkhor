#pragma once
#include <cstddef>
struct Input;
extern "C" {
Input *ok_create();
Input *ok_fixed(bool national);
void ok_destroy(Input *);
void ok_reset(Input *);
int ok_mode(Input *);
bool ok_pending(Input *);
bool ok_recording(Input *);
const char *ok_preedit(Input *);
bool ok_learning(Input *);
void ok_set_learning(Input *, bool);
void ok_set_vertical_suggestions(Input *, bool);
bool ok_dark(Input *);
bool ok_vertical_suggestions(Input *);
const char *ok_candidate(Input *, std::size_t index);
std::size_t ok_selected(Input *);
bool ok_select(Input *, std::size_t index);
const char *ok_label(Input *);
const char *ok_commit(Input *);
int ok_shortcut(Input *, int combo);
bool ok_key(Input *, int key, bool apply);
bool ok_poll(Input *);
}
