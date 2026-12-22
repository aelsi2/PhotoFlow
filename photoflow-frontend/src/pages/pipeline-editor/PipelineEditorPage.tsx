import { Box, Menu } from "@mantine/core";
import { addEdge, Background, Controls, ReactFlow } from "@xyflow/react";
import { useCallback, useRef, useState } from "react";

import {
  useGetBlockTypesSuspenseQuery,
  type BlockDefinition,
} from "@/_generated/api";
import { zBlockTypeList } from "@/_generated/api/zod.gen";

import { BlockNode, type BlockNodeType } from "./components/block-node";

import type {
  ReactFlowInstance,
  Edge,
  OnNodesChange,
  OnEdgesChange,
  OnConnect,
} from "@xyflow/react";

import "@xyflow/react/style.css";

type AppNode = BlockNodeType;

const nodeTypes = {
  block: BlockNode,
};

export const PipelineEditorPage = () => {
  const flowInstance = useRef<ReactFlowInstance<AppNode, Edge>>(undefined);
  const blockIdCounter = useRef(1);
  const [blocks, setBlocks] = useState<AppNode[]>([]);
  const [edges, setEdges] = useState<Edge[]>([]);

  const onNodesChange: OnNodesChange<AppNode> = useCallback(
    (changes) => setBlocks((nodesSnapshot) => changes.applyTo(nodesSnapshot)),
    [],
  );
  const onEdgesChange: OnEdgesChange = useCallback(
    (changes) => setEdges((edgesSnapshot) => changes.applyTo(edgesSnapshot)),
    [],
  );
  const onConnect: OnConnect = useCallback(
    (params) => setEdges((edgesSnapshot) => addEdge(params, edgesSnapshot)),
    [],
  );
  const onAddBlock = (
    event: React.MouseEvent<HTMLButtonElement>,
    blockType: BlockDefinition,
  ) => {
    const eventPosition = {
      x: event.clientX,
      y: event.clientY,
    };
    const position =
      flowInstance.current?.screenToFlowPosition(eventPosition) ??
      eventPosition;
    const node: BlockNodeType = {
      id: `n${blockIdCounter.current}`,
      type: "block",
      position,
      data: { blockType },
    };

    setBlocks([...blocks, node]);
    blockIdCounter.current++;
  };
  const blockTypesQuery = useGetBlockTypesSuspenseQuery({
    params: {
      select: (data) => zBlockTypeList.parse(data.data),
    },
  });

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
          </ReactFlow>
        </Menu.ContextMenu>

        <Menu.Dropdown>
          <Menu.Sub>
            <Menu.Sub.Target>
              <Menu.Sub.Item>Add block</Menu.Sub.Item>
            </Menu.Sub.Target>

            <Menu.Sub.Dropdown>
              {blockTypesQuery.data.map((blockType) => (
                <Menu.Item
                  key={blockType.id.type}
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
