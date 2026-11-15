import { Placeholder } from "@/components/system/Placeholder";

export const metadata = { title: "Menu" };

/** Customer QR menu. Short /q/ path keeps the printed QR code simple. Mobile-first (Section 2.6). */
export default async function QrMenuPage({ params }: { params: Promise<{ qrToken: string }> }) {
  await params;
  return <Placeholder title="Menu" requirements="FR-043..FR-049, UC-04" />;
}
