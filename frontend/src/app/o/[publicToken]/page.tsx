import { Placeholder } from "@/components/system/Placeholder";

export const metadata = { title: "Your order" };

/** Customer order tracking by public token; polls the API (ADR-05). */
export default async function OrderTrackingPage({ params }: { params: Promise<{ publicToken: string }> }) {
  await params;
  return <Placeholder title="Your order" requirements="FR-086" />;
}
