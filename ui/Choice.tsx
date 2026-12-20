import { useEffect, useId, useLayoutEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { Check, ChevronDown, Mic } from "lucide-react";

type ChoiceProps<T extends string | number> = {
  label: string;
  value: T;
  options: { value: T; label: string }[];
  onChange: (value: T) => void;
  shortcut?: boolean;
  layout?: boolean;
};

export function Choice<T extends string | number>({
  label,
  value,
  options,
  onChange,
  shortcut,
  layout,
}: ChoiceProps<T>) {
  const id = useId(),
    trigger = useRef<HTMLButtonElement>(null),
    list = useRef<HTMLDivElement>(null);
  const [cursor, setCursor] = useState<number | null>(null);
  const selected = options.findIndex((option) => option.value === value);
  const opened = cursor !== null;
  const current = options[selected]?.label ?? String(value);
  const close = () => setCursor(null);
  const choose = (index: number) => {
    const item = options[index];
    close();
    trigger.current?.focus({ preventScroll: true });
    if (item && item.value !== value) onChange(item.value);
  };
  useLayoutEffect(() => {
    if (!opened) return;
    function place() {
      if (!list.current || !trigger.current) return;
      const panel = list.current;
      const r = trigger.current.getBoundingClientRect();
      const below = innerHeight - r.bottom - 16,
        above = r.top - 16;
      const up = below < Math.min(panel.scrollHeight + 2, 260) && above > below;
      panel.style.maxHeight = Math.min(260, up ? above : below) + "px";
      panel.style.top =
        (up ? r.top - panel.offsetHeight - 6 : r.bottom + 6) + "px";
      const left = layout ? r.left : r.right - panel.offsetWidth;
      panel.style.left = Math.max(8, Math.min(left, innerWidth - panel.offsetWidth - 8)) + "px";
    }
    place();
    window.addEventListener("resize", place);
    return () => window.removeEventListener("resize", place);
  }, [opened, options.length, layout]);
  useLayoutEffect(() => {
    if (cursor !== null)
      list.current?.children[cursor]?.scrollIntoView({ block: "nearest" });
  }, [cursor]);
  useEffect(() => {
    if (!opened) return;
    function outside(e: Event) {
      const node = e.target as Node;
      if (!trigger.current?.contains(node) && !list.current?.contains(node))
        close();
    }
    window.addEventListener("pointerdown", outside, true);
    window.addEventListener("scroll", outside, true);
    window.addEventListener("blur", close);
    return () => {
      window.removeEventListener("pointerdown", outside, true);
      window.removeEventListener("scroll", outside, true);
      window.removeEventListener("blur", close);
    };
  }, [opened]);
  const content = (name: string) =>
    layout ? <span>{name}</span> : shortcut ? (
      <span className="chord">
        {name.split(" + ").map((key, i) => (
          <span key={key}>
            {i > 0 && <small>+</small>}
            <kbd>{key}</kbd>
          </span>
        ))}
      </span>
    ) : (
      <span className="mic-label">
        <Mic />
        <span>{name}</span>
      </span>
    );
  return (
    <>
      <button
        ref={trigger}
        className={layout ? "choice layout-select" : "choice"}
        value={value}
        type="button"
        role="combobox"
        aria-label={label}
        aria-expanded={opened}
        aria-controls={opened ? id : undefined}
        aria-activedescendant={opened ? id + "-" + cursor : undefined}
        aria-haspopup="listbox"
        title={current}
        onClick={() => (opened ? close() : setCursor(Math.max(selected, 0)))}
        onBlur={close}
        onKeyDown={(e) => {
          if (e.key === "Tab") {
            close();
            return;
          }
          if (e.key === "Escape") {
            if (opened) {
              e.preventDefault();
              close();
            }
            return;
          }
          if (
            !["ArrowUp", "ArrowDown", "Home", "End", "Enter", " "].includes(
              e.key,
            )
          )
            return;
          e.preventDefault();
          if (e.key === "Home") setCursor(0);
          else if (e.key === "End") setCursor(options.length - 1);
          else if (cursor === null) setCursor(Math.max(selected, 0));
          else if (e.key === "Enter" || e.key === " ") choose(cursor);
          else
            setCursor(
              (cursor + (e.key === "ArrowDown" ? 1 : -1) + options.length) %
                options.length,
            );
        }}
      >
        {content(current)}
        <ChevronDown />
      </button>
      {opened &&
        createPortal(
          <div
            ref={list}
            id={id}
            className={"choice-list" + (layout ? " layouts" : shortcut ? "" : " devices")}
            role="listbox"
            aria-label={label}
            onMouseDown={(e) => e.preventDefault()}
          >
            {options.map((item, i) => (
              <div
                key={item.value}
                id={id + "-" + i}
                role="option"
                aria-selected={selected === i}
                className={cursor === i ? "pointed" : ""}
                onPointerMove={() => setCursor(i)}
                onClick={() => choose(i)}
                title={item.label}
              >
                {content(item.label)}
                {selected === i && <Check />}
              </div>
            ))}
          </div>,
          document.body,
        )}
    </>
  );
}
