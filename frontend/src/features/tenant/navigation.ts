import type { IconName } from "@/components/ui/Icon";
import type { TenantRole } from "@/features/auth/types";

/*
 * Sidebar navigation by role, following design/demo-ui `DashboardSidebar` (owner and manager
 * groups). Items without `path` are later milestones and render as "Soon" (not links).
 * CASHIER and KITCHEN_STAFF get POS / kitchen in M4/M5; until then they see the dashboard.
 */
export interface NavItem {
  label: string;
  icon: IconName;
  /** Relative to /t/{tenantId}; "" is the dashboard. */
  path?: string;
}
export interface NavGroup {
  label: string;
  items: NavItem[];
}

const dashboard: NavGroup = { label: "Overview", items: [{ label: "Dashboard", icon: "grid", path: "" }] };

const owner: NavGroup[] = [
  dashboard,
  {
    label: "Operations",
    items: [
      { label: "Point of Sale", icon: "monitor" },
      { label: "Orders", icon: "receipt" },
    ],
  },
  {
    label: "Restaurant management",
    items: [
      { label: "Branches", icon: "store", path: "/branches" },
      { label: "Menu Management", icon: "layers" },
      { label: "Tables & QR Codes", icon: "grid" },
    ],
  },
  { label: "People", items: [{ label: "Staff Management", icon: "user" }] },
  {
    label: "Analytics",
    items: [
      { label: "Reports", icon: "layers" },
      { label: "Audit Logs", icon: "shield" },
    ],
  },
];

const manager: NavGroup[] = [
  dashboard,
  {
    label: "Operations",
    items: [
      { label: "Point of Sale", icon: "monitor" },
      { label: "Orders", icon: "receipt" },
    ],
  },
  {
    label: "Branch management",
    items: [
      { label: "Branches", icon: "store", path: "/branches" },
      { label: "Menu Management", icon: "layers" },
      { label: "Tables & QR Codes", icon: "grid" },
    ],
  },
  { label: "People", items: [{ label: "Staff Management", icon: "user" }] },
  { label: "Analytics", items: [{ label: "Branch Reports", icon: "layers" }] },
];

const staff = (tool: NavItem): NavGroup[] => [
  dashboard,
  { label: "Operations", items: [tool] },
  { label: "Branch", items: [{ label: "Branches", icon: "store", path: "/branches" }] },
];

export function navFor(role: TenantRole): NavGroup[] {
  switch (role) {
    case "OWNER":
      return owner;
    case "MANAGER":
      return manager;
    case "CASHIER":
      return staff({ label: "Point of Sale", icon: "monitor" });
    case "KITCHEN_STAFF":
      return staff({ label: "Kitchen Display", icon: "chef" });
  }
}

/** Page title for the header, from the path under /t/{tenantId}. */
export function pageTitle(subPath: string): string {
  if (subPath === "" || subPath === "/") return "Dashboard";
  if (subPath.startsWith("/branches")) return "Branches";
  return "Serveflow";
}
