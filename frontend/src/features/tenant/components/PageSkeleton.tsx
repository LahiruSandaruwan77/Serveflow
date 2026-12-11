import { Skeleton } from "@/components/ui/Skeleton";
import { BranchesSkeleton } from "@/features/branches/components/BranchesSkeleton";
import { BranchSettingsSkeleton } from "@/features/branches/components/BranchSettingsSkeleton";
import { RestaurantsSkeleton } from "@/features/restaurants/components/RestaurantsSkeleton";
import { SettingsFormSkeleton } from "@/features/settings/components/SettingsFormSkeleton";
import { StaffSkeleton } from "@/features/staff/components/StaffSkeleton";

/**
 * Loading state shaped like the dashboard home (welcome title, setup checklist, orders card).
 * Ported from design/demo-ui `.dashboard-loading-state` (title bar, panels), laid out like
 * DashboardHome so nothing jumps when it arrives.
 */
export function DashboardSkeleton() {
  return (
    <div role="status" aria-label="Loading dashboard">
      <Skeleton className="mb-5 h-8 w-56 rounded-lg" />
      <div className="grid gap-4 lg:grid-cols-[1.35fr_1fr]">
        <div className="rounded-2xl border border-line bg-white p-5 shadow-card sm:p-6">
          <div className="flex items-center justify-between gap-3">
            <Skeleton className="h-5 w-1/2" />
            <Skeleton className="h-6 w-20 rounded-full" />
          </div>
          <div className="mt-5 flex flex-col gap-2">
            {Array.from({ length: 4 }, (_, i) => (
              <div key={i} className="flex items-center gap-3 rounded-xl border border-line p-3">
                <Skeleton className="h-10 w-10 rounded-xl" />
                <Skeleton className="h-4 w-2/5" />
              </div>
            ))}
          </div>
        </div>
        <div className="flex min-h-56 flex-col items-center justify-center gap-3 rounded-2xl border border-line bg-white p-6 shadow-card">
          <Skeleton className="h-14 w-14 rounded-2xl" />
          <Skeleton className="mt-2 h-5 w-32" />
          <Skeleton className="h-3.5 w-3/4" />
          <Skeleton className="h-3.5 w-1/2" />
        </div>
      </div>
    </div>
  );
}

/** The skeleton for the page at `subPath` (under /t/{tenantId}). */
export function PageSkeleton({ subPath }: { subPath: string }) {
  if (/^\/branches\/[^/]+/.test(subPath)) return <BranchSettingsSkeleton />;
  if (subPath.startsWith("/branches")) return <BranchesSkeleton withHeader />;
  if (subPath.startsWith("/restaurants")) return <RestaurantsSkeleton withHeader />;
  if (subPath.startsWith("/settings")) return <SettingsFormSkeleton label="Loading business settings" />;
  if (subPath.startsWith("/staff")) return <StaffSkeleton />;
  return <DashboardSkeleton />;
}
