import { Skeleton } from "@/components/ui/Skeleton";

/**
 * Loading state for the restaurants list: card rows on phones, the table from 768px. New, follows
 * design/demo-ui `.table-skeleton` and `.card-skeleton`. `withHeader` adds the "Add restaurant"
 * button (when the whole page is loading).
 */
export function RestaurantsSkeleton({ withHeader = false }: { withHeader?: boolean }) {
  return (
    <div role="status" aria-label="Loading restaurants">
      {withHeader && (
        <div className="mb-5 hidden justify-end desk:flex">
          <Skeleton className="h-11 w-40 rounded-control" />
        </div>
      )}
      <div className="overflow-hidden rounded-[14px] border border-line bg-white shadow-card">
        <ul className="divide-y divide-[#edf2f7] md:hidden">
          {Array.from({ length: 2 }, (_, i) => (
            <li key={i} className="flex flex-col gap-3 px-4 py-5">
              <div className="flex items-center justify-between gap-3">
                <Skeleton className="h-4 w-2/5" />
                <Skeleton className="h-6 w-16 rounded-full" />
              </div>
              <Skeleton className="h-3.5 w-3/4" />
              <div className="mt-1.5 flex items-end justify-between">
                <div className="flex flex-col gap-1.5">
                  <Skeleton className="h-3 w-16" />
                  <Skeleton className="h-6 w-8" />
                </div>
                <Skeleton className="h-11 w-16 rounded-control" />
              </div>
            </li>
          ))}
        </ul>
        <div className="hidden md:block">
          <div className="flex h-10 items-center gap-6 bg-surface-2 px-4">
            <Skeleton className="h-3 w-20" />
            <Skeleton className="ml-auto h-3 w-16" />
            <Skeleton className="h-3 w-14" />
          </div>
          {Array.from({ length: 3 }, (_, i) => (
            <div key={i} className="flex h-16 items-center gap-6 border-t border-[#edf2f7] px-4">
              <div className="flex w-1/3 flex-col gap-1.5">
                <Skeleton className="h-4 w-2/3" />
                <Skeleton className="h-3 w-full" />
              </div>
              <Skeleton className="ml-auto h-3.5 w-6" />
              <Skeleton className="h-6 w-16 rounded-full" />
              <Skeleton className="h-9 w-12 rounded-control" />
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
