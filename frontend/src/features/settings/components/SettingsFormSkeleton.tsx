import { Skeleton } from "@/components/ui/Skeleton";

/**
 * Loading state for a settings form page: cards of labelled fields and the save button. New,
 * follows design/demo-ui `.card-skeleton`.
 */
export function SettingsFormSkeleton({ label = "Loading settings" }: { label?: string }) {
  return (
    <div role="status" aria-label={label} className="flex max-w-3xl flex-col gap-5">
      {[2, 2].map((count, i) => (
        <div key={i} className="rounded-2xl border border-line bg-white p-5 shadow-card sm:p-6">
          <Skeleton className="mb-5 h-5 w-32" />
          <div className="grid grid-cols-1 gap-x-4 gap-y-5 sm:grid-cols-2">
            {Array.from({ length: count }, (_, j) => (
              <div key={j} className="flex flex-col gap-2">
                <Skeleton className="h-3.5 w-24" />
                <Skeleton className="h-11 w-full rounded-control" />
              </div>
            ))}
          </div>
        </div>
      ))}
      <div className="flex justify-end">
        <Skeleton className="h-11 w-full rounded-control sm:w-36" />
      </div>
    </div>
  );
}
