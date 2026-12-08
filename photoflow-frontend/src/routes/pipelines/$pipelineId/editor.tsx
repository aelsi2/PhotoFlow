import { createFileRoute } from "@tanstack/react-router";

import { PipelineEditorPage } from "@/pages/pipeline-editor";

export const Route = createFileRoute("/pipelines/$pipelineId/editor")({
  component: PipelineEditorPage,
});
