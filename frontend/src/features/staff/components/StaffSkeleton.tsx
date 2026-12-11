import { Skeleton } from "@/components/ui/Skeleton";

/**
 * Loading state for the staff page: tabs, filters, then card rows on phones and the table from
 * 768px. New, follows design/demo-ui `.table-skeleton` and `.card-skeleton`.
 */
export function StaffSkeleton() {
  return (
    <div role="status" aria-label="Loading staff">
      <div className="mb-5 hidden justify-end desk:flex">
        <Skeleton className="h-11 w-36 rounded-control" />
      </div>
      <div className="mb-5 flex gap-6 border-b border-line pb-3">
        <Skeleton className="h-4 w-20" />
        <Skeleton className="h-4 w-24" />
      </div>
      <StaffListSkeleton />
    </div>
  );
}

/** The list part alone, while a tab, filter or page loads. */
export function StaffListSkeleton({ filters = 3 }: { filters?: number }) {
  return (
    <div role="status" aria-label="Loading list">
      <div className="mb-4 grid grid-cols-1 gap-3 sm:grid-cols-3">
        {Array.from({ length: filters }, (_, i) => (
          <Skeleton key={i} className="h-11 w-full rounded-control" />
        ))}
      </div>
      <div className="overflow-hidden rounded-[14px] border border-line bg-white shadow-card">
        <ul className="divide-y divide-[#edf2f7] md:hidden">
          {Array.from({ length: 3 }, (_, i) => (
            <li key={i} className="flex flex-col gap-3 px-4 py-5">
              <div className="flex items-center justify-between gap-3">
                <Skeleton className="h-4 w-2/5" />
                <Skeleton className="h-6 w-16 rounded-full" />
              </div>
              <Skeleton className="h-3.5 w-3/5" />
              <Skeleton className="h-3.5 w-1/3" />
            </li>
          ))}
        </ul>
        <div className="hidden md:block">
          <div className="flex h-10 items-center gap-6 bg-surface-2 px-4">
            <Skeleton className="h-3 w-24" />
            <Skeleton className="h-3 w-12" />
            <Skeleton className="h-3 w-16" />
            <Skeleton className="ml-auto h-3 w-14" />
          </div>
          {Array.from({ length: 5 }, (_, i) => (
            <div key={i} className="flex h-16 items-center gap-6 border-t border-[#edf2f7] px-4">
              <div className="flex w-1/4 flex-col gap-1.5">
                <Skeleton className="h-4 w-3/4" />
                <Skeleton className="h-3 w-full" />
              </div>
              <Skeleton className="h-3.5 w-16" />
              <Skeleton className="h-3.5 w-24" />
              <Skeleton className="h-6 w-16 rounded-full" />
              <Skeleton className="ml-auto h-9 w-28 rounded-control" />
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
