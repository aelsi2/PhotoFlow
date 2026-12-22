import { ActionIcon, Group, Text, Title } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { useQueryClient } from "@tanstack/react-query";
import { getRouteApi } from "@tanstack/react-router";
import { Pencil } from "lucide-react";

import {
  getPipelineByIdQueryKey,
  getPipelinesQueryKey,
  useGetPipelineByIdSuspenseQuery,
  usePutPipelineByIdMutation,
} from "@/_generated/api";
import { zGetPipelineByIdResponse } from "@/_generated/api/zod.gen";

import { AppButtonLink } from "./components/app-button-link";
import { InlineEdit } from "./components/inline-edit";

const pipelineDetailsRouteApi = getRouteApi("/pipelines/$pipelineId");

export const PipelineDetailsPage = () => {
  const queryClient = useQueryClient();
  const params = pipelineDetailsRouteApi.useParams();
  const pipelineQuery = useGetPipelineByIdSuspenseQuery({
    request: {
      path: { id: params.pipelineId },
    },
    params: {
      select: (data) => zGetPipelineByIdResponse.parse(data.data),
    },
  });
  const [isEditing, changeEditing] = useDisclosure(false);
  const savePipelineMutation = usePutPipelineByIdMutation({
    params: {
      onSuccess: () => {
        changeEditing.close();
        return Promise.all([
          queryClient.invalidateQueries({
            queryKey: [getPipelineByIdQueryKey],
          }),
          queryClient.invalidateQueries({
            queryKey: [getPipelinesQueryKey],
          }),
        ]);
      },
    },
  });

  return (
    <InlineEdit
      initialValue={pipelineQuery.data.name}
      placeholder="Pipeline name"
      isEditing={isEditing}
      isSaving={savePipelineMutation.isPending}
      onSave={(value) =>
        savePipelineMutation.mutate({
          path: { id: pipelineQuery.data.id },
          body: {
            version: pipelineQuery.data.version,
            name: value,
            directory: pipelineQuery.data.directory ?? null,
            parameters: pipelineQuery.data.parameters ?? [],
            blocks: pipelineQuery.data.blocks ?? [],
            connections: pipelineQuery.data.connections ?? [],
          },
        })
      }
      onCancel={() => changeEditing.close()}
    >
      <Group justify="space-between">
        <Group gap="xs">
          <Title order={2}>
            {pipelineQuery.data.name}{" "}
            <Text c="dimmed" inherit span>
              #{pipelineQuery.data.id}
            </Text>
          </Title>
          <ActionIcon
            variant="subtle"
            color="gray"
            aria-label="Edit pipeline name"
            onClick={() => changeEditing.open()}
          >
            <Pencil size={18} />
          </ActionIcon>
        </Group>
        <AppButtonLink
          to="/pipelines/$pipelineId/editor"
          params={{ pipelineId: pipelineQuery.data.id }}
        >
          Open in editor
        </AppButtonLink>
      </Group>
    </InlineEdit>
  );
};
