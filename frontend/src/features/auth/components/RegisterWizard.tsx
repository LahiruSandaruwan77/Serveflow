"use client";

import { useEffect, useMemo, useRef, useState, type FormEvent, type ReactNode } from "react";

import Link from "next/link";
import { useRouter } from "next/navigation";

import { Button } from "@/components/ui/Button";
import { PasswordField, SelectField, TextAreaField, TextField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { Logo } from "@/components/ui/Logo";
import { ApiError } from "@/lib/api/client";
import { errorMessage, fieldErrors } from "@/lib/api/problem";
import { cn } from "@/lib/cn";
import { percentToRate, validatePercent } from "@/lib/rates";

import { useAuth } from "../AuthProvider";
import { registerBusiness, type RegisterBusinessRequest } from "../api";
import { AuthCard, AuthPage } from "./AuthLayout";
import { Stepper } from "./Stepper";

/*
 * `/register` (UC-01, FR-009). Four steps in the pattern of design/demo-ui AUTH-04 ("Set up your
 * first branch"): owner → business → restaurant → first branch. One request at the end; on
 * success the user is logged in with the same credentials and sent to the new dashboard.
 */

const fields = [
  "owner.fullName",
  "owner.email",
  "owner.password",
  "owner.phone",
  "business.name",
  "business.currencyCode",
  "business.timezone",
  "restaurant.name",
  "restaurant.description",
  "branch.name",
  "branch.code",
  "branch.address",
  "branch.phone",
  "branch.serviceChargeRate",
  "branch.taxRate",
] as const;
type Field = (typeof fields)[number];
type Values = Record<Field, string>;
type Errors = Partial<Record<Field, string>>;

const steps = [
  { key: "owner", label: "Owner", title: "Create your owner account", description: "You'll use this to sign in and manage your business." },
  { key: "business", label: "Business", title: "Tell us about your business", description: "Your business is the account that holds your restaurants, staff and reports." },
  { key: "restaurant", label: "Restaurant", title: "Add your restaurant", description: "The brand customers see on menus and receipts." },
  { key: "branch", label: "First branch", title: "Set up your first branch", description: "Configure the location customers will order from." },
] as const;

const stepOf = (field: string) => Math.max(0, steps.findIndex((s) => field.startsWith(`${s.key}.`)));

const initialValues: Values = {
  "owner.fullName": "",
  "owner.email": "",
  "owner.password": "",
  "owner.phone": "",
  "business.name": "",
  "business.currencyCode": "LKR",
  "business.timezone": "Asia/Colombo",
  "restaurant.name": "",
  "restaurant.description": "",
  "branch.name": "",
  "branch.code": "",
  "branch.address": "",
  "branch.phone": "",
  "branch.serviceChargeRate": "",
  "branch.taxRate": "",
};

const CURRENCIES = [
  ["LKR", "LKR — Sri Lankan rupee"],
  ["USD", "USD — US dollar"],
  ["EUR", "EUR — Euro"],
  ["GBP", "GBP — British pound"],
  ["INR", "INR — Indian rupee"],
  ["AUD", "AUD — Australian dollar"],
] as const;

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const BRANCH_CODE = /^[A-Z0-9-]{2,20}$/;
const utf8Bytes = (s: string) => new TextEncoder().encode(s).length;
const blankToNull = (s: string) => (s.trim() ? s.trim() : null);

function validateStep(step: number, v: Values): Errors {
  const e: Errors = {};
  const required = (field: Field, message: string) => {
    if (!v[field].trim()) e[field] = message;
  };
  const max = (field: Field, n: number) => {
    if (v[field].trim().length > n) e[field] = `Use ${n} characters or fewer.`;
  };
  if (step === 0) {
    required("owner.fullName", "Enter your full name.");
    max("owner.fullName", 150);
    if (!v["owner.email"].trim()) e["owner.email"] = "Enter your email address.";
    else if (!EMAIL_PATTERN.test(v["owner.email"].trim())) e["owner.email"] = "Enter an email like name@restaurant.lk.";
    if (v["owner.password"].length < 8) e["owner.password"] = "Use at least 8 characters.";
    else if (utf8Bytes(v["owner.password"]) > 72) e["owner.password"] = "This password is too long. Use a shorter one.";
    max("owner.phone", 30);
  }
  if (step === 1) {
    required("business.name", "Enter your business name.");
    max("business.name", 150);
  }
  if (step === 2) {
    required("restaurant.name", "Enter your restaurant name.");
    max("restaurant.name", 150);
    max("restaurant.description", 2000);
  }
  if (step === 3) {
    required("branch.name", "Enter a branch name.");
    max("branch.name", 150);
    if (!v["branch.code"].trim()) e["branch.code"] = "Enter a branch code.";
    else if (!BRANCH_CODE.test(v["branch.code"].trim())) {
      e["branch.code"] = "Use 2–20 letters, numbers or hyphens, e.g. CMB-01.";
    }
    max("branch.address", 300);
    max("branch.phone", 30);
    const sc = validatePercent(v["branch.serviceChargeRate"]);
    if (sc) e["branch.serviceChargeRate"] = sc;
    const tax = validatePercent(v["branch.taxRate"]);
    if (tax) e["branch.taxRate"] = tax;
  }
  return e;
}

function toRequest(v: Values): RegisterBusinessRequest {
  return {
    owner: {
      fullName: v["owner.fullName"].trim(),
      email: v["owner.email"].trim(),
      password: v["owner.password"],
      phone: blankToNull(v["owner.phone"]),
    },
    business: {
      name: v["business.name"].trim(),
      currencyCode: v["business.currencyCode"],
      timezone: v["business.timezone"],
    },
    restaurant: {
      name: v["restaurant.name"].trim(),
      description: blankToNull(v["restaurant.description"]),
    },
    branch: {
      name: v["branch.name"].trim(),
      code: v["branch.code"].trim().toUpperCase(),
      address: blankToNull(v["branch.address"]),
      phone: blankToNull(v["branch.phone"]),
      serviceChargeRate: percentToRate(v["branch.serviceChargeRate"]),
      taxRate: percentToRate(v["branch.taxRate"]),
    },
  };
}

function useTimeZones(): string[] {
  return useMemo(() => {
    try {
      const zones = Intl.supportedValuesOf("timeZone");
      return zones.includes("Asia/Colombo") ? zones : ["Asia/Colombo", ...zones];
    } catch {
      return ["Asia/Colombo"];
    }
  }, []);
}

export function RegisterWizard() {
  const router = useRouter();
  const { login } = useAuth();
  const timeZones = useTimeZones();
  const [step, setStepState] = useState(0);
  // Which side the next step slides in from; "none" on first paint (the page itself animates in).
  const [direction, setDirection] = useState<"none" | "forward" | "back">("none");
  const setStep = (next: number) => {
    setDirection(next >= step ? "forward" : "back");
    setStepState(next);
  };
  const [values, setValues] = useState<Values>(initialValues);
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const headingRef = useRef<HTMLHeadingElement>(null);
  const formRef = useRef<HTMLFormElement>(null);
  const firstRender = useRef(true);

  // Move focus to the new step's heading so screen readers announce it; skip the first render.
  useEffect(() => {
    if (firstRender.current) {
      firstRender.current = false;
      return;
    }
    headingRef.current?.focus();
  }, [step]);

  const set = (field: Field) => (event: React.ChangeEvent<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>) => {
    const value = field === "branch.code" ? event.target.value.toUpperCase() : event.target.value;
    setValues((v) => ({ ...v, [field]: value }));
    if (errors[field]) setErrors((e) => ({ ...e, [field]: undefined }));
  };

  const prop = (field: Field) => ({
    name: field,
    value: values[field],
    onChange: set(field),
    error: errors[field],
  });

  const focusFirstInvalid = (found: Errors) => {
    const first = fields.find((f) => found[f]);
    if (first) requestAnimationFrame(() => formRef.current?.querySelector<HTMLElement>(`[name="${first}"]`)?.focus());
  };

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (pending) return;
    setFormError(null);
    const found = validateStep(step, values);
    setErrors(found);
    if (Object.keys(found).length > 0) return focusFirstInvalid(found);

    if (step < steps.length - 1) {
      // Most single-location businesses use the same name for the restaurant.
      if (step === 1 && !values["restaurant.name"].trim()) {
        setValues((v) => ({ ...v, "restaurant.name": v["business.name"].trim() }));
      }
      setStep(step + 1);
      return;
    }

    setPending(true);
    let tenantId: string;
    try {
      ({ tenantId } = await registerBusiness(toRequest(values)));
    } catch (error) {
      let serverErrors = fieldErrors(error) as Errors;
      if (error instanceof ApiError && error.code === "EMAIL_TAKEN") {
        serverErrors = { "owner.email": errorMessage(error) };
      }
      const firstField = fields.find((f) => serverErrors[f]);
      setErrors(serverErrors);
      if (firstField) {
        setStep(stepOf(firstField));
        focusFirstInvalid(serverErrors);
      } else {
        setFormError(errorMessage(error));
      }
      setPending(false);
      return;
    }

    try {
      await login(values["owner.email"].trim(), values["owner.password"]);
      router.replace(`/t/${tenantId}`);
    } catch {
      // The business exists; only the automatic sign-in failed.
      router.replace(`/login?next=${encodeURIComponent(`/t/${tenantId}`)}`);
    }
  }

  const current = steps[step];
  const isLast = step === steps.length - 1;

  return (
    <AuthPage wide>
      <AuthCard width="lg">
        <div className="mb-9 flex items-center justify-between gap-4">
          <Logo />
          <p className="hidden text-sm text-muted sm:block">
            Have an account?{" "}
            <Link href="/login" className="font-semibold text-brand hover:underline">
              Log in
            </Link>
          </p>
        </div>

        <Stepper steps={steps.map((s) => s.label)} current={step} />

        <div key={`head-${step}`} className="sf-step-enter" data-direction={direction}>
        <h1
          ref={headingRef}
          tabIndex={-1}
          className="mt-8 text-[24px] font-bold leading-tight tracking-[-0.025em] outline-none sm:text-[26px]"
        >
          {current.title}
        </h1>
        <p className="mt-1.5 text-[15px] text-muted">{current.description}</p>
        </div>

        <form ref={formRef} onSubmit={submit} noValidate className="mt-7">
          <FormAlert tone="error" className="mb-5">
            {formError}
          </FormAlert>

          <div key={`fields-${step}`} className="sf-step-enter" data-direction={direction}>
          {step === 0 && (
            <Grid>
              <TextField label="Full name" autoComplete="name" required {...prop("owner.fullName")} containerClassName="sm:col-span-2" />
              <TextField
                label="Email address"
                type="email"
                autoComplete="email"
                inputMode="email"
                autoCapitalize="none"
                spellCheck={false}
                placeholder="you@restaurant.lk"
                required
                {...prop("owner.email")}
              />
              <TextField label="Phone" type="tel" autoComplete="tel" inputMode="tel" placeholder="+94 77 123 4567" helper="Optional" {...prop("owner.phone")} />
              <PasswordField
                label="Password"
                autoComplete="new-password"
                helper="At least 8 characters."
                required
                {...prop("owner.password")}
                containerClassName="sm:col-span-2"
              />
            </Grid>
          )}

          {step === 1 && (
            <Grid>
              <TextField label="Business name" autoComplete="organization" placeholder="FoodHub Group" required {...prop("business.name")} containerClassName="sm:col-span-2" />
              <SelectField label="Currency" helper="Prices and reports use this currency." {...prop("business.currencyCode")}>
                {CURRENCIES.map(([code, name]) => (
                  <option key={code} value={code}>
                    {name}
                  </option>
                ))}
              </SelectField>
              <SelectField label="Time zone" helper="Sets each business day and report." {...prop("business.timezone")}>
                {timeZones.map((zone) => (
                  <option key={zone} value={zone}>
                    {zone.replaceAll("_", " ")}
                  </option>
                ))}
              </SelectField>
            </Grid>
          )}

          {step === 2 && (
            <Grid>
              <TextField label="Restaurant name" placeholder="Burger House" required {...prop("restaurant.name")} containerClassName="sm:col-span-2" />
              <TextAreaField label="Description" helper="Optional. A short line about your food." rows={3} maxLength={2000} {...prop("restaurant.description")} containerClassName="sm:col-span-2" />
            </Grid>
          )}

          {step === 3 && (
            <Grid>
              <TextField label="Branch name" placeholder="Colombo" required {...prop("branch.name")} />
              <TextField
                label="Branch code"
                placeholder="CMB-01"
                helper="2–20 letters, numbers or hyphens."
                autoCapitalize="characters"
                spellCheck={false}
                maxLength={20}
                required
                {...prop("branch.code")}
              />
              <TextField label="Address" autoComplete="street-address" placeholder="42 Galle Road, Colombo 03" helper="Optional" {...prop("branch.address")} containerClassName="sm:col-span-2" />
              <TextField label="Branch phone" type="tel" inputMode="tel" helper="Optional" {...prop("branch.phone")} containerClassName="sm:col-span-2" />
              <TextField label="Service charge" inputMode="decimal" placeholder="10" suffix="%" helper="Leave blank for 0%." {...prop("branch.serviceChargeRate")} />
              <TextField label="Tax rate" inputMode="decimal" placeholder="18" suffix="%" helper="Leave blank for 0%." {...prop("branch.taxRate")} />
            </Grid>
          )}

          </div>

          <div className="mt-9 flex flex-col-reverse gap-2.5 border-t border-line pt-6 sm:flex-row sm:items-center sm:justify-end">
            {step > 0 ? (
              <Button variant="ghost" icon="arrowLeft" onClick={() => setStep(step - 1)} disabled={pending}>
                Back
              </Button>
            ) : (
              <p className="text-center text-sm text-muted sm:hidden">
                Have an account?{" "}
                <Link href="/login" className="font-semibold text-brand">
                  Log in
                </Link>
              </p>
            )}
            <Button type="submit" pending={pending} pendingLabel="Creating your business…" className="sm:min-w-40">
              {isLast ? "Create business" : "Continue"}
            </Button>
          </div>
        </form>
      </AuthCard>
    </AuthPage>
  );
}

function Grid({ children }: { children: ReactNode }) {
  return <div className={cn("grid grid-cols-1 gap-x-4 gap-y-5 sm:grid-cols-2")}>{children}</div>;
}
