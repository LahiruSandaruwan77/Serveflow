/** The four registration steps (UC-01), shared by the wizard and the auth frame's progress. */
export const REGISTER_STEPS = [
  { key: "owner", label: "Owner", title: "Create your owner account" },
  { key: "business", label: "Business", title: "Tell us about your business" },
  { key: "restaurant", label: "Restaurant", title: "Add your restaurant" },
  { key: "branch", label: "First branch", title: "Set up your first branch" },
] as const;

export const REGISTER_STEP_LABELS: string[] = REGISTER_STEPS.map((s) => s.label);
