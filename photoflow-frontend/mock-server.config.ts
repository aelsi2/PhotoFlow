import type { FlatMockServerConfig } from "mock-config-server";
import { configs as pipelinesConfigs } from "./mock/pipelines";
import { configs as blockTypesConfigs } from "./mock/blockTypes";

const mockServerConfig: FlatMockServerConfig = [
  {
    baseUrl: "/api/v1/",
    port: 8080,
  },
  {
    configs: [
      ...pipelinesConfigs,
      ...blockTypesConfigs,
    ]
  }
];

export default mockServerConfig;
