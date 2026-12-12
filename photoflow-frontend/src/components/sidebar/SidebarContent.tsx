import { AppShell, Text } from "@mantine/core";
import { NavLink, type NavLinkProps } from "@mantine/core";
import { createLink } from "@tanstack/react-router";
import { DiagramFlowHorizontal } from "lucide-react";
import { forwardRef } from "react";

const MantineNavLinkComponent = forwardRef<HTMLAnchorElement, NavLinkProps>(
  (props, ref) => {
    return <NavLink ref={ref} {...props} />;
  },
);

const AppNavLink = createLink(MantineNavLinkComponent);

export const SidebarContent = () => (
  <>
    <AppShell.Section p="md">
      <Text size="xl" fw={700}>
        PhotoFlow
      </Text>
    </AppShell.Section>
    <AppShell.Section grow px="md">
      <AppNavLink
        label="Pipelines"
        leftSection={<DiagramFlowHorizontal />}
        to="/pipelines"
        bdrs="md"
      />
    </AppShell.Section>
  </>
);
