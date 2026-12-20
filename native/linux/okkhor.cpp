#include "../engine.h"
#include <fcitx-utils/event.h>
#include <fcitx-utils/key.h>
#include <fcitx/addonfactory.h>
#include <fcitx/addonmanager.h>
#include <fcitx/candidatelist.h>
#include <fcitx/inputcontext.h>
#include <fcitx/inputmethodengine.h>
#include <fcitx/inputpanel.h>
#include <fcitx/instance.h>
#include <memory>

using namespace fcitx;
class Okkhor final : public InputMethodEngine {
  Input *input = ok_create();
  Instance *instance;
  TrackableObjectReference<InputContext> target;
  std::unique_ptr<EventSourceTime> timer;
  static bool safe(InputContext *ic) {
    return ic && ic->hasFocus() &&
           !ic->capabilityFlags().test(CapabilityFlag::Password) &&
           !ic->capabilityFlags().test(CapabilityFlag::Sensitive);
  }
  class Suggestion final : public CandidateWord {
    Okkhor &engine;
    std::size_t index;

  public:
    Suggestion(Okkhor &engine, std::size_t index, const char *word)
        : CandidateWord(Text(word)), engine(engine), index(index) {}
    void select(InputContext *ic) const override {
      if (safe(ic) && engine.target.get() == ic &&
          ok_select(engine.input, index))
        engine.render(ic);
    }
  };
  void render(InputContext *ic) {
    if (*ok_commit(input))
      ic->commitString(ok_commit(input));
    ic->inputPanel().reset();
    Text draft(ok_preedit(input));
    draft.setCursor(static_cast<int>(draft.toString().size()));
    ic->inputPanel().setClientPreedit(draft);
    ic->updatePreedit();
    if (ok_candidate(input, 0)) {
      auto list = std::make_unique<CommonCandidateList>();
      list->setLayoutHint(ok_vertical_suggestions(input) ? CandidateLayoutHint::Vertical
                                                         : CandidateLayoutHint::Horizontal);
      list->setLabels();
      for (std::size_t i = 0; const char *word = ok_candidate(input, i); ++i)
        list->append<Suggestion>(*this, i, word);
      list->setPageSize(list->totalSize());
      list->setGlobalCursorIndex(static_cast<int>(ok_selected(input)));
      ic->inputPanel().setCandidateList(std::move(list));
    } else {
      // Voice status is informational, never a selectable spelling.
      ic->inputPanel().setAuxUp(Text(ok_label(input)));
    }
    ic->updateUserInterface(UserInterfaceComponent::InputPanel);
  }
  void clear() {
    ok_reset(input);
    target.unwatch();
    if (timer)
      timer->setEnabled(false);
  }

public:
  explicit Okkhor(Instance *i) : instance(i) {}
  ~Okkhor() override {
    timer.reset();
    ok_destroy(input);
  }
  void reset(const InputMethodEntry &, InputContextEvent &event) override {
    if (target.get() == event.inputContext()) {
      clear();
      event.inputContext()->inputPanel().reset();
      event.inputContext()->updatePreedit();
      event.inputContext()->updateUserInterface(
          UserInterfaceComponent::InputPanel);
    }
  }
  void keyEvent(const InputMethodEntry &, KeyEvent &event) override {
    auto *ic = event.inputContext();
    if (event.isRelease())
      return;
    if (!safe(ic)) {
      clear();
      return;
    }
    if (target.get() != ic) {
      clear();
      target = ic->watch();
    }
    auto key = event.rawKey();
    auto sym = key.sym();
    int mods = (key.states().test(KeyState::Ctrl) ? 256 : 0) |
               (key.states().test(KeyState::Alt) ? 512 : 0) |
               (key.states().test(KeyState::Shift) ? 1024 : 0);
    if (key.states().test(KeyState::Super))
      return;
    int code = Key::keySymToUnicode(sym);
    int vk = code >= 'a' && code <= 'z' ? code - 32 : code;
    if (sym >= FcitxKey_F1 && sym <= FcitxKey_F12)
      vk = 112 + sym - FcitxKey_F1;
    int action = ok_shortcut(input, vk | mods);
    if (!action) {
      if (mods & 768)
        return;
      switch (sym) {
      case FcitxKey_Return:
      case FcitxKey_KP_Enter:
        action = 13;
        break;
      case FcitxKey_BackSpace:
        action = 8;
        break;
      case FcitxKey_Escape:
        action = 27;
        break;
      case FcitxKey_Up:
        action = 256;
        break;
      case FcitxKey_Down:
        action = 257;
        break;
      case FcitxKey_Left:
      case FcitxKey_Right:
      case FcitxKey_Tab:
      case FcitxKey_Home:
      case FcitxKey_End:
        if (ok_key(input, 260, true))
          render(ic);
        return;
      default:
        if (code < 32 || code > 126)
          return;
        action = code;
      }
    }
    if (!ok_key(input, action, true))
      return;
    event.filterAndAccept();
    render(ic);
    if (ok_recording(input) && !timer) {
      timer = instance->eventLoop().addTimeEvent(
          CLOCK_MONOTONIC, now(CLOCK_MONOTONIC) + 80000, 5000,
          [this](EventSourceTime *event, uint64_t) {
            auto *ctx = target.get();
            if (!safe(ctx) || instance->mostRecentInputContext() != ctx) {
              clear();
              return true;
            }
            if (ok_poll(input)) {
              render(ctx);
              event->setEnabled(false);
            } else {
              event->setNextInterval(80000);
              event->setOneShot();
            }
            return true;
          });
    }
    if (timer) {
      if (ok_recording(input)) {
        timer->setNextInterval(80000);
        timer->setOneShot();
      } else
        timer->setEnabled(false);
    }
  }
};
class OkkhorFactory final : public AddonFactory {
public:
  AddonInstance *create(AddonManager *manager) override {
    return new Okkhor(manager->instance());
  }
};
FCITX_ADDON_FACTORY(OkkhorFactory)
