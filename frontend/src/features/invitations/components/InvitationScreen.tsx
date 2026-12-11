"use client";

import { useCallback, useEffect, useRef, useState, type ChangeEvent, type FormEvent } from "react";

import { useRouter } from "next/navigation";

import { Button, ButtonLink } from "@/components/ui/Button";
import { PasswordField, TextField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { Icon } from "@/components/ui/Icon";
import { Skeleton } from "@/components/ui/Skeleton";
import { useAuth } from "@/features/auth/AuthProvider";
import { useAuthFramePlain } from "@/features/auth/components/AuthFrame";
import { AuthHeading } from "@/features/auth/components/AuthLayout";
import { landingFor } from "@/features/auth/landing";
import { validatePasswords } from "@/features/auth/password";
import { roleLabels } from "@/features/auth/types";
import { ApiError } from "@/lib/api/client";
import { errorMessage, fieldErrors, messageForCode } from "@/lib/api/problem";
import { cn } from "@/lib/cn";
import { formatDateTime } from "@/lib/timezone";

import { acceptAsNewAccount, acceptAsSignedInUser, previewInvitation } from "../api";
import { chooseInvitationStep, invitationAuth, invitationProblem, type InvitationProblem } from "../steps";
import type { InvitationPreview } from "../types";

/*
 * `/invitations/{token}` (FR-074, BR-036, UC-10). New, follows design/demo-ui AUTH-01 (form) and
 * AUTH-06 (workspace card) inside `AuthFrame`; "Invitation acceptance" and "Expired invitation"
 * are listed on the Auth board but not drawn. The token comes from the URL path and is only passed
 * to the API: it is never shown, logged, stored or put in a message.
 */

type Load =
  | { state: "loading" }
  | { state: "ready"; preview: InvitationPreview }
  | { state: "problem"; code: string; problem: InvitationProblem }
  | { state: "error"; message: string };

const toLoad = (error: unknown): Load => {
  const code = error instanceof ApiError ? error.code : undefined;
  const problem = invitationProblem(code);
  return problem && code ? { state: "problem", code, problem } : { state: "error", message: errorMessage(error) };
};

export function InvitationScreen({ token }: { token: string }) {
  useAuthFramePlain();
  const [load, setLoad] = useState<Load>({ state: "loading" });

  const fetchPreview = useCallback(
    () =>
      previewInvitation(token).then(
        (preview) => setLoad({ state: "ready", preview }),
        (error: unknown) => setLoad(toLoad(error)),
      ),
    [token],
  );

  useEffect(() => {
    void fetchPreview();
  }, [fetchPreview]);

  if (load.state === "loading") return <InvitationSkeleton />;
  const restart = () => {
    setLoad({ state: "loading" });
    void fetchPreview();
  };

  if (load.state === "problem") return <ProblemView code={load.code} problem={load.problem} onRestart={restart} />;
  if (load.state === "error") {
    return (
      <>
        <AuthHeading title="The invitation couldn't be loaded" />
        <FormAlert tone="error">{load.message}</FormAlert>
        <Button
          variant="outline"
          icon="refresh"
          size="lg"
          block
          className="mt-5"
          onClick={restart}
        >
          Try again
        </Button>
      </>
    );
  }
  return <InvitationSteps token={token} preview={load.preview} onProblem={(error) => setLoad(toLoad(error))} />;
}

function InvitationSteps({
  token,
  preview,
  onProblem,
}: {
  token: string;
  preview: InvitationPreview;
  onProblem: (error: unknown) => void;
}) {
  const { status, me } = useAuth();
  const [loginRequired, setLoginRequired] = useState(false);
  const step = chooseInvitationStep(preview, invitationAuth(status, me), loginRequired);

  if (step === "loading") return <InvitationSkeleton />;

  return (
    <>
      <AuthHeading title="You're invited" />
      <InvitationSummary preview={preview} />
      <div className="mt-6">
        {step === "create-account" && (
          <NewAccountForm
            token={token}
            preview={preview}
            onLoginRequired={() => setLoginRequired(true)}
            onProblem={onProblem}
          />
        )}
        {step === "log-in-to-join" && <LogInToJoin token={token} />}
        {step === "join" && me && <JoinAsSignedIn token={token} preview={preview} onProblem={onProblem} />}
        {step === "wrong-account" && me && <WrongAccount invitedEmail={preview.email} yourEmail={me.email} />}
      </div>
    </>
  );
}

/** "{tenant} invited you as {role}", the invited email and the expiry (viewer's time zone). */
function InvitationSummary({ preview }: { preview: InvitationPreview }) {
  return (
    <section aria-label="Invitation" className="rounded-[14px] border border-line bg-surface-2 p-4">
      <p className="text-[15px] font-semibold leading-snug text-ink">
        <span className="break-words">{preview.tenantName}</span> invited you as {roleLabels[preview.role]}
      </p>
      <dl className="mt-3 grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm">
        <dt className="text-muted">Email</dt>
        <dd className="min-w-0 break-all font-medium text-ink">{preview.email}</dd>
        <dt className="text-muted">Expires</dt>
        <dd className="text-ink">
          <time dateTime={preview.expiresAt}>{formatDateTime(preview.expiresAt)}</time>
        </dd>
      </dl>
    </section>
  );
}

const newAccountFields = ["fullName", "phone", "newPassword", "confirmPassword"] as const;
type NewAccountField = (typeof newAccountFields)[number];
type NewAccountValues = Record<NewAccountField, string>;
type NewAccountErrors = Partial<Record<NewAccountField, string>>;

const EMPTY_ACCOUNT: NewAccountValues = { fullName: "", phone: "", newPassword: "", confirmPassword: "" };

function validateNewAccount(values: NewAccountValues): NewAccountErrors {
  const errors: NewAccountErrors = {};
  const name = values.fullName.trim();
  if (!name) errors.fullName = "Enter your full name.";
  else if (name.length > 150) errors.fullName = "Use 150 characters or fewer.";
  if (values.phone.trim().length > 30) errors.phone = "Use 30 characters or fewer.";
  return { ...errors, ...validatePasswords(values) };
}

function NewAccountForm({
  token,
  preview,
  onLoginRequired,
  onProblem,
}: {
  token: string;
  preview: InvitationPreview;
  onLoginRequired: () => void;
  onProblem: (error: unknown) => void;
}) {
  const router = useRouter();
  const [values, setValues] = useState<NewAccountValues>(EMPTY_ACCOUNT);
  const [errors, setErrors] = useState<NewAccountErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const formRef = useRef<HTMLFormElement>(null);

  const update = (field: NewAccountField) => (event: ChangeEvent<HTMLInputElement>) => {
    setValues((v) => ({ ...v, [field]: event.target.value }));
    if (errors[field]) setErrors((e) => ({ ...e, [field]: undefined }));
  };

  const focusFirst = (found: NewAccountErrors) => {
    const first = newAccountFields.find((f) => found[f]);
    if (first) formRef.current?.querySelector<HTMLElement>(`[name="${first}"]`)?.focus();
  };

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (pending) return;
    setFormError(null);
    const found = validateNewAccount(values);
    setErrors(found);
    if (Object.keys(found).length) return focusFirst(found);

    setPending(true);
    try {
      await acceptAsNewAccount(token, {
        fullName: values.fullName.trim(),
        password: values.newPassword,
        phone: values.phone.trim() || null,
      });
      setValues(EMPTY_ACCOUNT);
      router.replace("/login?notice=joined");
    } catch (error) {
      setPending(false);
      const code = error instanceof ApiError ? error.code : undefined;
      if (code === "ACCOUNT_EXISTS_LOGIN_REQUIRED") {
        // Not a failure: the email got an account after the preview loaded. Log in to join.
        setValues(EMPTY_ACCOUNT);
        return onLoginRequired();
      }
      if (invitationProblem(code)) return onProblem(error);
      const server: NewAccountErrors = fieldErrors(error, (path) =>
        path === "password" ? "newPassword" : path === "fullName" || path === "phone" ? path : undefined,
      );
      const known = newAccountFields.filter((f) => server[f]);
      setErrors(server);
      if (known.length) focusFirst(server);
      else setFormError(errorMessage(error));
    }
  }

  return (
    <form ref={formRef} onSubmit={submit} noValidate className="sf-stagger flex flex-col gap-4">
      <FormAlert tone="error">{formError}</FormAlert>
      <input type="email" name="username" autoComplete="username" value={preview.email} readOnly hidden />
      <TextField
        label="Full name"
        name="fullName"
        autoComplete="name"
        value={values.fullName}
        onChange={update("fullName")}
        error={errors.fullName}
        maxLength={150}
        required
      />
      <TextField
        label="Phone (optional)"
        name="phone"
        type="tel"
        autoComplete="tel"
        inputMode="tel"
        value={values.phone}
        onChange={update("phone")}
        error={errors.phone}
        maxLength={30}
      />
      <PasswordField
        label="Password"
        name="newPassword"
        autoComplete="new-password"
        helper="At least 8 characters."
        value={values.newPassword}
        onChange={update("newPassword")}
        error={errors.newPassword}
        required
      />
      <PasswordField
        label="Confirm password"
        name="confirmPassword"
        autoComplete="new-password"
        value={values.confirmPassword}
        onChange={update("confirmPassword")}
        error={errors.confirmPassword}
        required
      />
      <Button type="submit" size="lg" block pending={pending} pendingLabel="Joining…" className="mt-2">
        Create account and join
      </Button>
    </form>
  );
}

function LogInToJoin({ token }: { token: string }) {
  // The token travels in `?next=` to /login and back; both pages send no Referer.
  const href = `/login?next=${encodeURIComponent(`/invitations/${token}`)}`;
  return (
    <div className="flex flex-col gap-4">
      <FormAlert tone="info">{messageForCode("ACCOUNT_EXISTS_LOGIN_REQUIRED")}</FormAlert>
      <ButtonLink href={href} size="lg" block icon="arrow">
        Log in to join
      </ButtonLink>
    </div>
  );
}

function JoinAsSignedIn({
  token,
  preview,
  onProblem,
}: {
  token: string;
  preview: InvitationPreview;
  onProblem: (error: unknown) => void;
}) {
  const { me, reloadMe } = useAuth();
  const router = useRouter();
  const [pending, setPending] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  async function join() {
    if (pending) return;
    setPending(true);
    setFormError(null);
    try {
      const { tenantId } = await acceptAsSignedInUser(token);
      try {
        await reloadMe();
      } catch {
        // The membership exists; the dashboard reloads /me if it needs to.
      }
      router.replace(`/t/${tenantId}`);
    } catch (error) {
      setPending(false);
      const code = error instanceof ApiError ? error.code : undefined;
      if (invitationProblem(code)) return onProblem(error);
      // A 401 here means the session ended; the page then shows "log in to join".
      setFormError(errorMessage(error));
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <FormAlert tone="error">{formError}</FormAlert>
      <p className="text-sm text-muted">
        You&apos;re signed in as <b className="break-all font-semibold text-ink">{me?.email}</b>.
      </p>
      <Button size="lg" block pending={pending} pendingLabel="Joining…" onClick={() => void join()}>
        Join {preview.tenantName}
      </Button>
    </div>
  );
}

function WrongAccount({ invitedEmail, yourEmail }: { invitedEmail: string; yourEmail: string }) {
  const { logout } = useAuth();
  const [pending, setPending] = useState(false);
  return (
    <div className="flex flex-col gap-4">
      <FormAlert tone="warning" title="You're signed in with another account">
        This invitation is for <b className="break-all text-ink">{invitedEmail}</b>. You&apos;re signed in as{" "}
        <b className="break-all text-ink">{yourEmail}</b>.
      </FormAlert>
      <Button
        size="lg"
        block
        icon="logout"
        pending={pending}
        pendingLabel="Logging out…"
        onClick={() => {
          setPending(true);
          // Stays on this page, which then shows the step for the invited email.
          void logout({ stay: true });
        }}
      >
        Log out and continue
      </Button>
    </div>
  );
}

/** An error that ends the flow: what happened, in plain words, and what to do next. */
function ProblemView({
  code,
  problem,
  onRestart,
}: {
  code: string;
  problem: InvitationProblem;
  /** Loads the invitation again, e.g. after logging out of the wrong account. */
  onRestart: () => void;
}) {
  const { status, me, logout } = useAuth();
  const tones = {
    brand: "bg-brand-subtle text-brand",
    warning: "bg-[#fef3c7] text-warning",
    error: "bg-[#fee2e2] text-error",
  };
  const dashboard = me ? landingFor(me) : null;
  const dashboardHref = dashboard?.kind === "redirect" ? dashboard.href : "/login";

  return (
    <div className="text-center" role="status">
      <i className={cn("mx-auto mb-5 grid h-14 w-14 place-items-center rounded-2xl", tones[problem.tone])}>
        <Icon name={problem.icon} size={24} />
      </i>
      <h1 className="text-[22px] font-bold tracking-[-0.02em]">{problem.title}</h1>
      <p className="mx-auto mt-2 max-w-sm text-[15px] leading-relaxed text-muted">
        {messageForCode(code, "invitation-accept")}
      </p>
      <div className="mt-7 flex flex-col gap-2.5 sm:flex-row sm:justify-center">
        {problem.action === "dashboard" && status === "authenticated" && (
          <ButtonLink href={dashboardHref} icon="arrow">
            Open your dashboard
          </ButtonLink>
        )}
        {problem.action === "log-out" && status === "authenticated" && (
          <Button icon="logout" onClick={() => void logout({ stay: true }).then(onRestart)}>
            Log out and continue
          </Button>
        )}
        {status !== "authenticated" && (
          <ButtonLink href="/login" variant="outline">
            Go to login
          </ButtonLink>
        )}
      </div>
    </div>
  );
}

/** The summary card and a form, in skeleton blocks, so the real step appears in place. */
function InvitationSkeleton() {
  return (
    <div role="status" aria-label="Loading the invitation">
      <Skeleton className="mb-7 h-8 w-44 rounded-lg" />
      <Skeleton className="h-[104px] w-full rounded-[14px]" />
      <div className="mt-6 flex flex-col gap-4">
        {Array.from({ length: 2 }, (_, i) => (
          <div key={i} className="flex flex-col gap-2">
            <Skeleton className="h-3.5 w-24" />
            <Skeleton className="h-12 w-full rounded-control" />
          </div>
        ))}
        <Skeleton className="mt-2 h-12 w-full rounded-control" />
      </div>
    </div>
  );
}
