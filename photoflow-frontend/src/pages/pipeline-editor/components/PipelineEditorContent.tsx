import {
  Alert,
  Badge,
  Box,
  Button,
  Code,
  Group,
  Menu,
  Text,
} from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { useQueryClient } from "@tanstack/react-query";
import { addEdge, Background, Controls, Panel, ReactFlow } from "@xyflow/react";
import { isAxiosError } from "axios";
import { useCallback, useMemo, useRef, useState } from "react";

import {
  getPipelineByIdQueryKey,
  getPipelinesQueryKey,
  usePutPipelineByIdMutation,
  type BlockDefinition,
  type PipelineResponse,
  type SavePipelineRequest,
} from "@/_generated/api";
import { zGetPipelineByIdResponse } from "@/_generated/api/zod.gen";

import { buildInitialGraph, extractChanges } from "../lib/graph";
import { buildSavePipelineRequest } from "../lib/mapPipeline";
import { BlockNode, type BlockNodeType } from "./block-node";

import type {
  Edge,
  EdgeChange,
  NodeChange,
  OnConnect,
  OnEdgesChange,
  OnNodesChange,
  ReactFlowInstance,
} from "@xyflow/react";

import "@xyflow/react/style.css";

type AppNode = BlockNodeType;

const nodeTypes = {
  block: BlockNode,
};

type SaveFeedback = {
  kind: "success" | "conflict" | "error";
  title: string;
  message: string;
  payload: SavePipelineRequest;
} | null;

export interface PipelineEditorContentProps {
  pipelineId: number;
  pipeline: PipelineResponse;
  blockTypes: BlockDefinition[];
}

export const PipelineEditorContent = ({
  pipelineId,
  pipeline,
  blockTypes,
}: PipelineEditorContentProps) => {
  const queryClient = useQueryClient();

  const initialGraph = useMemo(
    () => buildInitialGraph(pipeline, blockTypes),
    [pipeline, blockTypes],
  );

  const flowInstance = useRef<ReactFlowInstance<AppNode, Edge>>(undefined);
  const blockIdCounter = useRef(initialGraph.nextBlockId);

  const [version, setVersion] = useState(pipeline.version);
  const [blocks, setBlocks] = useState<AppNode[]>(initialGraph.nodes);
  const [edges, setEdges] = useState<Edge[]>(initialGraph.edges);
  const [isDirty, setIsDirty] = useState(false);
  const [feedback, setFeedback] = useState<SaveFeedback>(null);
  const [payloadOpen, payloadDisclosure] = useDisclosure(false);

  const onNodesChange: OnNodesChange<AppNode> = useCallback((changes) => {
    setBlocks((nodesSnapshot) => changes.applyTo(nodesSnapshot));
    const items = extractChanges<NodeChange<AppNode>>(changes);
    const hasMeaningfulChange =
      items.length === 0 ||
      items.some(
        (change) => change.type !== "select" && change.type !== "dimensions",
      );
    if (hasMeaningfulChange) {
      setIsDirty(true);
    }
  }, []);

  const onEdgesChange: OnEdgesChange = useCallback((changes) => {
    setEdges((edgesSnapshot) => changes.applyTo(edgesSnapshot));
    const items = extractChanges<EdgeChange<Edge>>(changes);
    const hasMeaningfulChange =
      items.length === 0 || items.some((change) => change.type !== "select");
    if (hasMeaningfulChange) {
      setIsDirty(true);
    }
  }, []);

  const onConnect: OnConnect = useCallback((params) => {
    setEdges((edgesSnapshot) => addEdge(params, edgesSnapshot));
    setIsDirty(true);
  }, []);

  const onAddBlock = (
    event: React.MouseEvent<HTMLButtonElement>,
    blockType: BlockDefinition,
  ) => {
    const eventPosition = { x: event.clientX, y: event.clientY };
    const position =
      flowInstance.current?.screenToFlowPosition(eventPosition) ??
      eventPosition;
    const blockId = blockIdCounter.current++;

    const node: AppNode = {
      id: `b-${blockId}`,
      type: "block",
      position,
      data: {
        blockId,
        blockType,
        paramValues: {},
      },
    };

    setBlocks((prev) => [...prev, node]);
    setIsDirty(true);
  };

  const lastPayloadRef = useRef<SavePipelineRequest | null>(null);

  const saveMutation = usePutPipelineByIdMutation({
    params: {
      onSuccess: (response) => {
        const parsed = zGetPipelineByIdResponse.safeParse(response.data);
        const nextVersion = parsed.success ? parsed.data.version : version + 1;
        setVersion(nextVersion);
        setIsDirty(false);

        const payload = lastPayloadRef.current;
        if (payload) {
          setFeedback({
            kind: "success",
            title: "Saved",
            message: `PUT /api/v1/pipelines/${pipelineId} succeeded`,
            payload,
          });
        }

        void queryClient.invalidateQueries({
          queryKey: [getPipelinesQueryKey],
        });
      },
      onError: (error) => {
        const payload = lastPayloadRef.current;
        if (!payload) return;

        if (isAxiosError(error) && error.response?.status === 409) {
          const serverMsg =
            (error.response.data as { message?: string } | undefined)
              ?.message ?? "Stale pipeline version (409 Conflict)";
          setFeedback({
            kind: "conflict",
            title: "Version conflict (409)",
            message: serverMsg,
            payload,
          });
          return;
        }

        setFeedback({
          kind: "error",
          title: "Save failed",
          message: error.message,
          payload,
        });
      },
    },
  });

  const currentPayloadPreview = useMemo(
    () =>
      buildSavePipelineRequest({
        pipeline,
        version,
        nodes: blocks,
        edges,
      }),
    [pipeline, version, blocks, edges],
  );

  const handleSave = useCallback(() => {
    const payload = buildSavePipelineRequest({
      pipeline,
      version,
      nodes: blocks,
      edges,
    });
    lastPayloadRef.current = payload;

    saveMutation.mutate({
      path: { id: pipelineId },
      body: payload,
    });
  }, [pipeline, version, blocks, edges, pipelineId, saveMutation]);

  const handleReloadLatest = () => {
    setFeedback(null);
    void queryClient.invalidateQueries({ queryKey: [getPipelineByIdQueryKey] });
  };

  return (
    <Box w="100%" h="100dvh">
      <Menu clickOutsideCapture>
        <Menu.ContextMenu>
          <ReactFlow
            onInit={(instance) => (flowInstance.current = instance)}
            nodes={blocks}
            nodeTypes={nodeTypes}
            edges={edges}
            onNodesChange={onNodesChange}
            onEdgesChange={onEdgesChange}
            onConnect={onConnect}
            fitView
          >
            <Controls />
            <Background />

            <Panel position="top-right">
              <Group gap="xs" bg="dark.7" p="xs" style={{ borderRadius: 8 }}>
                {isDirty && (
                  <Badge color="yellow" variant="light">
                    unsaved
                  </Badge>
                )}
                <Button
                  size="xs"
                  loading={saveMutation.isPending}
                  onClick={handleSave}
                >
                  Save
                </Button>
              </Group>
            </Panel>

            {feedback && (
              <Panel position="top-left" style={{ maxWidth: 520 }}>
                <Alert
                  color={
                    feedback.kind === "success"
                      ? "green"
                      : feedback.kind === "conflict"
                        ? "yellow"
                        : "red"
                  }
                  title={feedback.title}
                  withCloseButton
                  onClose={() => setFeedback(null)}
                >
                  <Text size="xs">{feedback.message}</Text>
                  <Group gap="xs" mt="xs">
                    <Button
                      size="compact-xs"
                      variant="subtle"
                      onClick={payloadDisclosure.toggle}
                    >
                      {payloadOpen ? "Hide payload" : "Show payload"}
                    </Button>
                    {feedback.kind === "conflict" && (
                      <Button
                        size="compact-xs"
                        variant="light"
                        onClick={handleReloadLatest}
                      >
                        Reload latest
                      </Button>
                    )}
                  </Group>
                  {payloadOpen && (
                    <Code
                      block
                      mt="xs"
                      style={{ maxHeight: 240, overflow: "auto" }}
                    >
                      {JSON.stringify(feedback.payload, null, 2)}
                    </Code>
                  )}
                </Alert>
              </Panel>
            )}

            {!feedback && saveMutation.isIdle && (
              <Panel position="bottom-right">
                <Text size="xs" c="dimmed">
                  Last draft ready:{" "}
                  {(currentPayloadPreview.blocks ?? []).length} blocks,{" "}
                  {(currentPayloadPreview.connections ?? []).length} edges
                </Text>
              </Panel>
            )}
          </ReactFlow>
        </Menu.ContextMenu>

        <Menu.Dropdown>
          <Menu.Sub>
            <Menu.Sub.Target>
              <Menu.Sub.Item>Add block</Menu.Sub.Item>
            </Menu.Sub.Target>

            <Menu.Sub.Dropdown>
              {blockTypes.map((blockType) => (
                <Menu.Item
                  key={
                    blockType.id.type === "builtin"
                      ? `builtin-${blockType.id.builtinId}`
                      : `user-${blockType.id.id}`
                  }
                  onClick={(event) => onAddBlock(event, blockType)}
                >
                  {blockType.signature.name}
                </Menu.Item>
              ))}
            </Menu.Sub.Dropdown>
          </Menu.Sub>
        </Menu.Dropdown>
      </Menu>
    </Box>
  );
};
