import { createFileRoute } from "@tanstack/react-router";

import { BlockTypesPage } from "@/pages/block-types";

export const Route = createFileRoute("/block-types/")({
  component: BlockTypesPage,
});
