import Link from "next/link";

import { FormAlert } from "@/components/ui/FormAlert";

import { changePasswordHref } from "../landing";

/**
 * Shown while `/me` reports `mustChangePassword` (temporary password) on a screen that doesn't
 * redirect by itself. Pages that need the tenant send the user to the change page (FR-071).
 */
export function MustChangePasswordNotice({ className, next }: { className?: string; next?: string | null }) {
  return (
    <FormAlert tone="warning" title="You're using a temporary password" className={className}>
      Set your own password before you continue.{" "}
      <Link
        href={changePasswordHref(next)}
        className="rounded font-semibold text-brand underline-offset-4 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-accent"
      >
        Change password
      </Link>
    </FormAlert>
  );
}
