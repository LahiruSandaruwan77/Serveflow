"use client";

import { useRef, useState, type ChangeEvent, type FormEvent } from "react";

import { useRouter } from "next/navigation";
import { toast } from "sonner";

import { Button, ButtonLink } from "@/components/ui/Button";
import { PasswordField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { ApiError } from "@/lib/api/client";
import { errorMessage, fieldErrors } from "@/lib/api/problem";

import { useAuth } from "../AuthProvider";
import { afterPasswordChange } from "../landing";
import { validatePasswords, type PasswordErrors } from "../password";
import { RequireAuth } from "../RequireAuth";
import type { Me } from "../types";
import { useAuthFramePlain } from "./AuthFrame";
import { AuthHeading, AuthLoading } from "./AuthLayout";

/*
 * `/account/password` (FR-071). New, follows design/demo-ui AUTH-01 (`Auth` login card) inside
 * `AuthFrame`; "Change password" is listed on the Auth board but not drawn. A user flagged
 * `mustChangePassword` is held here (forced mode): no way back, an explanation instead.
 */

const fields = ["currentPassword", "newPassword", "confirmPassword"] as const;
type Field = (typeof fields)[number];
type Values = Record<Field, string>;

const EMPTY: Values = { currentPassword: "", newPassword: "", confirmPassword: "" };

export function ChangePasswordScreen({ next }: { next: string | null }) {
  return (
    <RequireAuth
      loading={<AuthLoading label="Checking your session…" />}
      unavailable={(retry) => <SessionUnavailable onRetry={retry} />}
    >
      {(me) => <ChangePasswordForm me={me} next={next} />}
    </RequireAuth>
  );
}

function ChangePasswordForm({ me, next }: { me: Me; next: string | null }) {
  useAuthFramePlain();
  const { changePassword, logout } = useAuth();
  const router = useRouter();
  const [values, setValues] = useState<Values>(EMPTY);
  const [errors, setErrors] = useState<PasswordErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const formRef = useRef<HTMLFormElement>(null);
  // Forced mode is decided once, so the screen does not switch while the change completes.
  const [forced] = useState(me.mustChangePassword);

  const update = (field: Field) => (event: ChangeEvent<HTMLInputElement>) => {
    setValues((v) => ({ ...v, [field]: event.target.value }));
    if (errors[field]) setErrors((e) => ({ ...e, [field]: undefined }));
  };

  const focusFirst = (found: PasswordErrors) => {
    const first = fields.find((f) => found[f]);
    if (first) formRef.current?.querySelector<HTMLElement>(`[name="${first}"]`)?.focus();
  };

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (pending) return;
    setFormError(null);
    const found = validatePasswords(values);
    setErrors(found);
    if (Object.keys(found).length) return focusFirst(found);

    setPending(true);
    try {
      const user = await changePassword(values.currentPassword, values.newPassword);
      setValues(EMPTY);
      toast.success("Password changed. You've been signed out on your other devices.");
      router.replace(afterPasswordChange(user, next));
      // Stay pending: the page is about to change.
    } catch (error) {
      setPending(false);
      const code = error instanceof ApiError ? error.code : undefined;
      let server: PasswordErrors = fieldErrors(error, (path) =>
        path === "currentPassword" || path === "newPassword" ? path : undefined,
      );
      if (code === "CURRENT_PASSWORD_INCORRECT") {
        server = { currentPassword: errorMessage(error) };
        setValues((v) => ({ ...v, currentPassword: "" }));
      } else if (code === "PASSWORD_UNCHANGED") {
        server = { newPassword: errorMessage(error) };
      }
      const known = fields.filter((f) => server[f]);
      setErrors(server);
      if (known.length) focusFirst(server);
      else setFormError(errorMessage(error, "password-change"));
    }
  }

  return (
    <>
      <AuthHeading title={forced ? "Set your own password" : "Change password"} />
      <form ref={formRef} onSubmit={submit} noValidate className="sf-stagger flex flex-col gap-4">
        {forced && (
          <FormAlert tone="warning" title="You're using a temporary password">
            Choose your own password to continue. Your dashboard opens once it&apos;s saved.
          </FormAlert>
        )}
        <FormAlert tone="error">{formError}</FormAlert>
        {/* Lets password managers file the new password under the right account. */}
        <input type="email" name="username" autoComplete="username" value={me.email} readOnly hidden />
        <PasswordField
          label={forced ? "Temporary password" : "Current password"}
          name="currentPassword"
          autoComplete="current-password"
          value={values.currentPassword}
          onChange={update("currentPassword")}
          error={errors.currentPassword}
          required
        />
        <PasswordField
          label="New password"
          name="newPassword"
          autoComplete="new-password"
          helper="At least 8 characters."
          value={values.newPassword}
          onChange={update("newPassword")}
          error={errors.newPassword}
          required
        />
        <PasswordField
          label="Confirm new password"
          name="confirmPassword"
          autoComplete="new-password"
          value={values.confirmPassword}
          onChange={update("confirmPassword")}
          error={errors.confirmPassword}
          required
        />
        <p className="text-[13px] text-muted">You&apos;ll stay signed in here. Other devices are signed out.</p>
        <div className="mt-2 flex flex-col-reverse gap-2.5 sm:flex-row sm:justify-end">
          {!forced && (
            <ButtonLink href={afterPasswordChange(me, next)} variant="ghost" size="lg">
              Cancel
            </ButtonLink>
          )}
          <Button
            type="submit"
            size="lg"
            pending={pending}
            pendingLabel="Saving password…"
            className={forced ? "w-full" : "w-full sm:w-auto"}
          >
            {forced ? "Save and continue" : "Change password"}
          </Button>
        </div>
      </form>
      <div className="mt-7 flex items-center justify-between gap-3 border-t border-line pt-5 text-sm">
        <span className="min-w-0 truncate text-muted">
          Signed in as <b className="font-semibold text-ink">{me.email}</b>
        </span>
        <Button variant="ghost" size="sm" icon="logout" onClick={() => void logout()} disabled={pending}>
          Log out
        </Button>
      </div>
    </>
  );
}

/** The session couldn't be checked (network or server failure). */
export function SessionUnavailable({ onRetry }: { onRetry: () => void }) {
  useAuthFramePlain();
  return (
    <>
      <AuthHeading title="Serveflow couldn't be reached" />
      <FormAlert tone="error">Check your connection and try again. Nothing has been changed.</FormAlert>
      <Button variant="outline" icon="refresh" size="lg" block onClick={onRetry} className="mt-5">
        Try again
      </Button>
    </>
  );
}
