"use client";

import { useRef, useState, type FormEvent } from "react";

import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { Dialog } from "@/components/ui/Dialog";
import { TextAreaField, TextField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { Switch } from "@/components/ui/Switch";
import type { Restaurant } from "@/features/branches/api";
import { ApiError } from "@/lib/api/client";
import { errorMessage, fieldErrors } from "@/lib/api/problem";
import { isEmptyPatch } from "@/lib/patch";

import { createRestaurant, updateRestaurant } from "../api";
import {
  EMPTY_RESTAURANT,
  createBody,
  restaurantPatch,
  restaurantToForm,
  validateRestaurant,
  type RestaurantErrors,
  type RestaurantForm,
} from "../restaurantForm";

/*
 * Add or edit a restaurant (FR-011), OWNER only. New, follows the design/demo-ui form modal
 * (`DialogLibrary` → "Add menu item") with the `.ds-switch` for active, and the destructive
 * confirmation before deactivating. Nothing is deleted (ADR-12).
 */

const fields = ["name", "description"] as const;

export function RestaurantDialog({
  open,
  restaurant,
  activeBranches,
  tenantId,
  onClose,
  onSaved,
  onTenantError,
  onStale,
}: {
  open: boolean;
  /** The restaurant to edit; absent to add one. */
  restaurant?: Restaurant;
  /** How many of its branches are active: a restaurant with active branches can't be deactivated. */
  activeBranches: number;
  tenantId: string;
  onClose: () => void;
  onSaved: (restaurant: Restaurant, created: boolean) => void;
  onTenantError: (error: unknown) => boolean;
  /** The list may be out of date (e.g. branches changed elsewhere): reload it. */
  onStale: () => void;
}) {
  const editing = Boolean(restaurant);
  const [form, setForm] = useState<RestaurantForm>(() => (restaurant ? restaurantToForm(restaurant) : EMPTY_RESTAURANT));
  const [errors, setErrors] = useState<RestaurantErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [confirmError, setConfirmError] = useState<string | null>(null);
  const formRef = useRef<HTMLFormElement>(null);

  const patch = restaurant ? restaurantPatch(restaurant, form) : null;
  const unchanged = patch !== null && isEmptyPatch(patch);
  const deactivating = restaurant?.status === "ACTIVE" && form.status === "INACTIVE";
  const busy = pending || confirming;

  const close = () => {
    if (!busy) onClose();
  };

  const set = (field: (typeof fields)[number]) => (event: { target: { value: string } }) => {
    setForm((f) => ({ ...f, [field]: event.target.value }));
    if (errors[field]) setErrors((e) => ({ ...e, [field]: undefined }));
  };

  const focusFirst = (found: RestaurantErrors) => {
    const first = fields.find((f) => found[f]);
    if (first) formRef.current?.querySelector<HTMLElement>(`[name="${first}"]`)?.focus();
  };

  async function save(): Promise<boolean> {
    setPending(true);
    try {
      const saved = restaurant
        ? await updateRestaurant(tenantId, restaurant.id, patch ?? {})
        : await createRestaurant(tenantId, createBody(form));
      setPending(false);
      onSaved(saved, !restaurant);
      return true;
    } catch (error) {
      setPending(false);
      if (onTenantError(error)) return false;
      const code = error instanceof ApiError ? error.code : undefined;
      if (code === "RESTAURANT_HAS_ACTIVE_BRANCHES") {
        // A branch was activated since the list loaded: keep the restaurant active and say why.
        setForm((f) => ({ ...f, status: "ACTIVE" }));
        onStale();
      }
      const server: RestaurantErrors = fieldErrors(error, (path) =>
        (fields as readonly string[]).includes(path) ? path : undefined,
      );
      setErrors(server);
      if (fields.some((f) => server[f])) {
        focusFirst(server);
        return true; // the confirmation, if open, gives way to the field error
      }
      const message = errorMessage(error);
      setFormError(message);
      setConfirmError(message);
      return false;
    }
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (busy || unchanged) return;
    setFormError(null);
    const found = validateRestaurant(form);
    setErrors(found);
    if (Object.keys(found).length) return focusFirst(found);
    if (deactivating) {
      setConfirmError(null);
      setConfirming(true);
      return;
    }
    await save();
  }

  async function confirmDeactivate() {
    if (pending) return;
    setConfirmError(null);
    const done = await save();
    if (done) setConfirming(false);
  }

  const name = form.name.trim() || restaurant?.name || "this restaurant";

  return (
    <>
      <Dialog
        open={open}
        onClose={close}
        busy={busy}
        title={editing ? "Edit restaurant" : "Add a restaurant"}
        footer={
          <>
            <Button variant="ghost" onClick={close} disabled={busy}>
              Cancel
            </Button>
            <Button
              type="submit"
              form="restaurant-form"
              icon={editing ? undefined : "plus"}
              pending={pending && !confirming}
              pendingLabel={editing ? "Saving…" : "Adding restaurant…"}
              disabled={unchanged || confirming}
            >
              {editing ? "Save changes" : "Add restaurant"}
            </Button>
          </>
        }
      >
        <form id="restaurant-form" ref={formRef} onSubmit={submit} noValidate className="flex flex-col gap-5">
          <FormAlert tone="error">{formError}</FormAlert>
          <TextField
            label="Restaurant name"
            name="name"
            placeholder="Burger House"
            maxLength={150}
            required
            value={form.name}
            onChange={set("name")}
            error={errors.name}
          />
          <TextAreaField
            label="Description (optional)"
            name="description"
            maxLength={2000}
            rows={3}
            value={form.description}
            onChange={set("description")}
            error={errors.description}
          />
          {restaurant && (
            <Switch
              name="status"
              label="Active"
              checked={form.status === "ACTIVE"}
              // Reactivating is always allowed; deactivating needs every branch inactive first.
              disabled={form.status === "ACTIVE" && activeBranches > 0}
              hint={
                form.status === "ACTIVE" && activeBranches > 0
                  ? `Deactivate its ${activeBranches === 1 ? "active branch" : `${activeBranches} active branches`} first.`
                  : form.status === "ACTIVE"
                    ? "Turn off to deactivate. Nothing is removed."
                    : "Inactive. Turn on to reactivate."
              }
              onChange={(checked) => setForm((f) => ({ ...f, status: checked ? "ACTIVE" : "INACTIVE" }))}
            />
          )}
        </form>
      </Dialog>

      <ConfirmDialog
        open={confirming}
        onClose={() => {
          if (!pending) setConfirming(false);
        }}
        onConfirm={() => void confirmDeactivate()}
        pending={pending}
        error={confirmError}
        destructive
        title={`Deactivate ${name}?`}
        confirmLabel="Deactivate restaurant"
        pendingLabel="Deactivating…"
        cancelLabel="Keep active"
      >
        <p>
          <b className="font-semibold text-ink">What stops:</b> the restaurant is marked inactive. Its branches are
          already inactive.
        </p>
        <p>
          <b className="font-semibold text-ink">What stays:</b> nothing is removed. Its menu, branches and order history
          are kept, and you can reactivate it at any time.
        </p>
      </ConfirmDialog>
    </>
  );
}
