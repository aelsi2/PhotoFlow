import type { Edge } from "@xyflow/react";

import type { BlockDefinition, PipelineResponse } from "@/_generated/api";

import type { BlockNodeType } from "../components/block-node";

export function extractChanges<T>(changeset: unknown): T[] {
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

export function buildInitialGraph(
  pipeline: PipelineResponse,
  blockTypes: BlockDefinition[],
): {
  nodes: BlockNodeType[];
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
  const nodes: BlockNodeType[] = (pipeline.blocks ?? []).map((b) => {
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
