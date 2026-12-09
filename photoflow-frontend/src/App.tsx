import { AppShell } from "@mantine/core";
import { Outlet } from "@tanstack/react-router";

import { SidebarContent } from "./components/sidebar";

export const App = () => (
  <AppShell
    navbar={{ width: { base: 200, md: 250, lg: 300 }, breakpoint: "sm" }}
    padding="md"
  >
    <AppShell.Navbar>
      <SidebarContent />
    </AppShell.Navbar>
    <AppShell.Main>
      <Outlet />
    </AppShell.Main>
  </AppShell>
);
