import { createFileRoute } from "@tanstack/react-router";

import { BlockTypeEditorPage } from "@/pages/block-editor";

export const Route = createFileRoute(
  "/pipelines/$pipelineId/block-types/editor",
)({
  component: BlockTypeEditorPage,
});
