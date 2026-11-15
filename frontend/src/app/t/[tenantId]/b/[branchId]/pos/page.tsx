import { Placeholder } from "@/components/system/Placeholder";

export const metadata = { title: "POS" };

export default async function PosPage({
  params,
}: {
  params: Promise<{ tenantId: string; branchId: string }>;
}) {
  const { branchId } = await params;
  return (
    <Placeholder title="POS" requirements="FR-032..FR-041, FR-082..FR-085, FR-056..FR-060, UC-03, UC-07">
      Branch: <code>{branchId}</code>
    </Placeholder>
  );
}
