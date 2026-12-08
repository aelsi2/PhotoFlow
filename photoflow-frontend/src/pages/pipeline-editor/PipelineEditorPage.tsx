import { Text } from "@mantine/core";
import { getRouteApi } from "@tanstack/react-router";

const editorRouteApi = getRouteApi("/pipelines/$pipelineId/editor");

export const PipelineEditorPage = () => {
  const params = editorRouteApi.useParams();

  return <Text>You're editing pipeline #{params.pipelineId}</Text>;
};
