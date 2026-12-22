import type { RestRequestConfig } from "mock-config-server";

import type {
  CreatePipelineRequest,
  PipelineResponse,
  SavePipelineRequest,
} from "../src/_generated/api";

type Pipeline = PipelineResponse;

let pipelines: Pipeline[] = [{ id: 1, name: "Do Work", version: 1 }];

let nextId = 1;

export const configs: RestRequestConfig[] = [
  {
    path: "/pipelines",
    method: "get",
    routes: [
      {
        data: [],
        interceptors: {
          response: () => pipelines,
        },
      },
    ],
  },
  {
    path: "/pipelines",
    method: "post",
    routes: [
      {
        data: {},
        interceptors: {
          response: (_, { request, setStatusCode }) => {
            const body = request.body as CreatePipelineRequest;

            const pipeline: Pipeline = {
              id: nextId++,
              name: body.name,
              version: 1,
              directory: null,
              parameters: [],
              blocks: [],
              connections: [],
            };

            pipelines.push(pipeline);
            setStatusCode(201);

            return pipeline;
          },
        },
      },
    ],
  },
  {
    path: "/pipelines/:pipelineId",
    method: "get",
    routes: [
      {
        entities: {
          params: {
            pipelineId: {
              checkMode: "function",
              value: (actualValue) => +actualValue > 0,
            },
          },
        },
        data: {},
        interceptors: {
          response: (_, { request, setStatusCode }) => {
            const pipelineId = +request.params.pipelineId;
            const pipeline = pipelines.find((p) => p.id === pipelineId);

            if (!pipeline) {
              setStatusCode(404);
              return { message: "Pipeline not found" };
            }

            return pipeline;
          },
        },
      },
    ],
  },
  {
    path: "/pipelines/:pipelineId",
    method: "delete",
    routes: [
      {
        entities: {
          params: {
            pipelineId: {
              checkMode: "function",
              value: (actualValue) => +actualValue > 0,
            },
          },
        },
        data: {},
        interceptors: {
          response: (_, { request, setStatusCode }) => {
            const pipelineId = +request.params.pipelineId;
            const pipeline = pipelines.find((p) => p.id === pipelineId);

            if (!pipeline) {
              setStatusCode(404);
              return { message: "Pipeline not found" };
            }

            pipelines = pipelines.filter((p) => p.id !== pipelineId);
            setStatusCode(204);
          },
        },
      },
    ],
  },
  {
    path: "/pipelines/:pipelineId",
    method: "put",
    routes: [
      {
        entities: {
          params: {
            pipelineId: {
              checkMode: "function",
              value: (actualValue) => +actualValue > 0,
            },
          },
        },
        data: {},
        interceptors: {
          response: (_, { request, setStatusCode }) => {
            const pipelineId = +request.params.pipelineId;
            const body = request.body as SavePipelineRequest;
            const pipelineIndex = pipelines.findIndex(
              (p) => p.id === pipelineId,
            );

            if (pipelineIndex === -1) {
              setStatusCode(404);
              return { message: "Pipeline not found" };
            }

            const updatedPipeline: Pipeline = {
              id: pipelineId,
              name: body.name ?? pipelines[pipelineIndex].name,
              version: body.version ?? pipelines[pipelineIndex].version,
              directory: body.directory ?? pipelines[pipelineIndex].directory,
              parameters:
                body.parameters ?? pipelines[pipelineIndex].parameters,
              blocks: body.blocks ?? pipelines[pipelineIndex].blocks,
              connections:
                body.connections ?? pipelines[pipelineIndex].connections,
            };
            pipelines[pipelineIndex] = updatedPipeline;
            return updatedPipeline;
          },
        },
      },
    ],
  },
];
