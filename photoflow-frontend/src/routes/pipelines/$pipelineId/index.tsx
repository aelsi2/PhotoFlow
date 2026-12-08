import { createFileRoute } from "@tanstack/react-router";

import { PipelineDetailsPage } from "@/pages/pipeline-details";

export const Route = createFileRoute("/pipelines/$pipelineId/")({
  component: PipelineDetailsPage,
});
