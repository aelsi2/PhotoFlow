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
import { getRouteApi } from "@tanstack/react-router";
import { addEdge, Background, Controls, Panel, ReactFlow } from "@xyflow/react";
import { isAxiosError } from "axios";
import { useCallback, useMemo, useRef, useState } from "react";

import {
  getPipelineByIdQueryKey,
  getPipelinesQueryKey,
  useGetBlockTypesSuspenseQuery,
  useGetPipelineByIdSuspenseQuery,
  usePutPipelineByIdMutation,
  type BlockDefinition,
  type PipelineResponse,
  type SavePipelineRequest,
} from "@/_generated/api";
import {
  zBlockTypeList,
  zGetPipelineByIdResponse,
} from "@/_generated/api/zod.gen";

import { BlockNode, type BlockNodeType } from "./components/block-node";
import { buildSavePipelineRequest } from "./lib/mapPipeline";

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

const editorRouteApi = getRouteApi("/pipelines/$pipelineId/editor");

type SaveFeedback = {
  kind: "success" | "conflict" | "error";
  title: string;
  message: string;
  payload: SavePipelineRequest;
} | null;

function extractChanges<T>(changeset: unknown): T[] {
  if (Array.isArray(changeset)) return changeset as T[];
  if (changeset && typeof changeset === "object") {
    const obj = changeset as Record<string, unknown>;
    if (Array.isArray(obj.changes)) return obj.changes as T[];
    if (Array.isArray(obj.items)) return obj.items as T[];

    const iterable = (changeset as { [Symbol.iterator]?: () => Iterator<T> })[
      Symbol.iterator
    ];
    if (typeof iterable === "function") {
      return Array.from(changeset as Iterable<T>);
    }
  }
  return [];
}

function buildInitialGraph(
  pipeline: PipelineResponse,
  blockTypes: BlockDefinition[],
): {
  nodes: AppNode[];
  edges: Edge[];
  nextBlockId: number;
} {
  const byBuiltin = new Map<string, BlockDefinition>();
  const byUserId = new Map<number, BlockDefinition>();
  for (const def of blockTypes) {
    if (def.id.type === "builtin") byBuiltin.set(def.id.builtinId, def);
    else byUserId.set(def.id.id, def);
  }

  let maxId = 0;
  const nodes: AppNode[] = (pipeline.blocks ?? []).map((b) => {
    if (b.id > maxId) maxId = b.id;
    const matched =
      b.typeId.type === "builtin"
        ? byBuiltin.get(b.typeId.builtinId)
        : byUserId.get(b.typeId.id);

    const fallbackDef: BlockDefinition = matched ?? {
      id: b.typeId,
      version: 1,
      script: null,
      signature: {
        name:
          b.typeId.type === "builtin"
            ? b.typeId.builtinId
            : `Block #${b.typeId.id}`,
        inputs: [],
        outputs: [],
        params: [],
      },
    };

    return {
      id: `b-${b.id}`,
      type: "block",
      position: b.position,
      data: {
        blockId: b.id,
        blockType: fallbackDef,
        paramValues: b.params ?? {},
      },
    };
  });

  const edges: Edge[] = (pipeline.connections ?? []).map((c, idx) => ({
    id: `e-${c.fromId}-${c.fromPort}-${c.toId}-${c.toPort}-${idx}`,
    source: `b-${c.fromId}`,
    target: `b-${c.toId}`,
    sourceHandle: c.fromPort,
    targetHandle: c.toPort,
  }));

  return { nodes, edges, nextBlockId: maxId + 1 };
}

interface PipelineEditorContentProps {
  pipelineId: number;
  pipeline: PipelineResponse;
  blockTypes: BlockDefinition[];
}

const PipelineEditorContent = ({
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
