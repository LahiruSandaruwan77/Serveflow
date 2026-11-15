import Link from "next/link";
import { ApiStatus } from "@/components/system/ApiStatus";

const devLinks = [
  { href: "/login", label: "Staff login" },
  { href: "/register", label: "Register a business" },
  { href: "/admin", label: "Platform admin" },
  { href: "/t/demo-tenant", label: "Restaurant dashboard" },
  { href: "/t/demo-tenant/b/demo-branch/pos", label: "POS" },
  { href: "/t/demo-tenant/b/demo-branch/kitchen", label: "Kitchen display" },
  { href: "/q/demo-qr-token", label: "Customer QR menu" },
  { href: "/o/demo-public-token", label: "Customer order tracking" },
];

export default function Home() {
  return (
    <main className="mx-auto max-w-3xl p-8">
      <div className="flex items-center justify-between">
        <h1 className="text-3xl font-bold">Serveflow</h1>
        <ApiStatus />
      </div>
      <p className="mt-2 text-slate-600">Development index of the app&apos;s main interfaces.</p>
      <ul className="mt-6 grid gap-2 sm:grid-cols-2">
        {devLinks.map((link) => (
          <li key={link.href}>
            <Link
              href={link.href}
              className="block rounded-lg border border-slate-200 bg-white px-4 py-3 hover:border-slate-400"
            >
              {link.label}
              <span className="block text-xs text-slate-400">{link.href}</span>
            </Link>
          </li>
        ))}
      </ul>
    </main>
  );
}
