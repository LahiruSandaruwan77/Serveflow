import { Placeholder } from "@/components/system/Placeholder";

export const metadata = { title: "Kitchen" };

export default async function KitchenPage({
  params,
}: {
  params: Promise<{ tenantId: string; branchId: string }>;
}) {
  const { branchId } = await params;
  return (
    <Placeholder title="Kitchen display" requirements="FR-050..FR-055, FR-087, UC-06">
      Branch: <code>{branchId}</code>
    </Placeholder>
  );
}
