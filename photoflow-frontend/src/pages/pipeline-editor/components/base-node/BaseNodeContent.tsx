import { Stack } from "@mantine/core";

import type { PropsWithChildren } from "react";

export const BaseNodeContent = ({ children }: PropsWithChildren) => (
  <Stack gap="xs" px="xs" style={{ flex: "1 1 auto" }}>
    {children}
  </Stack>
);
