import type { RestRequestConfig } from "mock-config-server";

import type { GetBlockTypeResponse } from "../src/_generated/api";

type BlockType = GetBlockTypeResponse;

const blockTypes: BlockType[] = [
  {
    id: {
      type: "builtin",
      builtinId: "IMPORT",
    },
    version: 1,
    signature: {
      name: "Import File",
      outputs: [
        {
          key: "file",
          label: "File",
          type: {
            pattern: {
              type: "anyFile",
            },
          },
        },
      ],
    },
    script: "",
  },
  {
    id: {
      type: "user",
      id: 1,
    },
    version: 2,
    signature: {
      name: "Gaussian Blur",
      isRoot: false,
      inputs: [
        {
          key: "in_1",
          label: "Original",
          required: false,
          constraint: {
            pattern: {
              type: "builtin",
              builtinId: "PNG",
            },
          },
        },
      ],
      outputs: [
        {
          key: "out_1",
          label: "Blured",
          type: {
            pattern: {
              type: "builtin",
              builtinId: "PNG",
            },
          },
        },
      ],
      params: [
        {
          key: "streghtness",
          label: "Streghtness",
          type: {
            type: "number",
          },
          defaultValue: {
            type: "number",
            value: 1,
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
