import { FormAlert } from "@/components/ui/FormAlert";

/**
 * Shown while `/me` reports `mustChangePassword` (temporary password). The forced change flow is
 * FR-071 in M2; until then this is a notice only.
 */
export function MustChangePasswordNotice({ className }: { className?: string }) {
  return (
    <FormAlert tone="warning" title="You're using a temporary password" className={className}>
      You&apos;ll be asked to set your own password when password changes become available.
    </FormAlert>
  );
}
