import { BlockTypesPage } from "@/pages/block-types";
import { createFileRoute } from "@tanstack/react-router";

export const Route = createFileRoute("/block-types/")({
  component: BlockTypesPage,
});

