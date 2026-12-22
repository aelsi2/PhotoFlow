import type { RestRequestConfig } from "mock-config-server";
import type { GetBlockTypeResponse } from "../src/_generated/api";

type BlockType = GetBlockTypeResponse;

let blockTypes: BlockType[] = [
  {
    id: {
      type: "builtin",
      builtinId: "IMPORT"
    },
    version: 0,
    signature: {
      name: "name",
      isRoot: false,
      inputs: [
        {
          key: "key",
          label: "label",
          constraint: {},
          required: false
        }
      ],
      outputs: [
        {
          key: "key",
          label: "label",
          type: {}
        }
      ],
      params: [
        {
          key: "key",
          label: "label",
          type: {},
          bindable: false
        }
      ]
    },
    action: "action"
  },
  {
    id: {
      type: "user",
      id: 1
    },
    version: 0,
    signature: {
      name: "name",
      isRoot: false,
      inputs: [
        {
          key: "key",
          label: "label",
          constraint: {},
          required: false
        }
      ],
      outputs: [
        {
          key: "key",
          label: "label",
          type: {}
        }
      ],
      params: [
        {
          key: "key",
          label: "label",
          type: {},
          bindable: false
        }
      ]
    },
    action: "action"
  }
]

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