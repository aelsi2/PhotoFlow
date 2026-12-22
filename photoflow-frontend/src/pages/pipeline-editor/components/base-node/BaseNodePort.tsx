import { Box, Text } from "@mantine/core";
import { Handle, Position, type HandleProps } from "@xyflow/react";

interface BaseNodePortProps extends Omit<HandleProps, "position"> {
  hint: string;
}

export const BaseNodePort = ({ type, hint, ...props }: BaseNodePortProps) => {
  const position = type === "target" ? Position.Left : Position.Right;

  return (
    <Box pos="relative" px="xs">
      <Text ta={position}>{hint}</Text>
      <Handle type={type} position={position} {...props} />
    </Box>
  );
};
