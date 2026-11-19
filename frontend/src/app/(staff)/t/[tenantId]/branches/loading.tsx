import { BranchesSkeleton } from "@/features/branches/components/BranchesSkeleton";

/** Shown inside the shell while the branches route loads. */
export default function Loading() {
  return <BranchesSkeleton withHeader />;
}
