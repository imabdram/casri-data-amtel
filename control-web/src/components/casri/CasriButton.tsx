import React from "react";
export function CasriButton({ children, variant = "secondary", ...props }: { children: React.ReactNode; variant?: "primary" | "secondary" | "ghost" } & React.ButtonHTMLAttributes<HTMLButtonElement>) {
  const cls = variant === "primary" ? "btn primary" : variant === "ghost" ? "btn ghost" : "btn";
  return <button className={cls} {...props}>{children}</button>;
}