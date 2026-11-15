"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";

type State = "checking" | "online" | "offline";

/** Shows whether the frontend can reach the backend's public ping endpoint. */
export function ApiStatus() {
  const [state, setState] = useState<State>("checking");

  useEffect(() => {
    api<{ status: string }>("/public/ping")
      .then(() => setState("online"))
      .catch(() => setState("offline"));
  }, []);

  const color = { checking: "bg-amber-400", online: "bg-emerald-500", offline: "bg-red-500" }[state];
  return (
    <span className="inline-flex items-center gap-2 text-sm text-slate-600">
      <span className={`h-2.5 w-2.5 rounded-full ${color}`} aria-hidden />
      API {state}
    </span>
  );
}
