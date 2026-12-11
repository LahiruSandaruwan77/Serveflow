import type { Metadata } from "next";

import { RestaurantsPage } from "@/features/restaurants/components/RestaurantsPage";

export const metadata: Metadata = { title: "Restaurants" };

/** FR-011, ADR-12. OWNER only. */
export default function Page() {
  return <RestaurantsPage />;
}
