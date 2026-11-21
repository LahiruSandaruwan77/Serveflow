"use client";

import {
  useCallback,
  useEffect,
  useId,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
  type CSSProperties,
  type KeyboardEvent as ReactKeyboardEvent,
  type Ref,
} from "react";

import { cn } from "@/lib/cn";

import { Icon } from "./Icon";

/**
 * Themed single-select used by every form instead of the browser's native list. Ported from
 * design/demo-ui `DropdownLibrary` (`.dropdown-surface`, basic and searchable): white surface,
 * check-marked selected row on brand-subtle, and a search box for long lists.
 *
 * - The list opens in the top layer (`popover="manual"`), so a dialog's overflow never clips it.
 *   It opens below the trigger, or above when there is more room there, and follows scroll/resize.
 * - Lists longer than `searchThreshold` get a search box that filters as you type.
 * - Keyboard: ↑/↓/Home/End move, Enter picks, Escape closes (without closing a parent dialog),
 *   typing a letter jumps to the first match. ARIA combobox + listbox pattern.
 * - `onChange` receives `{ target: { name, value } }`, the same shape forms read from inputs.
 */

export type SelectOption = { value: string; label: string };

export type SelectProps = {
  id?: string;
  name?: string;
  value: string;
  options: SelectOption[];
  onChange: (event: { target: { name?: string; value: string } }) => void;
  placeholder?: string;
  /** Show the search box when there are more options than this. */
  searchThreshold?: number;
  searchPlaceholder?: string;
  emptyText?: string;
  disabled?: boolean;
  required?: boolean;
  invalid?: boolean;
  describedBy?: string;
  className?: string;
  ref?: Ref<HTMLButtonElement>;
};

const MAX_LIST_HEIGHT = 320;
const GAP = 6;
const EDGE = 8;

type Placement = { style: CSSProperties; side: "bottom" | "top" };

const normalize = (s: string) => s.toLowerCase().replaceAll("_", " ");

export function Select({
  id,
  name,
  value,
  options,
  onChange,
  placeholder = "Select",
  searchThreshold = 8,
  searchPlaceholder = "Search",
  emptyText = "No matches.",
  disabled,
  required,
  invalid,
  describedBy,
  className,
  ref,
}: SelectProps) {
  const autoId = useId();
  const triggerId = id ?? autoId;
  const listId = `${triggerId}-list`;
  const triggerRef = useRef<HTMLButtonElement | null>(null);
  const popoverRef = useRef<HTMLDivElement>(null);
  const listRef = useRef<HTMLUListElement>(null);
  const searchRef = useRef<HTMLInputElement>(null);
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState("");
  const [active, setActive] = useState(-1);
  const [placement, setPlacement] = useState<Placement | null>(null);

  const searchable = options.length > searchThreshold;
  const selected = options.find((o) => o.value === value);
  const filtered = useMemo(() => {
    const q = normalize(query.trim());
    return q ? options.filter((o) => normalize(o.label).includes(q) || normalize(o.value).includes(q)) : options;
  }, [options, query]);

  const setTriggerRef = useCallback(
    (node: HTMLButtonElement | null) => {
      triggerRef.current = node;
      if (typeof ref === "function") ref(node);
      else if (ref) ref.current = node;
    },
    [ref],
  );

  const place = useCallback(() => {
    const trigger = triggerRef.current;
    if (!trigger) return;
    const rect = trigger.getBoundingClientRect();
    const viewport = window.visualViewport;
    const height = viewport?.height ?? window.innerHeight;
    const top = viewport?.offsetTop ?? 0;
    const below = top + height - rect.bottom - GAP - EDGE;
    const above = rect.top - top - GAP - EDGE;
    const side = below >= Math.min(MAX_LIST_HEIGHT, 200) || below >= above ? "bottom" : "top";
    const maxHeight = Math.max(120, Math.min(MAX_LIST_HEIGHT, side === "bottom" ? below : above));
    setPlacement({
      side,
      style: {
        left: rect.left,
        width: rect.width,
        maxHeight,
        ...(side === "bottom" ? { top: rect.bottom + GAP } : { bottom: window.innerHeight - rect.top + GAP }),
      },
    });
  }, []);

  const openList = () => {
    if (disabled) return;
    const index = options.findIndex((o) => o.value === value);
    setQuery("");
    setActive(index);
    place();
    setOpen(true);
  };

  const close = useCallback((refocus = true) => {
    setOpen(false);
    setQuery("");
    if (refocus) triggerRef.current?.focus();
  }, []);

  const pick = (option: SelectOption | undefined) => {
    if (!option) return;
    if (option.value !== value) onChange({ target: { name, value: option.value } });
    close();
  };

  // Show in the top layer once rendered; focus the search box for long lists.
  useLayoutEffect(() => {
    const popover = popoverRef.current;
    if (!open || !popover) return;
    if (!popover.matches(":popover-open")) popover.showPopover();
    if (searchable) searchRef.current?.focus({ preventScroll: true });
    return () => {
      if (popover.matches(":popover-open")) popover.hidePopover();
    };
  }, [open, searchable]);

  // Follow the trigger while open; close on a press outside.
  useEffect(() => {
    if (!open) return;
    const onPointerDown = (event: PointerEvent) => {
      const target = event.target as Node;
      if (triggerRef.current?.contains(target) || popoverRef.current?.contains(target)) return;
      close(false);
    };
    window.addEventListener("resize", place);
    window.addEventListener("scroll", place, true);
    window.visualViewport?.addEventListener("resize", place);
    document.addEventListener("pointerdown", onPointerDown, true);
    return () => {
      window.removeEventListener("resize", place);
      window.removeEventListener("scroll", place, true);
      window.visualViewport?.removeEventListener("resize", place);
      document.removeEventListener("pointerdown", onPointerDown, true);
    };
  }, [open, place, close]);

  // Keep the active row in view.
  useEffect(() => {
    if (!open || active < 0) return;
    listRef.current?.children[active]?.scrollIntoView({ block: "nearest" });
  }, [open, active]);

  const onKeyDown = (event: ReactKeyboardEvent) => {
    if (!open) {
      if (["ArrowDown", "ArrowUp", "Enter", " "].includes(event.key)) {
        event.preventDefault();
        openList();
      }
      return;
    }
    const last = filtered.length - 1;
    switch (event.key) {
      case "ArrowDown":
        event.preventDefault();
        setActive((i) => Math.min(last, i + 1));
        break;
      case "ArrowUp":
        event.preventDefault();
        setActive((i) => Math.max(0, i - 1));
        break;
      case "Home":
        event.preventDefault();
        setActive(0);
        break;
      case "End":
        event.preventDefault();
        setActive(last);
        break;
      case "Enter":
        event.preventDefault();
        pick(filtered[active]);
        break;
      case "Escape":
        // Keep a parent <dialog> open: only the list closes.
        event.preventDefault();
        event.stopPropagation();
        close();
        break;
      case "Tab":
        close(false);
        break;
      default:
        if (!searchable && event.key.length === 1 && !event.metaKey && !event.ctrlKey) {
          const key = event.key.toLowerCase();
          const start = active + 1;
          const order = [...filtered.slice(start), ...filtered.slice(0, start)];
          const match = order.find((o) => o.label.toLowerCase().startsWith(key));
          if (match) setActive(filtered.indexOf(match));
        }
    }
  };

  const activeId = open && active >= 0 && filtered[active] ? `${listId}-${active}` : undefined;

  return (
    <>
      <button
        ref={setTriggerRef}
        id={triggerId}
        name={name}
        type="button"
        role="combobox"
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={listId}
        aria-activedescendant={searchable ? undefined : activeId}
        aria-required={required || undefined}
        aria-invalid={invalid || undefined}
        aria-describedby={describedBy}
        disabled={disabled}
        onClick={() => (open ? close() : openList())}
        onKeyDown={onKeyDown}
        className={cn(
          "flex h-10 min-w-0 flex-1 cursor-pointer items-center gap-2 bg-transparent pl-3 pr-3 text-left text-base outline-none disabled:cursor-not-allowed sm:text-sm",
          className,
        )}
      >
        <span className={cn("min-w-0 flex-1 truncate", !selected && "text-[#94a3b8]")}>
          {selected ? selected.label : placeholder}
        </span>
        <Icon
          name="chevronDown"
          size={16}
          className={cn("shrink-0 text-muted transition-transform duration-[var(--sf-duration-popover)]", open && "rotate-180")}
        />
      </button>

      {open && placement && (
        <div
          ref={popoverRef}
          popover="manual"
          data-side={placement.side}
          style={placement.style}
          className="sf-select-surface fixed inset-auto m-0 flex flex-col overflow-hidden rounded-xl border border-line bg-white p-2 text-[#475569] shadow-[0_12px_28px_rgba(15,23,42,0.11)]"
        >
          {searchable && (
            <label className="mb-1 flex h-10 shrink-0 items-center gap-2 rounded-lg bg-surface-2 px-2.5 text-[#94a3b8] focus-within:ring-2 focus-within:ring-brand-accent/30">
              <Icon name="search" size={15} />
              <input
                ref={searchRef}
                type="text"
                role="combobox"
                aria-label={searchPlaceholder}
                aria-controls={listId}
                aria-expanded
                aria-autocomplete="list"
                aria-activedescendant={activeId}
                autoComplete="off"
                spellCheck={false}
                value={query}
                placeholder={searchPlaceholder}
                onChange={(event) => {
                  setQuery(event.target.value);
                  setActive(0);
                }}
                onKeyDown={onKeyDown}
                className="min-w-0 flex-1 bg-transparent text-base text-ink outline-none placeholder:text-[#94a3b8] sm:text-sm"
              />
            </label>
          )}
          <ul
            ref={listRef}
            id={listId}
            role="listbox"
            className="min-h-0 flex-1 overflow-y-auto overscroll-contain"
          >
            {filtered.map((option, index) => {
              const isSelected = option.value === value;
              return (
                <li
                  key={option.value}
                  id={`${listId}-${index}`}
                  role="option"
                  aria-selected={isSelected}
                  onPointerDown={(event) => event.preventDefault()}
                  onPointerMove={() => setActive(index)}
                  onClick={() => pick(option)}
                  className={cn(
                    "flex min-h-11 cursor-pointer select-none items-center gap-2 rounded-lg px-2.5 text-base sm:min-h-9 sm:text-sm",
                    isSelected ? "bg-brand-subtle font-bold text-brand" : index === active && "bg-surface-2 text-ink",
                  )}
                >
                  <span className="min-w-0 flex-1 truncate">{option.label}</span>
                  {isSelected && <Icon name="check" size={14} className="shrink-0" />}
                </li>
              );
            })}
          </ul>
          {filtered.length === 0 && <p className="px-2 py-3 text-sm text-[#94a3b8]">{emptyText}</p>}
        </div>
      )}
    </>
  );
}
