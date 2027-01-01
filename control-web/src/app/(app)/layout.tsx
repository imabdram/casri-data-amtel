"use client";

import { ReactNode, useEffect, useState } from "react";
import { usePathname, useRouter } from "next/navigation";

const TABS = [
  { key: "dashboard", label: "Dashboard", href: "/dashboard", icon: "dashboard" },
  { key: "unknown", label: "Unknown", href: "/unknown", icon: "help_outline" },
  { key: "customers", label: "Customers", href: "/customers", icon: "group" },
  { key: "transactions", label: "Transactions", href: "/transactions", icon: "receipt_long" },
  { key: "settings", label: "Settings", href: "/settings", icon: "settings" },
];

function tabFromPath(path: string): string {
  const p = path.split("?")[0];
  if (p.startsWith("/unknown")) return "unknown";
  if (p.startsWith("/customers")) return "customers";
  if (p.startsWith("/transactions")) return "transactions";
  if (p.startsWith("/settings")) return "settings";
  return "dashboard";
}

export default function AppLayout({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const [checking, setChecking] = useState(true);
  const [authed, setAuthed] = useState(false);

  useEffect(() => {
    (async () => {
      try {
        const r = await fetch("/api/auth/session", { cache: "no-store" });
        const s = await r.json();
        if (!s?.authenticated) { router.replace("/sign-in"); return; }
        if (s.passwordChangeRequired) { router.replace("/change-password"); return; }
        setAuthed(true);
      } catch { router.replace("/sign-in"); }
      finally { setChecking(false); }
    })();
  }, [router]);

  useEffect(() => {
    if (!authed) return;
    try { localStorage.setItem("lastTab", tabFromPath(pathname || "/dashboard")); } catch {}
  }, [pathname, authed]);

  if (checking) return <div className="loading">Loading...</div>;
  if (!authed) return null;

  const active = tabFromPath(pathname || "/dashboard");

  return (
    <div className="shell">
      <header className="topbar">
        <div className="brand"><div className="brand-mark">C</div><span>casri data amtel</span></div>
      </header>
      <main className="content">{children}</main>
      <nav className="bottom-nav" aria-label="Main">
        <div className="bottom-nav-inner">
          {TABS.map((t) => (
            <button
              key={t.key}
              className={"nav-item" + (active === t.key ? " active" : "")}
              onClick={() => {
                if (active === t.key) { window.scrollTo({ top: 0, behavior: "smooth" }); return; }
                router.push(t.href);
              }}
              aria-current={active === t.key ? "page" : undefined}
            >
              <span className="material-symbols-outlined">{t.icon}</span>
              <span>{t.label}</span>
            </button>
          ))}
        </div>
      </nav>
    </div>
  );
}