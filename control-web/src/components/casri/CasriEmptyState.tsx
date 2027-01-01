import React from "react";
export function CasriEmptyState({ text }: { text: string }) {
  return <div className="empty">{text}</div>;
}