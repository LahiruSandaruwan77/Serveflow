import { Skeleton } from "@/components/ui/Skeleton";

/**
 * Loading state for the branch settings page: back link, title, then the settings cards with
 * their fields. New, follows design/demo-ui `.card-skeleton`.
 */
export function BranchSettingsSkeleton() {
  return (
    <div role="status" aria-label="Loading branch settings">
      <Skeleton className="mb-4 h-5 w-28" />
      <Skeleton className="mb-3 h-8 w-56 rounded-lg" />
      <Skeleton className="mb-5 h-3.5 w-20" />
      <div className="flex max-w-3xl flex-col gap-5">
        {[4, 6].map((fields, i) => (
          <div key={i} className="rounded-2xl border border-line bg-white p-5 shadow-card sm:p-6">
            <Skeleton className="mb-5 h-5 w-40" />
            <div className="grid grid-cols-1 gap-x-4 gap-y-5 sm:grid-cols-2">
              {Array.from({ length: fields }, (_, j) => (
                <div key={j} className="flex flex-col gap-2">
                  <Skeleton className="h-3.5 w-24" />
                  <Skeleton className="h-11 w-full rounded-control" />
                </div>
              ))}
            </div>
            <div className="mt-6 flex justify-end">
              <Skeleton className="h-11 w-full rounded-control sm:w-44" />
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
