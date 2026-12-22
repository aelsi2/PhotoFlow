import {
  ActionIcon,
  Badge,
  Button,
  Group,
  Table,
  TextInput,
  Title,
} from "@mantine/core";
import { useQueryClient } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { Trash2 } from "lucide-react";
import { useState } from "react";

import {
  getBlockTypesQueryKey,
  useDeleteBlockTypeByIdMutation,
  useGetBlockTypesSuspenseQuery,
  usePostBlockTypesMutation,
  type CreateBlockType,
} from "@/_generated/api";
import { zBlockTypeList } from "@/_generated/api/zod.gen";

export const BlockTypesPage = () => {
  const queryClient = useQueryClient();
  const blockTypesQuery = useGetBlockTypesSuspenseQuery({
    params: {
      select: (data) =>
        zBlockTypeList
          .parse(data.data)
          .flatMap((blockType) =>
            blockType.id.type === "user"
              ? [{ ...blockType, id: blockType.id }]
              : [],
          ),
    },
  });
  const createBlockTypeMutation = usePostBlockTypesMutation({
    params: {
      onSuccess: () => {
        setNewBlockTypeData({ name: "" });
        return queryClient.invalidateQueries({
          queryKey: [getBlockTypesQueryKey],
        });
      },
    },
  });
  const deleteblockTypeMutation = useDeleteBlockTypeByIdMutation({
    params: {
      onSuccess: () =>
        queryClient.invalidateQueries({
          queryKey: [getBlockTypesQueryKey],
        }),
    },
  });
  const [newBlockTypeData, setNewBlockTypeData] = useState<CreateBlockType>({
    name: "",
  });

  return (
    <>
      <Group justify="space-between">
        <Group gap="xs">
          <Title order={2}>Block Types</Title>
          <Badge variant="light" size="lg">
            {blockTypesQuery.data.length}
          </Badge>
        </Group>
        <form
          onSubmit={(event) => {
            event.preventDefault();
            createBlockTypeMutation.mutate({
              body: newBlockTypeData,
            });
          }}
        >
          <Group>
            <TextInput
              value={newBlockTypeData.name}
              placeholder="New block type name"
              disabled={createBlockTypeMutation.isPending}
              onChange={(event) =>
                setNewBlockTypeData({
                  ...newBlockTypeData,
                  name: event.target.value,
                })
              }
            />
            <Button
              disabled={!newBlockTypeData.name.trim()}
              loading={createBlockTypeMutation.isPending}
              type="submit"
            >
              Create Block Type
            </Button>
          </Group>
        </form>
      </Group>
      <Table>
        <Table.Thead>
          <Table.Tr>
            <Table.Th>Id</Table.Th>
            <Table.Th>Name</Table.Th>
            <Table.Th w={1} />
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {blockTypesQuery.data.map((blockType) => (
            <Table.Tr key={blockType.id.id}>
              <Table.Td>{blockType.id.id}</Table.Td>
              <Table.Td>
                <Link
                  to="/block-types/$blockTypeId/editor"
                  params={{ blockTypeId: String(blockType.id.id) }}
                  style={{ color: "inherit" }}
                >
                  {blockType.signature.name}
                </Link>
              </Table.Td>
              <Table.Td>
                <ActionIcon
                  variant="subtle"
                  color="red"
                  aria-label={`Delete block type ${blockType.signature.name}`}
                  loading={
                    deleteblockTypeMutation.isPending &&
                    +deleteblockTypeMutation.variables?.path.id ===
                      blockType.id.id
                  }
                  disabled={deleteblockTypeMutation.isPending}
                  onClick={() =>
                    deleteblockTypeMutation.mutate({
                      path: { id: String(blockType.id.id) },
                    })
                  }
                >
                  <Trash2 size={16} />
                </ActionIcon>
              </Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
    </>
  );
};
