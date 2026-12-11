import type { Restaurant } from "@/features/branches/api";
import { blankToNull, diffPatch } from "@/lib/patch";

import type { CreateRestaurantRequest, UpdateRestaurantRequest } from "./api";

/* The add / edit restaurant form (FR-011). Pure, for tests. */

export type RestaurantForm = { name: string; description: string; status: Restaurant["status"] };
export type RestaurantErrors = Partial<Record<"name" | "description", string>>;

export const EMPTY_RESTAURANT: RestaurantForm = { name: "", description: "", status: "ACTIVE" };

export const restaurantToForm = (r: Restaurant): RestaurantForm => ({
  name: r.name,
  description: r.description ?? "",
  status: r.status,
});

export const createBody = (form: RestaurantForm): CreateRestaurantRequest => ({
  name: form.name.trim(),
  description: blankToNull(form.description),
});

/** Only the changed fields; an emptied description is `null`, which clears it. */
export function restaurantPatch(loaded: Restaurant, form: RestaurantForm): UpdateRestaurantRequest {
  return diffPatch(
    { name: loaded.name, description: loaded.description, status: loaded.status },
    { name: form.name.trim(), description: blankToNull(form.description), status: form.status },
  );
}

export function validateRestaurant(form: RestaurantForm): RestaurantErrors {
  const errors: RestaurantErrors = {};
  const name = form.name.trim();
  if (!name) errors.name = "Enter a restaurant name.";
  else if (name.length > 150) errors.name = "Use 150 characters or fewer.";
  if (form.description.trim().length > 2000) errors.description = "Use 2,000 characters or fewer.";
  return errors;
}
