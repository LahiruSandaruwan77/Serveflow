import { SettingsFormSkeleton } from "@/features/settings/components/SettingsFormSkeleton";

/** Shown inside the shell while the business settings route loads. */
export default function Loading() {
  return <SettingsFormSkeleton label="Loading business settings" />;
}
