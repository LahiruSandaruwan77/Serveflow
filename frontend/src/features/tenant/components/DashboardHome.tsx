"use client";

import Link from "next/link";

import { ButtonLink } from "@/components/ui/Button";
import { Icon, type IconName } from "@/components/ui/Icon";
import { PageHeader } from "@/components/ui/PageHeader";
import { StateCard } from "@/components/ui/StateCard";
import { membershipScope } from "@/features/auth/components/WorkspacePicker";
import { roleLabels } from "@/features/auth/types";
import { cn } from "@/lib/cn";

import { useTenant } from "../TenantContext";

/*
 * Dashboard home for M1. After registration it shows the next steps from UC-01 (review the branch,
 * add the menu, add tables). Sales and order widgets (FR-061) arrive with orders; until then the
 * "No orders yet" empty state from design/demo-ui `DashboardStates` stands in for them.
 */

type Step = { title: string; body: string; icon: IconName; state: "done" | "todo" | "soon"; href?: string };

export function DashboardHome() {
  const { tenantId, membership, me } = useTenant();
  const firstName = me.fullName.trim().split(/\s+/)[0] || me.fullName;
  const manages = membership.role === "OWNER" || membership.role === "MANAGER";

  const steps: Step[] = [
    {
      title: "Business registered",
      body: "Your business, restaurant and first branch are set up.",
      icon: "check",
      state: "done",
    },
    {
      title: "Review your branches",
      body: "Check branch codes, tax and service charge before taking orders.",
      icon: "store",
      state: "todo",
      href: `/t/${tenantId}/branches`,
    },
    {
      title: "Add menu items",
      body: "Categories, items, modifiers and branch prices.",
      icon: "layers",
      state: "soon",
    },
    {
      title: "Add tables and QR codes",
      body: "Print a QR code for each table so guests can order.",
      icon: "grid",
      state: "soon",
    },
  ];

  return (
    <>
      <PageHeader
        title={`Welcome, ${firstName}`}
        description={
          <>
            {membership.tenantName} · {roleLabels[membership.role]} · {membershipScope(membership)}
          </>
        }
      />

      {manages ? (
        <div className="grid gap-4 lg:grid-cols-[1.35fr_1fr]">
          <section aria-labelledby="setup-heading" className="rounded-2xl border border-line bg-white p-5 shadow-card sm:p-6">
            <div className="flex items-start justify-between gap-3">
              <div>
                <h2 id="setup-heading" className="text-lg font-bold tracking-[-0.015em]">
                  Get ready for your first order
                </h2>
                <p className="mt-1 text-sm text-muted">A few steps before guests can order.</p>
              </div>
              <span className="shrink-0 rounded-full bg-brand-subtle px-2.5 py-1 text-xs font-bold text-brand">
                1 of {steps.length} done
              </span>
            </div>
            <ol className="mt-5 flex flex-col gap-2">
              {steps.map((step) => (
                <li key={step.title}>
                  <SetupStep step={step} />
                </li>
              ))}
            </ol>
          </section>

          <StateCard
            icon="receipt"
            title="No orders yet"
            headingLevel={2}
            className="justify-center"
            footnote="Sales charts and order analytics will appear after the first order."
          >
            Set up the menu and dining tables, then open POS to create the first order.
          </StateCard>
        </div>
      ) : (
        <StateCard
          icon={membership.role === "CASHIER" ? "monitor" : "chef"}
          title="Your workspace is ready"
          headingLevel={2}
          actions={
            <ButtonLink href={`/t/${tenantId}/branches`} variant="outline" icon="store">
              View branches
            </ButtonLink>
          }
        >
          {membership.role === "CASHIER" ? "The point of sale" : "The kitchen display"} arrives in a later
          release. Until then you can see the branches you work at.
        </StateCard>
      )}
    </>
  );
}

function SetupStep({ step }: { step: Step }) {
  const content = (
    <>
      <i
        className={cn(
          "grid h-10 w-10 shrink-0 place-items-center rounded-xl",
          step.state === "done" && "bg-[#dcfce7] text-success",
          step.state === "todo" && "bg-brand-soft text-brand",
          step.state === "soon" && "bg-surface-2 text-[#94a3b8]",
        )}
      >
        <Icon name={step.icon} size={18} />
      </i>
      <span className="flex min-w-0 flex-1 flex-col">
        <b className={cn("text-[15px] font-semibold", step.state === "soon" ? "text-muted" : "text-ink")}>
          {step.title}
          {step.state === "done" && <span className="sr-only"> (done)</span>}
        </b>
        <small className="mt-0.5 text-[13px] leading-snug text-muted">{step.body}</small>
      </span>
      {step.state === "soon" && (
        <em className="shrink-0 rounded-full bg-surface-2 px-2 py-0.5 text-[10px] font-bold not-italic uppercase tracking-wide text-[#94a3b8]">
          Soon
        </em>
      )}
      {step.href && <Icon name="arrow" className="shrink-0 text-muted transition-transform group-hover:translate-x-0.5 group-hover:text-brand" />}
    </>
  );
  const box = "flex items-center gap-3 rounded-xl border p-3";
  return step.href ? (
    <Link
      href={step.href}
      className={cn(
        box,
        "group border-[#bfdbfe] bg-brand-subtle/60 transition-colors hover:border-[#93c5fd] hover:bg-brand-subtle focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30",
      )}
    >
      {content}
    </Link>
  ) : (
    <div className={cn(box, "border-line bg-white")}>{content}</div>
  );
}
