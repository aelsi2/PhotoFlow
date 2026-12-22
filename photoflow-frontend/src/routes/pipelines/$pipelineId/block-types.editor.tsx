import { createFileRoute } from "@tanstack/react-router";

import { BlockTypeEditorPage } from "@/pages/block-editor/BlockTypeEditorPage"; 

export const Route = createFileRoute(
  "/pipelines/$pipelineId/block-types/editor",
)({
  component: RouteComponent,
});

function RouteComponent() {
  return <BlockTypeEditorPage />;
}