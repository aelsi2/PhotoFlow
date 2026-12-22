import type { Edge } from "@xyflow/react";

import type {
  Block,
  BlockDefinition,
  BlockTypeId,
  PipelineResponse,
  SavePipelineRequest,
} from "@/_generated/api";

import type { BlockNodeType } from "../components/block-node";

export interface BuildSavePipelineRequestParams {
  pipeline: PipelineResponse;
  version: number;
  nodes: BlockNodeType[];
  edges: Edge[];
}

function toBlockTypeId(def: BlockDefinition): BlockTypeId {
  if (def.id.type === "builtin") {
    return { type: "builtin", builtinId: def.id.builtinId };
  }
  return { type: "user", id: def.id.id };
}

export function buildSavePipelineRequest({
  pipeline,
  version,
  nodes,
  edges,
}: BuildSavePipelineRequestParams): SavePipelineRequest {
  const nodeIdToBlockId = new Map<string, number>();
  const blocks: Block[] = nodes.map((node, index) => {
    const blockId =
      typeof node.data.blockId === "number" ? node.data.blockId : index + 1;
    nodeIdToBlockId.set(node.id, blockId);

    return {
      id: blockId,
      typeId: toBlockTypeId(node.data.blockType),
      position: {
        x: node.position.x,
        y: node.position.y,
      },
      params: node.data.paramValues ?? {},
    };
  });

  const connections = edges
    .map((edge) => {
      const fromId = nodeIdToBlockId.get(edge.source);
      const toId = nodeIdToBlockId.get(edge.target);
      if (fromId === undefined || toId === undefined) return null;
      if (!edge.sourceHandle || !edge.targetHandle) return null;

      return {
        fromId,
        toId,
        fromPort: edge.sourceHandle,
        toPort: edge.targetHandle,
      };
    })
    .filter((item): item is NonNullable<typeof item> => item !== null);

  return {
    version,
    name: pipeline.name,
    directory: pipeline.directory ?? null,
    parameters: pipeline.parameters ?? [],
    blocks,
    connections,
  };
}
