import { BranchSettingsSkeleton } from "@/features/branches/components/BranchSettingsSkeleton";

/** Shown inside the shell while the branch settings route loads. */
export default function Loading() {
  return <BranchSettingsSkeleton />;
}
