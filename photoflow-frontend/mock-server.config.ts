import { configs as blockTypesConfigs } from "./mock/blockTypes";
import { configs as pipelinesConfigs } from "./mock/pipelines";

import type { FlatMockServerConfig } from "mock-config-server";

const mockServerConfig: FlatMockServerConfig = [
  {
    baseUrl: "/api/v1/",
    port: 8080,
  },
  {
    configs: [...pipelinesConfigs, ...blockTypesConfigs],
  },
];

export default mockServerConfig;
