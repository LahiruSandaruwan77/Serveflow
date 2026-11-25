"use client";

import { useSyncExternalStore, type ButtonHTMLAttributes } from "react";
import { createPortal } from "react-dom";

import { cn } from "@/lib/cn";

import { buttonClasses } from "./Button";
import { Icon, type IconName } from "./Icon";

/**
 * Floating primary action for phones and tablets (in the phone/tablet shell): bottom right, where the thumb
 * rests, above the bottom navigation bar (64px plus its 30px curve) and the home bar. Desktop shows the same action in the page header instead.
 * New, follows the Demo UI primary `.ds-button` (gradient, 14px label) as a pill.
 *
 * Portalled to <body> so a transformed ancestor (the page enter animation) can't capture
 * `position: fixed`.
 */
const noop = () => () => {};
export function Fab({
  icon,
  children,
  className,
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { icon: IconName }) {
  const client = useSyncExternalStore(noop, () => true, () => false);
  if (!client) return null;
  return createPortal(
    <button
      type="button"
      {...props}
      className={buttonClasses({
        className: cn(
          "fixed bottom-[calc(env(safe-area-inset-bottom)+6.25rem)] right-4 z-20 min-h-14 rounded-full pl-5 pr-6 text-[15px] sm:right-6 desk:hidden",
          "shadow-[0_10px_24px_rgba(37,99,235,0.32)]",
          // Rises in once after the page; transform + opacity only.
          "starting:translate-y-4 starting:opacity-0",
          "transition-[transform,opacity,background-color,box-shadow] duration-[var(--sf-duration-modal)]",
          className,
        ),
      })}
    >
      <Icon name={icon} size={20} />
      {children}
    </button>,
    document.body,
  );
}
