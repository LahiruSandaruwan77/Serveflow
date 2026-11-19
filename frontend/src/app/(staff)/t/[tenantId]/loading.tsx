import { DashboardSkeleton } from "@/features/tenant/components/PageSkeleton";

/** Shown inside the shell while the dashboard route loads. */
export default function Loading() {
  return <DashboardSkeleton />;
}
