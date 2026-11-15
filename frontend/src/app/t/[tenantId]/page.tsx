import { Placeholder } from "@/components/system/Placeholder";

export default async function DashboardPage({ params }: { params: Promise<{ tenantId: string }> }) {
  const { tenantId } = await params;
  return (
    <Placeholder title="Dashboard" requirements="FR-061">
      Tenant: <code>{tenantId}</code>
    </Placeholder>
  );
}
