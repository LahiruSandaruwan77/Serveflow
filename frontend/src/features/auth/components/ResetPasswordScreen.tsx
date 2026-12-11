"use client";

import { useRef, useState, type ChangeEvent, type FormEvent } from "react";

import { useRouter } from "next/navigation";

import { Button, ButtonLink } from "@/components/ui/Button";
import { PasswordField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { Icon } from "@/components/ui/Icon";
import { ApiError } from "@/lib/api/client";
import { errorMessage, fieldErrors, messageForCode } from "@/lib/api/problem";

import { resetPassword } from "../api";
import { validatePasswords, type PasswordErrors } from "../password";
import { useAuthFramePlain } from "./AuthFrame";
import { AuthHeading } from "./AuthLayout";

/*
 * `/reset-password/{token}` (FR-075): a staff member sets a new password with the link their
 * manager shared. New, follows design/demo-ui AUTH-01 inside `AuthFrame`. Public and anonymous;
 * it never logs anyone in. The token stays in the URL and this component's props only.
 */

const fields = ["newPassword", "confirmPassword"] as const;
type Field = (typeof fields)[number];
type Values = Record<Field, string>;

export function ResetPasswordScreen({ token }: { token: string }) {
  useAuthFramePlain();
  const router = useRouter();
  const [values, setValues] = useState<Values>({ newPassword: "", confirmPassword: "" });
  const [errors, setErrors] = useState<PasswordErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const [linkInvalid, setLinkInvalid] = useState(false);
  const formRef = useRef<HTMLFormElement>(null);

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
      await resetPassword(token, values.newPassword);
      setValues({ newPassword: "", confirmPassword: "" });
      router.replace("/login?notice=password-reset");
    } catch (error) {
      setPending(false);
      if (error instanceof ApiError && error.code === "RESET_LINK_INVALID") {
        setValues({ newPassword: "", confirmPassword: "" });
        setLinkInvalid(true);
        return;
      }
      const server: PasswordErrors = fieldErrors(error, (path) => (path === "newPassword" ? path : undefined));
      setErrors(server);
      if (server.newPassword) focusFirst(server);
      else setFormError(errorMessage(error));
    }
  }

  if (linkInvalid) {
    return (
      <div className="text-center" role="status">
        <i className="mx-auto mb-5 grid h-14 w-14 place-items-center rounded-2xl bg-[#fef3c7] text-warning">
          <Icon name="clock" size={24} />
        </i>
        <h1 className="text-[22px] font-bold tracking-[-0.02em]">This link can&apos;t be used</h1>
        <p className="mx-auto mt-2 max-w-sm text-[15px] leading-relaxed text-muted">
          {messageForCode("RESET_LINK_INVALID")}
        </p>
        <div className="mt-7 flex justify-center">
          <ButtonLink href="/login" variant="primary">
            Go to login
          </ButtonLink>
        </div>
      </div>
    );
  }

  return (
    <>
      <AuthHeading title="Set a new password" />
      <form ref={formRef} onSubmit={submit} noValidate className="sf-stagger flex flex-col gap-4">
        <FormAlert tone="error">{formError}</FormAlert>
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
        <p className="text-[13px] text-muted">This signs you out everywhere. You&apos;ll log in with the new password.</p>
        <Button type="submit" size="lg" block pending={pending} pendingLabel="Saving password…" className="mt-2">
          Save new password
        </Button>
      </form>
    </>
  );
}
