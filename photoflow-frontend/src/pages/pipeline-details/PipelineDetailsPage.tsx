import { ActionIcon, Group, Text, TextInput, Title } from "@mantine/core";
import { useQueryClient } from "@tanstack/react-query";
import { getRouteApi } from "@tanstack/react-router";
import { Check, Pencil, X } from "lucide-react";
import { useState } from "react";

import {
  getPipelineByIdQueryKey,
  getPipelinesQueryKey,
  useGetPipelineByIdSuspenseQuery,
  usePutPipelineByIdMutation,
  type SavePipelineData,
} from "@/_generated/api";
import { zGetPipelineByIdResponse } from "@/_generated/api/zod.gen";

const pipelinesRouteApi = getRouteApi("/pipelines/$pipelineId");

export const PipelineDetailsPage = () => {
  const queryClient = useQueryClient();
  const params = pipelinesRouteApi.useParams();
  const pipelineQuery = useGetPipelineByIdSuspenseQuery({
    request: {
      path: {
        id: params.pipelineId,
      },
    },
    params: {
      select: (data) => zGetPipelineByIdResponse.parse(data.data),
    },
  });
  const savePipelineMutation = usePutPipelineByIdMutation({
    params: {
      onSuccess: () => {
        setEditedPipelineData(null);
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
  const [editedPipelineData, setEditedPipelineData] = useState<
    SavePipelineData["body"] | null
  >(null);

  const pipelineIdLabel = (
    <Text c="dimmed" inherit span>
      #{pipelineQuery.data.id}
    </Text>
  );

  if (editedPipelineData === null) {
    return (
      <Group gap="xs">
        <Title order={2}>
          {pipelineQuery.data.name} {pipelineIdLabel}
        </Title>
        <ActionIcon
          variant="subtle"
          color="gray"
          aria-label="Edit pipeline name"
          onClick={() =>
            setEditedPipelineData({ name: pipelineQuery.data.name })
          }
        >
          <Pencil size={18} />
        </ActionIcon>
      </Group>
    );
  }

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        savePipelineMutation.mutate({
          path: { id: pipelineQuery.data.id },
          body: editedPipelineData,
        });
      }}
    >
      <Group gap="xs">
        <Title order={2}>{pipelineIdLabel}</Title>
        <TextInput
          value={editedPipelineData.name}
          placeholder="Pipeline name"
          autoFocus
          disabled={savePipelineMutation.isPending}
          onChange={(event) =>
            setEditedPipelineData({
              ...editedPipelineData,
              name: event.target.value,
            })
          }
          onKeyDown={(event) => {
            if (event.key === "Escape") {
              setEditedPipelineData(null);
            }
          }}
        />
        <ActionIcon
          type="submit"
          variant="subtle"
          color="green"
          aria-label="Save pipeline name"
          disabled={!editedPipelineData.name.trim()}
          loading={savePipelineMutation.isPending}
        >
          <Check size={18} />
        </ActionIcon>
        <ActionIcon
          variant="subtle"
          color="gray"
          aria-label="Cancel editing"
          disabled={savePipelineMutation.isPending}
          onClick={() => setEditedPipelineData(null)}
        >
          <X size={18} />
        </ActionIcon>
      </Group>
    </form>
  );
};
