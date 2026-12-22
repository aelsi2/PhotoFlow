import { getRouteApi } from "@tanstack/react-router";

import {
  useGetBlockTypesSuspenseQuery,
  useGetPipelineByIdSuspenseQuery,
} from "@/_generated/api";
import {
  zBlockTypeList,
  zGetPipelineByIdResponse,
} from "@/_generated/api/zod.gen";

import { PipelineEditorContent } from "./components/PipelineEditorContent";

const editorRouteApi = getRouteApi("/pipelines/$pipelineId/editor");

export const PipelineEditorPage = () => {
  const { pipelineId } = editorRouteApi.useParams();
  const numericPipelineId = Number(pipelineId);

  const pipelineQuery = useGetPipelineByIdSuspenseQuery({
    request: { path: { id: numericPipelineId } },
    params: {
      select: (data) => zGetPipelineByIdResponse.parse(data.data),
    },
  });

  const blockTypesQuery = useGetBlockTypesSuspenseQuery({
    params: {
      select: (data) => zBlockTypeList.parse(data.data),
    },
  });

  const pipeline = pipelineQuery.data;
  const editorKey = `${numericPipelineId}-${pipeline.version}-${JSON.stringify(pipeline.blocks ?? [])}-${JSON.stringify(pipeline.connections ?? [])}`;

  return (
    <PipelineEditorContent
      key={editorKey}
      pipelineId={numericPipelineId}
      pipeline={pipeline}
      blockTypes={blockTypesQuery.data}
    />
  );
};
