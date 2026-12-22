import { Text } from "@mantine/core";
import { type NodeProps } from "@xyflow/react";

import { BaseNode } from "../base-node";
import { ParameterField } from "../parameter-field/ParameterField";

import type { BlockNodeType } from "./types";

export const BlockNode = ({ data }: NodeProps<BlockNodeType>) => (
  <BaseNode>
    <BaseNode.Header>
      <Text>{data.blockType.signature.name}</Text>
    </BaseNode.Header>
    <BaseNode.Content>
      {data.blockType.signature.outputs?.map((output) => (
        <BaseNode.Port
          type="source"
          key={output.label}
          id={output.key}
          hint={output.label}
        />
      ))}
      {data.blockType.signature.params?.map((param) => (
        <ParameterField key={param.key} parameter={param} />
      ))}
      {data.blockType.signature.inputs?.map((input) => (
        <BaseNode.Port
          type="target"
          key={input.label}
          id={input.key}
          hint={input.label}
        />
      ))}
    </BaseNode.Content>
  </BaseNode>
);
