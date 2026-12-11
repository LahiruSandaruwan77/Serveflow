import type { IconName } from "@/components/ui/Icon";
import type { TenantRole } from "@/features/auth/types";

/*
 * Sidebar navigation by role, following design/demo-ui `DashboardSidebar` (owner and manager
 * groups). Items without `path` are later milestones and render as "Soon" (not links).
 * CASHIER and KITCHEN_STAFF get POS / kitchen in M4/M5; until then they see the dashboard.
 */
export interface NavItem {
  label: string;
  /** Shorter label for the phone bottom bar, when `label` is too long. */
  short?: string;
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
      { label: "Point of Sale", short: "POS", icon: "monitor" },
      { label: "Orders", icon: "receipt" },
    ],
  },
  {
    label: "Restaurant management",
    items: [
      { label: "Restaurants", icon: "store", path: "/restaurants" },
      { label: "Branches", icon: "store", path: "/branches" },
      { label: "Menu", icon: "layers" },
      { label: "Tables & QR", icon: "grid" },
    ],
  },
  { label: "People", items: [{ label: "Staff", icon: "user", path: "/staff" }] },
  {
    label: "Analytics",
    items: [
      { label: "Reports", icon: "layers" },
      { label: "Audit Logs", icon: "shield" },
    ],
  },
  { label: "Administration", items: [{ label: "Settings", icon: "layers", path: "/settings" }] },
];

const manager: NavGroup[] = [
  dashboard,
  {
    label: "Operations",
    items: [
      { label: "Point of Sale", short: "POS", icon: "monitor" },
      { label: "Orders", icon: "receipt" },
    ],
  },
  {
    label: "Branch management",
    items: [
      // Each branch's settings (FR-073) open from the Branches page.
      { label: "Branches", icon: "store", path: "/branches" },
      { label: "Menu", icon: "layers" },
      { label: "Tables & QR", icon: "grid" },
    ],
  },
  { label: "People", items: [{ label: "Staff", icon: "user", path: "/staff" }] },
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
      return staff({ label: "Point of Sale", short: "POS", icon: "monitor" });
    case "KITCHEN_STAFF":
      return staff({ label: "Kitchen Display", short: "Kitchen", icon: "chef" });
  }
}

/*
 * Bottom bar (phones and tablets): up to four working pages, then "More" (the drawer). Pages are
 * picked by how often each role uses them; pages that are not built yet are skipped and the next
 * working page fills the slot, so the bar grows as milestones land. Pages not in the role's list
 * (settings, restaurants) stay in the drawer.
 */
export const BOTTOM_NAV_SLOTS = 4;

const bottomPriority: Record<TenantRole, string[]> = {
  OWNER: ["Dashboard", "Orders", "Menu", "Point of Sale", "Tables & QR", "Branches", "Staff"],
  MANAGER: ["Dashboard", "Orders", "Point of Sale", "Menu", "Tables & QR", "Branches", "Staff"],
  CASHIER: ["Point of Sale", "Orders", "Dashboard", "Branches"],
  KITCHEN_STAFF: ["Kitchen Display", "Dashboard", "Branches"],
};

export function bottomNavFor(role: TenantRole): NavItem[] {
  const working = navFor(role)
    .flatMap((group) => group.items)
    .filter((item) => item.path !== undefined && bottomPriority[role].includes(item.label));
  const rank = (item: NavItem) => {
    const i = bottomPriority[role].indexOf(item.label);
    return i === -1 ? Number.MAX_SAFE_INTEGER : i;
  };
  return [...working].sort((a, b) => rank(a) - rank(b)).slice(0, BOTTOM_NAV_SLOTS);
}

/** Page title for the header, from the path under /t/{tenantId}. */
export function pageTitle(subPath: string): string {
  if (subPath === "" || subPath === "/") return "Dashboard";
  if (/^\/branches\/[^/]+/.test(subPath)) return "Branch settings";
  if (subPath.startsWith("/branches")) return "Branches";
  if (subPath.startsWith("/restaurants")) return "Restaurants";
  if (subPath.startsWith("/settings")) return "Business settings";
  if (subPath.startsWith("/staff")) return "Staff";
  return "Serveflow";
}
