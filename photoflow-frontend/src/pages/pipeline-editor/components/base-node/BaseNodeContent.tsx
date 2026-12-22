import { Box } from "@mantine/core";
import type { PropsWithChildren } from "react";

export const BaseNodeContent = ({ children }: PropsWithChildren) => (
  <Box px="xs" style={{ flex: "1 1 auto" }}>
    {children}
  </Box>
);
