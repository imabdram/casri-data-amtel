import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "casri data amtel | Admin",
  description: "Secure administrator workspace for casri data amtel.",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
