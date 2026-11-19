"use client";

import {
  useId,
  useState,
  type InputHTMLAttributes,
  type ReactNode,
  type Ref,
  type SelectHTMLAttributes,
  type TextareaHTMLAttributes,
} from "react";

import { cn } from "@/lib/cn";

import { Icon } from "./Icon";

/*
 * Form fields ported from design/demo-ui `FieldLabel` / `.ds-field` / `.ds-input`: visible label,
 * optional required mark, helper text, prefix/suffix adornments, and the focus, error and disabled
 * states. The label, helper and error are wired with `htmlFor` and `aria-describedby`.
 */

const controlBox =
  "flex w-full items-center gap-2 rounded-control border text-[#334155] transition-[border-color,box-shadow] duration-150";
export type FieldAppearance = "light" | "dark";

const controlStates = (error?: string, appearance: FieldAppearance = "light") => {
  if (appearance === "dark") {
    // AUTH-01 login card: inputs on navy (`.login label span`).
    return error
      ? "border-[#f87171] bg-[#16243a] text-[#e2e8f0] focus-within:shadow-[0_0_0_3px_rgba(248,113,113,0.25)]"
      : "border-[#334155] bg-[#16243a] text-[#e2e8f0] focus-within:border-brand-accent focus-within:shadow-[0_0_0_3px_rgba(59,130,246,0.3)]";
  }
  return error
    ? "border-[#fca5a5] bg-[#fffafa] focus-within:border-error focus-within:shadow-[0_0_0_3px_rgba(220,38,38,0.12)]"
    : "border-line bg-white focus-within:border-brand-accent focus-within:shadow-[0_0_0_3px_rgba(59,130,246,0.14)]";
};
// 16px on phones stops iOS zooming into the field; 14px from the sm breakpoint.
const inputText =
  "min-w-0 flex-1 bg-transparent text-base text-inherit outline-none placeholder:text-[#94a3b8] disabled:cursor-not-allowed sm:text-sm";

type FieldFrameProps = {
  id: string;
  label: string;
  required?: boolean;
  helper?: ReactNode;
  error?: string;
  className?: string;
  appearance?: FieldAppearance;
  children: ReactNode;
};

function FieldFrame({
  id,
  label,
  required,
  helper,
  error,
  className,
  appearance = "light",
  children,
}: FieldFrameProps) {
  const dark = appearance === "dark";
  return (
    <div className={cn("flex min-w-0 flex-col gap-1.5", className)}>
      <label htmlFor={id} className={cn("text-[13px] font-semibold", dark ? "text-[#e2e8f0]" : "text-ink")}>
        {label}
        {required && (
          <b className="font-semibold text-error" aria-hidden>
            {" "}
            *
          </b>
        )}
      </label>
      {children}
      {error ? (
        <p
          id={`${id}-error`}
          className={cn("flex items-start gap-1.5 text-[13px]", dark ? "text-[#fca5a5]" : "text-error")}
        >
          <Icon name="alert" size={14} className="mt-0.5" />
          <span>{error}</span>
        </p>
      ) : (
        helper && (
          <p id={`${id}-helper`} className={cn("text-[13px]", dark ? "text-[#94a3b8]" : "text-muted")}>
            {helper}
          </p>
        )
      )}
    </div>
  );
}

const describedBy = (id: string, error?: string, helper?: ReactNode) =>
  error ? `${id}-error` : helper ? `${id}-helper` : undefined;

type TextFieldProps = Omit<InputHTMLAttributes<HTMLInputElement>, "prefix"> & {
  label: string;
  helper?: ReactNode;
  error?: string;
  prefix?: ReactNode;
  suffix?: ReactNode;
  containerClassName?: string;
  appearance?: FieldAppearance;
  ref?: Ref<HTMLInputElement>;
};

const adornment =
  "flex items-center self-stretch text-xs font-bold text-muted";

export function TextField({
  label,
  helper,
  error,
  prefix,
  suffix,
  required,
  id,
  containerClassName,
  appearance = "light",
  className,
  ref,
  ...props
}: TextFieldProps) {
  const autoId = useId();
  const fieldId = id ?? autoId;
  return (
    <FieldFrame
      id={fieldId}
      label={label}
      required={required}
      helper={helper}
      error={error}
      className={containerClassName}
      appearance={appearance}
    >
      <div
        className={cn(
          controlBox,
          controlStates(error, appearance),
          "min-h-11 px-3",
          props.disabled && "!bg-[#f1f5f9] text-[#94a3b8]",
        )}
      >
        {prefix && <span className={cn(adornment, "border-r border-line pr-2.5")}>{prefix}</span>}
        <input
          ref={ref}
          id={fieldId}
          data-appearance={appearance}
          required={required}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy(fieldId, error, helper)}
          className={cn(inputText, "h-10", className)}
          {...props}
        />
        {suffix && <span className={cn(adornment, "border-l border-line pl-2.5")}>{suffix}</span>}
      </div>
    </FieldFrame>
  );
}

export function PasswordField(props: Omit<TextFieldProps, "type" | "suffix">) {
  const [visible, setVisible] = useState(false);
  return (
    <TextField
      {...props}
      type={visible ? "text" : "password"}
      suffix={
        <button
          type="button"
          onClick={() => setVisible((v) => !v)}
          aria-label={visible ? "Hide password" : "Show password"}
          aria-pressed={visible}
          className={cn(
            "-mr-1 grid h-9 w-9 place-items-center rounded-lg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-accent/40",
            props.appearance === "dark"
              ? "text-[#94a3b8] hover:text-white"
              : "text-muted hover:text-brand",
          )}
        >
          <Icon name={visible ? "eyeOff" : "eye"} size={17} />
        </button>
      }
    />
  );
}

type SelectFieldProps = SelectHTMLAttributes<HTMLSelectElement> & {
  label: string;
  helper?: ReactNode;
  error?: string;
  containerClassName?: string;
  children: ReactNode;
};

export function SelectField({
  label,
  helper,
  error,
  required,
  id,
  containerClassName,
  className,
  children,
  ...props
}: SelectFieldProps) {
  const autoId = useId();
  const fieldId = id ?? autoId;
  return (
    <FieldFrame
      id={fieldId}
      label={label}
      required={required}
      helper={helper}
      error={error}
      className={containerClassName}
    >
      <div className={cn(controlBox, controlStates(error), "relative min-h-11")}>
        <select
          id={fieldId}
          required={required}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy(fieldId, error, helper)}
          className={cn(inputText, "h-10 cursor-pointer appearance-none pl-3 pr-9", className)}
          {...props}
        >
          {children}
        </select>
        <Icon name="chevronDown" size={16} className="pointer-events-none absolute right-3 text-muted" />
      </div>
    </FieldFrame>
  );
}

type TextAreaFieldProps = TextareaHTMLAttributes<HTMLTextAreaElement> & {
  label: string;
  helper?: ReactNode;
  error?: string;
  containerClassName?: string;
};

export function TextAreaField({
  label,
  helper,
  error,
  required,
  id,
  containerClassName,
  className,
  ...props
}: TextAreaFieldProps) {
  const autoId = useId();
  const fieldId = id ?? autoId;
  return (
    <FieldFrame
      id={fieldId}
      label={label}
      required={required}
      helper={helper}
      error={error}
      className={containerClassName}
    >
      <div className={cn(controlBox, controlStates(error), "px-3 py-2.5")}>
        <textarea
          id={fieldId}
          required={required}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy(fieldId, error, helper)}
          className={cn(inputText, "min-h-[72px] resize-y", className)}
          {...props}
        />
      </div>
    </FieldFrame>
  );
}
