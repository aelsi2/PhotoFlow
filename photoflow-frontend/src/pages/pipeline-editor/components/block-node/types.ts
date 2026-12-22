import type { Node } from "@xyflow/react";

import type { BlockDefinition } from "@/_generated/api";

interface BlockNodeData extends Record<string, unknown> {
  blockType: BlockDefinition;
}

export type BlockNodeType = Node<BlockNodeData, "block">;
