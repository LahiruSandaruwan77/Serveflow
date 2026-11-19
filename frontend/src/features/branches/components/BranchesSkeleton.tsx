import { Skeleton } from "@/components/ui/Skeleton";

/**
 * Loading state for the branches list, shaped like the real page: card rows on phones, the data
 * table from 768px. New, follows design/demo-ui `.table-skeleton` and `.card-skeleton`.
 * `withHeader` adds the "Add branch" button (when the whole page is loading).
 */
export function BranchesSkeleton({ withHeader = false }: { withHeader?: boolean }) {
  return (
    <div role="status" aria-label="Loading branches">
      {withHeader && (
        <div className="mb-5 hidden justify-end desk:flex">
          <Skeleton className="h-11 w-36 rounded-control" />
        </div>
      )}
      <div className="overflow-hidden rounded-[14px] border border-line bg-white shadow-card">
        {/* Phones and small tablets: grouped list rows. */}
        <ul className="divide-y divide-[#edf2f7] md:hidden">
          {Array.from({ length: 3 }, (_, i) => (
            <li key={i} className="flex flex-col gap-2 px-4 py-3.5">
              <div className="flex items-center justify-between gap-3">
                <Skeleton className="h-4 w-2/5" />
                <Skeleton className="h-6 w-16 rounded-full" />
              </div>
              <Skeleton className="h-3.5 w-3/4" />
              <Skeleton className="h-3.5 w-1/2" />
            </li>
          ))}
        </ul>

        {/* Tablet and desktop: table. */}
        <div className="hidden md:block">
          <div className="flex h-10 items-center gap-6 bg-surface-2 px-4">
            <Skeleton className="h-3 w-16" />
            <Skeleton className="h-3 w-12" />
            <Skeleton className="ml-auto h-3 w-24" />
            <Skeleton className="h-3 w-10" />
            <Skeleton className="h-3 w-14" />
          </div>
          {Array.from({ length: 4 }, (_, i) => (
            <div key={i} className="flex h-14 items-center gap-6 border-t border-[#edf2f7] px-4">
              <Skeleton className="h-4 w-1/5" />
              <Skeleton className="h-3.5 w-16" />
              <Skeleton className="hidden h-3.5 w-1/4 lg:block" />
              <Skeleton className="ml-auto h-3.5 w-10" />
              <Skeleton className="h-3.5 w-10" />
              <Skeleton className="h-6 w-16 rounded-full" />
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
