import { RestaurantsSkeleton } from "@/features/restaurants/components/RestaurantsSkeleton";

/** Shown inside the shell while the restaurants route loads. */
export default function Loading() {
  return <RestaurantsSkeleton withHeader />;
}
