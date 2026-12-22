import {
  Alert,
  Badge,
  Box,
  Button,
  Divider,
  Group,
  Paper,
  Stack,
  Text,
  Title,
} from "@mantine/core";
import { getRouteApi } from "@tanstack/react-router";
import { useEffect, useEffectEvent, useMemo, useRef, useState } from "react";
import SyntaxHighlighter from "react-syntax-highlighter";
import { atomOneDark } from "react-syntax-highlighter/dist/esm/styles/hljs";

import {
  useGetBlockTypeByIdSuspenseQuery,
  usePutBlockTypeByIdMutation,
} from "@/_generated/api";
import { zBlockDefinition } from "@/_generated/api/zod.gen";

import {
  findScriptErrors,
  INITIAL_SCRIPT,
  parseGroovyBlockSpec,
} from "./lib/groovyDsl";

type SaveNotice = {
  kind: "error" | "success";
  title: string;
  message: string;
} | null;

const SHARED_EDITOR_STYLE = {
  fontFamily: "ui-monospace, SFMono-Regular, Menlo, monospace",
  fontSize: 13,
  lineHeight: 1.55,
  padding: "12px",
  margin: 0,
  border: 0,
  whiteSpace: "pre" as const,
  tabSize: 2,
};

const blockTypeEditorRouteApi = getRouteApi("/block-types/$blockTypeId/editor");

export const BlockTypeEditorPage = () => {
  const params = blockTypeEditorRouteApi.useParams();
  const blockTypeQuery = useGetBlockTypeByIdSuspenseQuery({
    request: {
      path: {
        id: params.blockTypeId,
      },
    },
    params: {
      select: (data) => zBlockDefinition.parse(data.data),
    },
  });
  const [script, setScript] = useState<string>(
    blockTypeQuery.data.script ?? INITIAL_SCRIPT,
  );
  const [notice, setNotice] = useState<SaveNotice>(null);
  const overlayRef = useRef<HTMLDivElement | null>(null);

  const scriptErrors = useMemo(() => findScriptErrors(script), [script]);
  const spec = useMemo(() => parseGroovyBlockSpec(script), [script]);

  const saveBlockTypeMutation = usePutBlockTypeByIdMutation({});

  const handleSave = () => {
    if (scriptErrors.length > 0) {
      setNotice({
        kind: "error",
        title: "Cannot save block type",
        message: scriptErrors.join("; "),
      });
      return;
    }
    saveBlockTypeMutation.mutate({
      body: {
        version: blockTypeQuery.data.version,
        script: script,
      },
      path: {
        id:
          blockTypeQuery.data.id.type === "user"
            ? String(blockTypeQuery.data.id.id)
            : blockTypeQuery.data.id.builtinId,
      },
    });
    setNotice({
      kind: "success",
      title: "Saved",
      message: `Block type "${spec.name ?? "Untitled block"}" saved`,
    });
  };

  const onSaveShortcut = useEffectEvent(() => {
    handleSave();
  });

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "s") {
        e.preventDefault();
        onSaveShortcut();
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, []);
  return (
    <Box
      p="md"
      h="100dvh"
      style={{ display: "flex", flexDirection: "column", overflow: "hidden" }}
    >
      {notice && (
        <Alert
          mb="md"
          color={notice.kind === "error" ? "red" : "green"}
          title={notice.title}
          withCloseButton
          onClose={() => setNotice(null)}
        >
          {notice.message}
        </Alert>
      )}

      <Group justify="space-between" mb="md">
        <Group gap="sm">
          <Title order={4}>{spec.name ?? "Untitled block"}</Title>
          {spec.isRoot !== undefined && (
            <Badge variant="light" color={spec.isRoot ? "blue" : "gray"}>
              {spec.isRoot ? "root" : "non-root"}
            </Badge>
          )}
          {scriptErrors.length > 0 && (
            <Badge color="red" variant="light">
              {scriptErrors.length} script issue(s)
            </Badge>
          )}
        </Group>
        <Button onClick={handleSave}>Save (Ctrl+S)</Button>
      </Group>

      <Group
        align="stretch"
        gap="md"
        wrap="nowrap"
        style={{ flex: 1, minHeight: 0 }}
      >
        <Paper
          withBorder
          p="md"
          style={{
            flex: "1 1 62%",
            minWidth: 0,
            display: "flex",
            flexDirection: "column",
            overflow: "hidden",
          }}
        >
          <Title order={5} mb="xs">
            Groovy script
          </Title>

          <Box
            style={{
              position: "relative",
              flex: 1,
              minHeight: 0,
              borderRadius: 6,
              backgroundColor: "#282c34",
              border: "1px solid #373A40",
              overflow: "hidden",
            }}
          >
            <div
              ref={overlayRef}
              aria-hidden="true"
              style={{
                position: "absolute",
                inset: 0,
                overflow: "auto",
                pointerEvents: "none",
              }}
            >
              <SyntaxHighlighter
                language="groovy"
                style={atomOneDark}
                customStyle={{
                  ...SHARED_EDITOR_STYLE,
                  background: "transparent",
                  minHeight: "100%",
                  overflow: "visible",
                }}
              >
                {script.endsWith("\n") ? `${script} ` : script}
              </SyntaxHighlighter>
            </div>

            <textarea
              spellCheck={false}
              value={script}
              onChange={(e) => {
                const value = e.currentTarget.value;
                setScript(value);
              }}
              onScroll={(e) => {
                if (!overlayRef.current) return;
                overlayRef.current.scrollTop = e.currentTarget.scrollTop;
                overlayRef.current.scrollLeft = e.currentTarget.scrollLeft;
              }}
              style={{
                ...SHARED_EDITOR_STYLE,
                position: "absolute",
                inset: 0,
                width: "100%",
                height: "100%",
                overflow: "auto",
                resize: "none",
                outline: "none",
                backgroundColor: "transparent",
                color: "transparent",
                caretColor: "#ffffff",
              }}
            />
          </Box>

          {scriptErrors.length > 0 && (
            <Stack gap={4} mt="xs">
              {scriptErrors.map((err) => (
                <Text key={err} size="xs" c="red">
                  {err}
                </Text>
              ))}
            </Stack>
          )}
        </Paper>

        <Paper
          withBorder
          p="md"
          style={{
            flex: "0 0 400px",
            maxWidth: "38%",
            display: "flex",
            flexDirection: "column",
            overflow: "auto",
          }}
        >
          <Title order={5} mb="xs">
            Block preview
          </Title>

          <Paper withBorder p="md">
            <Group justify="space-between" align="flex-start" mb="xs">
              <Box>
                <Text fw={700}>{spec.name ?? "Untitled block"}</Text>
                <Text size="xs" c="dimmed">
                  {spec.hasRunBlock ? "run { ... } present" : "no run block"}
                </Text>
              </Box>
              {spec.isRoot && (
                <Badge size="xs" variant="outline">
                  root
                </Badge>
              )}
            </Group>

            <Divider my="xs" />

            <Stack gap="sm">
              <Box>
                <Group justify="space-between" mb={4}>
                  <Text size="xs" fw={600} c="dimmed">
                    Inputs ({spec.inputs.length})
                  </Text>
                  {spec.hasConditionalInputs && (
                    <Badge size="xs" color="yellow" variant="light">
                      has if(...)
                    </Badge>
                  )}
                </Group>
                <Stack gap={4}>
                  {spec.inputs.length === 0 ? (
                    <Text size="xs" c="dimmed">
                      —
                    </Text>
                  ) : (
                    spec.inputs.map((port) => (
                      <Paper
                        key={`${port.name}-${port.conditional}`}
                        withBorder
                        p={6}
                      >
                        <Group justify="space-between" gap="xs">
                          <Text size="xs" fw={600}>
                            {port.display ?? port.name}
                            {port.display ? ` (${port.name})` : ""}
                          </Text>
                          {port.conditional && (
                            <Badge size="xs" color="yellow" variant="light">
                              conditional
                            </Badge>
                          )}
                        </Group>
                        {port.typeExpr && (
                          <Text
                            size="xs"
                            c="dimmed"
                            style={{ wordBreak: "break-word" }}
                          >
                            {port.typeExpr}
                          </Text>
                        )}
                        {port.tags.length > 0 && (
                          <Text size="xs" c="dimmed">
                            tags: {port.tags.join(", ")}
                          </Text>
                        )}
                      </Paper>
                    ))
                  )}
                </Stack>
              </Box>

              <Box>
                <Text size="xs" fw={600} c="dimmed" mb={4}>
                  Outputs ({spec.outputs.length})
                </Text>
                <Stack gap={4}>
                  {spec.outputs.length === 0 ? (
                    <Text size="xs" c="dimmed">
                      —
                    </Text>
                  ) : (
                    spec.outputs.map((port) => (
                      <Paper key={port.name} withBorder p={6}>
                        <Text size="xs" fw={600}>
                          {port.display ?? port.name}
                        </Text>
                        {port.typeExpr && (
                          <Text
                            size="xs"
                            c="dimmed"
                            style={{ wordBreak: "break-word" }}
                          >
                            {port.typeExpr}
                          </Text>
                        )}
                        {port.tags.length > 0 && (
                          <Text size="xs" c="dimmed">
                            tags: {port.tags.join(", ")}
                          </Text>
                        )}
                      </Paper>
                    ))
                  )}
                </Stack>
              </Box>

              <Box>
                <Text size="xs" fw={600} c="dimmed" mb={4}>
                  Params ({spec.params.length})
                </Text>
                <Stack gap={4}>
                  {spec.params.length === 0 ? (
                    <Text size="xs" c="dimmed">
                      —
                    </Text>
                  ) : (
                    spec.params.map((p) => (
                      <Paper key={p.name} withBorder p={6}>
                        <Group justify="space-between" gap="xs">
                          <Text size="xs" fw={600}>
                            {p.display ?? p.name}
                          </Text>
                          <Badge size="xs" variant="light">
                            {p.kind}
                          </Badge>
                        </Group>
                        {p.extra && (
                          <Text size="xs" c="dimmed">
                            {p.extra}
                          </Text>
                        )}
                      </Paper>
                    ))
                  )}
                </Stack>
              </Box>

              {spec.enums.length > 0 && (
                <Text size="xs" c="dimmed">
                  Enums: {spec.enums.join(", ")}
                </Text>
              )}
            </Stack>
          </Paper>
        </Paper>
      </Group>
    </Box>
  );
};
