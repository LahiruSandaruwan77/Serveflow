import { describe, expect, it } from "vitest";

import type { Restaurant } from "@/features/branches/api";

import { createBody, restaurantPatch, restaurantToForm, validateRestaurant } from "./restaurantForm";

const restaurant: Restaurant = {
  id: "r1",
  name: "Burger House",
  description: "Smash burgers and shakes",
  logoUrl: null,
  status: "ACTIVE",
};

describe("restaurantPatch (FR-011)", () => {
  it("sends nothing for an unchanged form", () => {
    expect(restaurantPatch(restaurant, restaurantToForm(restaurant))).toEqual({});
  });

  it("sends only what changed", () => {
    expect(restaurantPatch(restaurant, { ...restaurantToForm(restaurant), name: " Burger House Colombo " })).toEqual({
      name: "Burger House Colombo",
    });
    expect(restaurantPatch(restaurant, { ...restaurantToForm(restaurant), status: "INACTIVE" })).toEqual({
      status: "INACTIVE",
    });
  });

  it("clears an emptied description with null", () => {
    expect(restaurantPatch(restaurant, { ...restaurantToForm(restaurant), description: "  " })).toEqual({
      description: null,
    });
  });

  it("treats a missing description and a blank field as the same", () => {
    const bare = { ...restaurant, description: null };
    expect(restaurantPatch(bare, restaurantToForm(bare))).toEqual({});
  });
});

describe("createBody and validateRestaurant", () => {
  it("trims and sends null for a blank description", () => {
    expect(createBody({ name: " Pizza Place ", description: " ", status: "ACTIVE" })).toEqual({
      name: "Pizza Place",
      description: null,
    });
  });

  it("checks the name and description lengths", () => {
    expect(validateRestaurant({ name: "", description: "", status: "ACTIVE" }).name).toBeDefined();
    expect(validateRestaurant({ name: "x".repeat(151), description: "", status: "ACTIVE" }).name).toBeDefined();
    expect(validateRestaurant({ name: "ok", description: "x".repeat(2001), status: "ACTIVE" }).description).toBeDefined();
    expect(validateRestaurant({ name: "x".repeat(150), description: "x".repeat(2000), status: "ACTIVE" })).toEqual({});
  });
});
