import type { Node } from "@xyflow/react";

import type { BlockDefinition, ParamValue } from "@/_generated/api";

export type BlockParamValues = Record<string, ParamValue>;

export interface BlockNodeData extends Record<string, unknown> {
  blockId: number;
  blockType: BlockDefinition;
  paramValues: BlockParamValues;
}

export type BlockNodeType = Node<BlockNodeData, "block">;
