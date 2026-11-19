import type { ButtonHTMLAttributes, ReactNode } from "react";

import Link from "next/link";

import { cn } from "@/lib/cn";

import { Icon, type IconName } from "./Icon";
import { Spinner } from "./Spinner";

export type ButtonVariant = "primary" | "secondary" | "outline" | "ghost" | "destructive";
export type ButtonSize = "sm" | "md" | "lg";

/* Ported from design/demo-ui `.ds-button` (Phase 1 component library). */
const variants: Record<ButtonVariant, string> = {
  primary:
    "bg-sf-gradient text-white shadow-[0_5px_10px_rgba(37,99,235,0.15)] hover:bg-brand-hover hover:bg-none",
  secondary: "bg-brand-subtle text-brand-hover hover:bg-brand-soft",
  outline: "border-[#bfdbfe] bg-white text-brand hover:bg-brand-subtle",
  ghost: "bg-transparent text-brand hover:bg-brand-subtle",
  destructive: "bg-error text-white hover:bg-[#b91c1c]",
};

const sizes: Record<ButtonSize, string> = {
  // 36px for mouse, 44px touch target on touch screens.
  sm: "min-h-9 px-3 text-[13px] pointer-coarse:min-h-11",
  md: "min-h-11 px-4 text-sm",
  lg: "min-h-12 px-5 text-[15px]",
};

export function buttonClasses({
  variant = "primary",
  size = "md",
  block = false,
  className,
}: {
  variant?: ButtonVariant;
  size?: ButtonSize;
  block?: boolean;
  className?: string;
}) {
  return cn(
    "inline-flex select-none items-center justify-center gap-2 rounded-control border border-transparent font-semibold",
    // Press feedback: a quick scale-down (transform only, so it stays on the compositor).
    "transition-[transform,background-color,box-shadow,color] duration-[var(--sf-duration-press)] ease-sf-out",
    "focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30",
    "active:scale-[0.97]",
    "disabled:pointer-events-none disabled:border-transparent disabled:bg-line disabled:bg-none disabled:text-[#94a3b8] disabled:shadow-none",
    variants[variant],
    sizes[size],
    block && "w-full",
    className,
  );
}

type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: ButtonVariant;
  size?: ButtonSize;
  block?: boolean;
  icon?: IconName;
  /** Shows a spinner, disables the button and announces the pending label. */
  pending?: boolean;
  pendingLabel?: string;
  children: ReactNode;
};

export function Button({
  variant,
  size,
  block,
  icon,
  pending = false,
  pendingLabel,
  disabled,
  className,
  children,
  type = "button",
  ...props
}: ButtonProps) {
  return (
    <button
      type={type}
      disabled={disabled || pending}
      aria-busy={pending || undefined}
      className={buttonClasses({ variant, size, block, className })}
      {...props}
    >
      {pending ? <Spinner /> : icon && <Icon name={icon} size={16} />}
      <span>{pending && pendingLabel ? pendingLabel : children}</span>
    </button>
  );
}

export function ButtonLink({
  href,
  variant,
  size,
  block,
  icon,
  className,
  children,
}: {
  href: string;
  variant?: ButtonVariant;
  size?: ButtonSize;
  block?: boolean;
  icon?: IconName;
  className?: string;
  children: ReactNode;
}) {
  return (
    <Link href={href} className={buttonClasses({ variant, size, block, className })}>
      {icon && <Icon name={icon} size={16} />}
      <span>{children}</span>
    </Link>
  );
}
