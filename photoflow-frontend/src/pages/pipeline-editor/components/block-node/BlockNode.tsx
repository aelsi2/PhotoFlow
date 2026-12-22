import { Text } from "@mantine/core";
import { useReactFlow, type NodeProps } from "@xyflow/react";

import { BaseNode } from "../base-node";
import { ParameterField } from "../parameter-field/ParameterField";

import type { ParamValue } from "@/_generated/api";

import type { BlockNodeType } from "./types";

export const BlockNode = ({ id, data }: NodeProps<BlockNodeType>) => {
  const { updateNodeData } = useReactFlow<BlockNodeType>();

  const handleParamChange = (paramKey: string, nextValue: ParamValue) => {
    updateNodeData(id, (node) => ({
      ...node.data,
      paramValues: {
        ...node.data.paramValues,
        [paramKey]: nextValue,
      },
    }));
  };

  return (
    <BaseNode>
      <BaseNode.Header>
        <Text>{data.blockType.signature.name}</Text>
      </BaseNode.Header>
      <BaseNode.Content>
        {data.blockType.signature.outputs?.map((output) => (
          <BaseNode.Port
            type="source"
            key={output.key}
            id={output.key}
            hint={output.label}
          />
        ))}
        {data.blockType.signature.params?.map((param) => (
          <ParameterField
            key={param.key}
            parameter={param}
            value={data.paramValues?.[param.key]}
            onChange={(nextValue) => handleParamChange(param.key, nextValue)}
          />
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
};
