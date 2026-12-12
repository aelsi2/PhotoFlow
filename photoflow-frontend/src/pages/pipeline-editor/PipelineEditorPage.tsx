import { Box, Menu } from "@mantine/core";
import { addEdge, Background, Controls, ReactFlow } from "@xyflow/react";
import { useCallback, useRef, useState } from "react";

import type {
  ReactFlowInstance,
  Node,
  Edge,
  OnNodesChange,
  OnEdgesChange,
  OnConnect,
} from "@xyflow/react";
import "@xyflow/react/style.css";

export const PipelineEditorPage = () => {
  const flowInstance = useRef<ReactFlowInstance<Node, Edge>>(undefined);
  const nodeIdCounter = useRef(1);
  const [nodes, setNodes] = useState<Node[]>([]);
  const [edges, setEdges] = useState<Edge[]>([]);

  const onNodesChange: OnNodesChange = useCallback(
    (changes) => setNodes((nodesSnapshot) => changes.applyTo(nodesSnapshot)),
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
  const onAddNode: React.MouseEventHandler = (event) => {
    const eventPosition = {
      x: event.clientX,
      y: event.clientY,
    };
    const position =
      flowInstance.current?.screenToFlowPosition(eventPosition) ??
      eventPosition;
    const node: Node = {
      id: `n${nodeIdCounter.current}`,
      position,
      data: { label: `Node ${nodeIdCounter.current}` },
    };

    setNodes([...nodes, node]);
    nodeIdCounter.current++;
  };

  return (
    <Box w="100%" h="100dvh">
      <Menu clickOutsideCapture>
        <Menu.ContextMenu>
          <ReactFlow
            onInit={(instance) => (flowInstance.current = instance)}
            nodes={nodes}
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
          <Menu.Item onClick={onAddNode}>Add node</Menu.Item>
        </Menu.Dropdown>
      </Menu>
    </Box>
  );
};
