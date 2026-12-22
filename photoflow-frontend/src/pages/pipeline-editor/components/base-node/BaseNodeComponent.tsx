import { Stack } from "@mantine/core";

import type { PropsWithChildren } from "react";

export const BaseNodeComponent = ({ children }: PropsWithChildren) => (
  <Stack
    bg="var(--mantine-color-body)"
    bd="1px solid var(--mantine-color-dimmed)"
    bdrs="md"
    maw="50em"
    p={0}
    gap={0}
    pos={"relative"}
    style={{ overflow: "hidden", overflowWrap: "anywhere" }}
  >
    {children}
  </Stack>
);
