import { NavLink, AppShell, Text, type NavLinkProps } from "@mantine/core";
import { createLink, type LinkComponent } from "@tanstack/react-router";
import { DiagramFlowHorizontal, SquareTextAlignBottomLeft } from "lucide-react";

interface MantineNavLinkProps extends Omit<NavLinkProps, "href"> {
  ref?: React.Ref<HTMLAnchorElement>;
}

const MantineNavLinkComponent = (props: MantineNavLinkProps) => (
  <NavLink component="a" {...props} />
);

const CreatedNavLinkComponent = createLink(MantineNavLinkComponent);

const AppNavLink: LinkComponent<typeof MantineNavLinkComponent> = (props) => (
  <CreatedNavLinkComponent preload="intent" {...props} />
);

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
      <AppNavLink
        label="Block Types"
        leftSection={<SquareTextAlignBottomLeft />}
        to="/block-types"
        bdrs="md"
      />
    </AppShell.Section>
  </>
);
