import type { RestRequestConfig } from "mock-config-server";

import type { GetBlockTypeResponse } from "../src/_generated/api";

type BlockType = GetBlockTypeResponse;

const blockTypes: BlockType[] = [
  {
    id: {
      type: "user",
      id: 1,
    },
    version: 2,
    signature: {
      name: "Custom",
      isRoot: false,
      inputs: [],
      outputs: [],
      params: [
        {
          key: "title",
          label: "Title",
          type: {
            type: "string",
            allowEmpty: true,
          },
          defaultValue: {
            type: "string",
            value: "Photo",
          },
          bindable: true,
        },
      ],
    },
    script:
      "blockType { name 'Custom' }\nparams { string('title').display('Title').defaultValue('Photo') }\nrun {}\n",
  },
];

export const configs: RestRequestConfig[] = [
  {
    path: "/block-types",
    method: "get",
    routes: [
      {
        data: [],
        interceptors: {
          response: () => blockTypes,
        },
      },
    ],
  },
  {
    path: "/block-types/:blockTypeId",
    method: "get",
    routes: [
      {
        entities: {
          params: {
            blockTypeId: {
              checkMode: "function",
              value: () => true,
            },
          },
        },
        data: {},
        interceptors: {
          response: (_, { request, setStatusCode }) => {
            const blockTypeId = request.params.blockTypeId;

            const blockType = blockTypes.find((blockType) => {
              if (blockType.id.type !== "builtin") return false;
              return blockType.id.builtinId === blockTypeId;
            });

            if (!blockType) {
              setStatusCode(404);
              return {};
            }

            return blockType;
          },
        },
      },
    ],
  },
];
