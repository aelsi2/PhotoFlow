import { Box, getContrastColor, useMantineTheme } from "@mantine/core";

import type { PropsWithChildren } from "react";

export const BaseNodeHeader = ({ children }: PropsWithChildren) => {
  const theme = useMantineTheme();
  const textColor = getContrastColor({
    color: "dark",
    theme,
    autoContrast: true,
  });

  return (
    <Box bg="dark" c={textColor} px="xs" style={{ flex: "1 0 auto" }}>
      {children}
    </Box>
  );
};
