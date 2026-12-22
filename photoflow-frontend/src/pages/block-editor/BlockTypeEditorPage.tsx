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
import { useEffect, useMemo, useRef, useState } from "react";
import type { ReactNode } from "react";

type SaveNotice = {
  kind: "error" | "success";
  title: string;
  message: string;
} | null;

type ParsedParam = {
  kind: string;
  name: string;
  display?: string;
  extra?: string;
};

type ParsedPort = {
  name: string;
  display?: string;
  typeExpr?: string;
  tags: string[];
  conditional?: boolean;
};

type ParsedBlockSpec = {
  name?: string;
  isRoot?: boolean;
  params: ParsedParam[];
  inputs: ParsedPort[];
  outputs: ParsedPort[];
  hasConditionalInputs: boolean;
  enums: string[];
  hasRunBlock: boolean;
};

const INITIAL_SCRIPT = `blockType {
  name "My cool block"
  isRoot true
}

params {
  boolean "foo" display("Foo") // display is optional, the default label is the same as the key
  file "bar" display("Bar") type(Types.JPEG)
  string "baz"
  number "fizbaz" range(0, 100) default(0) // range and default are optional
  list.file("fiz") type(Types.PNG)
  choice "foobar" variants(MY_ENUM) default("a")
}

inputs {
  input "input" display("Input") type(Types.PNG | Types.JPEG) tags { // | means union of types
    require "denoise"
    exclude "blur"
  }
  if (inputs["input"].type.sub(Types.PNG)) {
      input "mask" type(Types.list(Types.RAW))
      // Checked that the first input has PNG connected to it
      // Adding another input
  }
}

outputs {
  output "output" type(Types.PNG | Types.JPEG) tags {
    with inputs["input"].tags // Can reference inputs
  }
}

run {
  def inputDeclType = inputs["input"].declType       // From the inputs block
  def inputActualType = inputs["input"].type         // The actual artifact type
  def inputPath = inputs["input"].getPath()
  def param = params["foo"]                          // Converted to primitive groovy types
  def outPath = outputs["output"].getPath(Types.PNG) // Specify the actual type, if the outputs block did not set a specific FileType
  
  sh "cat", inputPath, stdOut: outPath
}

MY_ENUM = choice {
  variant "a"
  variant "b"
}`;

const DSL_TOKEN_REGEX =
  /(\/\/[^\n]*|"(?:\\.|[^"\\])*"|\b(?:blockType|params|inputs|outputs|run|choice|variant|if|else|def|return|sh|true|false|null)\b|\b(?:boolean|file|string|number|list|input|output|name|isRoot|display|type|range|default|variants|tags|require|exclude|with)\b|\bTypes\.[A-Za-z0-9_]+|\b\d+(?:\.\d+)?\b)/g;

const SECTION_KEYWORDS = new Set([
  "blockType",
  "params",
  "inputs",
  "outputs",
  "run",
  "choice",
  "variant",
  "if",
  "else",
  "def",
  "return",
  "sh",
]);

const FIELD_KEYWORDS = new Set([
  "boolean",
  "file",
  "string",
  "number",
  "list",
  "input",
  "output",
  "name",
  "isRoot",
  "display",
  "type",
  "range",
  "default",
  "variants",
  "tags",
  "require",
  "exclude",
  "with",
]);

function highlightGroovyDsl(code: string): ReactNode[] {
  const parts: ReactNode[] = [];
  let lastIndex = 0;
  let key = 0;

  for (const match of code.matchAll(DSL_TOKEN_REGEX)) {
    const token = match[0];
    const index = match.index ?? 0;

    if (index > lastIndex) {
      parts.push(code.slice(lastIndex, index));
    }

    let color = "#e5e7eb";
    if (token.startsWith("//")) {
      color = "#6b7280";
    } else if (token.startsWith('"')) {
      color = "#86efac";
    } else if (token === "true" || token === "false" || token === "null") {
      color = "#fb923c";
    } else if (/^\d/.test(token)) {
      color = "#fbbf24";
    } else if (token.startsWith("Types.")) {
      color = "#67e8f9";
    } else if (SECTION_KEYWORDS.has(token)) {
      color = "#c084fc";
    } else if (FIELD_KEYWORDS.has(token)) {
      color = "#60a5fa";
    }

    parts.push(
      <span key={key++} style={{ color }}>
        {token}
      </span>,
    );

    lastIndex = index + token.length;
  }

  if (lastIndex < code.length) {
    parts.push(code.slice(lastIndex));
  }

  if (code.endsWith("\n")) {
    parts.push("\n");
  }

  return parts;
}

function stripLineComments(source: string): string {
  return source.replace(/\/\/.*$/gm, "");
}

function extractBraceBlock(source: string, headerPattern: RegExp): string | null {
  const match = headerPattern.exec(source);
  if (!match) return null;

  const openIndex = source.indexOf("{", match.index);
  if (openIndex === -1) return null;

  let depth = 0;
  for (let i = openIndex; i < source.length; i++) {
    const ch = source[i];
    if (ch === "{") depth++;
    else if (ch === "}") {
      depth--;
      if (depth === 0) {
        return source.slice(openIndex + 1, i);
      }
    }
  }
  return null;
}

function parseParamsBlock(body: string | null): ParsedParam[] {
  if (!body) return [];
  const clean = stripLineComments(body);
  const result: ParsedParam[] = [];

  for (const rawLine of clean.split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line) continue;

    const listMatch = /^(list\.[a-zA-Z0-9_]+)\("([^"]+)"\)(.*)$/.exec(line);
    if (listMatch) {
      const [, kind, name, rest] = listMatch;
      const type = /type\(([^)]+)\)/.exec(rest)?.[1]?.trim();
      result.push({
        kind,
        name,
        extra: type ? `type: ${type}` : undefined,
      });
      continue;
    }

    const paramMatch = /^([a-zA-Z0-9_]+)\s+"([^"]+)"(.*)$/.exec(line);
    if (!paramMatch) continue;

    const [, kind, name, rest] = paramMatch;
    const display = /display\("([^"]+)"\)/.exec(rest)?.[1];
    const range = /range\(([^)]+)\)/.exec(rest)?.[1]?.trim();
    const defVal = /default\(([^)]+)\)/.exec(rest)?.[1]?.trim();
    const variants = /variants\(([^)]+)\)/.exec(rest)?.[1]?.trim();
    const type = /type\(([^)]+)\)/.exec(rest)?.[1]?.trim();

    const extras = [
      type ? `type: ${type}` : null,
      range ? `range: ${range}` : null,
      variants ? `variants: ${variants}` : null,
      defVal ? `default: ${defVal}` : null,
    ].filter(Boolean);

    result.push({
      kind,
      name,
      display,
      extra: extras.length > 0 ? extras.join(", ") : undefined,
    });
  }

  return result;
}

function parsePortsFromSection(
  body: string | null,
  keyword: "input" | "output",
): { ports: ParsedPort[]; hasConditional: boolean } {
  if (!body) return { ports: [], hasConditional: false };

  const clean = stripLineComments(body);
  const ports: ParsedPort[] = [];
  let hasConditional = false;

  const entryRegex = new RegExp(
    `\\b${keyword}\\s+"([^"]+)"([^\\n{]*)(?:\\{([\\s\\S]*?)\\})?`,
    "g",
  );

  for (const match of clean.matchAll(entryRegex)) {
    const [, name, headRest = "", innerBlock = ""] = match;
    const beforeIndex = match.index ?? 0;
    const prefix = clean.slice(0, beforeIndex);
    const isInsideIf = /\bif\s*\([^)]*\)\s*\{[^}]*$/.test(prefix);
    if (isInsideIf) hasConditional = true;

    const display = /display\("([^"]+)"\)/.exec(headRest)?.[1];
    const typeExpr = /type\((.+)\)\s*$/.exec(headRest.trim())?.[1]?.trim();

    const tags: string[] = [];
    for (const m of innerBlock.matchAll(/\brequire\s+"([^"]+)"/g)) {
      tags.push(`+${m[1]}`);
    }
    for (const m of innerBlock.matchAll(/\bexclude\s+"([^"]+)"/g)) {
      tags.push(`-${m[1]}`);
    }
    for (const m of innerBlock.matchAll(/\bwith\s+([^\n;]+)/g)) {
      tags.push(`with ${m[1].trim()}`);
    }

    ports.push({
      name,
      display,
      typeExpr,
      tags,
      conditional: isInsideIf,
    });
  }

  if (/\bif\s*\(/.test(clean)) {
    hasConditional = true;
  }

  return { ports, hasConditional };
}

function parseGroovyBlockSpec(script: string): ParsedBlockSpec {
  const clean = stripLineComments(script);

  const blockTypeBody = extractBraceBlock(clean, /\bblockType\s*\{/);
  const name = blockTypeBody
    ? /\bname\s+"([^"]+)"/.exec(blockTypeBody)?.[1]
    : undefined;
  const rootRaw = blockTypeBody
    ? /\bisRoot\s+(true|false)/.exec(blockTypeBody)?.[1]
    : undefined;

  const paramsBody = extractBraceBlock(clean, /\bparams\s*\{/);
  const inputsBody = extractBraceBlock(clean, /\binputs\s*\{/);
  const outputsBody = extractBraceBlock(clean, /\boutputs\s*\{/);
  const hasRunBlock = /\brun\s*\{/.test(clean);

  const parsedInputs = parsePortsFromSection(inputsBody, "input");
  const parsedOutputs = parsePortsFromSection(outputsBody, "output");

  const enums = Array.from(clean.matchAll(/\b([A-Z0-9_]+)\s*=\s*choice\s*\{/g)).map(
    (m) => m[1],
  );

  return {
    name,
    isRoot: rootRaw === undefined ? undefined : rootRaw === "true",
    params: parseParamsBlock(paramsBody),
    inputs: parsedInputs.ports,
    outputs: parsedOutputs.ports,
    hasConditionalInputs: parsedInputs.hasConditional,
    enums,
    hasRunBlock,
  };
}

function findScriptErrors(script: string): string[] {
  const errors: string[] = [];
  const opens = (script.match(/\{/g) ?? []).length;
  const closes = (script.match(/\}/g) ?? []).length;
  if (opens !== closes) {
    errors.push(`Unbalanced braces: ${opens} '{' vs ${closes} '}'`);
  }
  if (!script.trim()) {
    errors.push("Groovy script cannot be empty");
  }
  return errors;
}

const SHARED_EDITOR_STYLE = {
  fontFamily: "ui-monospace, SFMono-Regular, Menlo, monospace",
  fontSize: 13,
  lineHeight: "1.55",
  padding: "12px",
  margin: 0,
  border: 0,
  whiteSpace: "pre" as const,
  tabSize: 2,
};

export const BlockTypeEditorPage = () => {
  const [script, setScript] = useState(INITIAL_SCRIPT);
  const [notice, setNotice] = useState<SaveNotice>(null);
  const preRef = useRef<HTMLPreElement | null>(null);

  const scriptErrors = useMemo(() => findScriptErrors(script), [script]);
  const spec = useMemo(() => parseGroovyBlockSpec(script), [script]);
  const highlighted = useMemo(() => highlightGroovyDsl(script), [script]);

  const handleSave = () => {
    if (scriptErrors.length > 0) {
      setNotice({
        kind: "error",
        title: "Cannot save block type",
        message: scriptErrors.join("; "),
      });
      return;
    }
    setNotice({
      kind: "success",
      title: "Saved (draft)",
      message: `Block type "${spec.name ?? "Untitled block"}" saved locally`,
    });
  };

  const saveRef = useRef(handleSave);
  saveRef.current = handleSave;

  useEffect(() => {
    if (!notice) return;
    const timer = window.setTimeout(() => setNotice(null), 4000);
    return () => window.clearTimeout(timer);
  }, [notice]);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "s") {
        e.preventDefault();
        saveRef.current();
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
          <Title order={4}>{spec.name || "Untitled block"}</Title>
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
              backgroundColor: "#141517",
              border: "1px solid #373A40",
              overflow: "hidden",
            }}
          >
            <pre
              ref={preRef}
              aria-hidden="true"
              style={{
                ...SHARED_EDITOR_STYLE,
                position: "absolute",
                inset: 0,
                overflow: "auto",
                pointerEvents: "none",
                color: "#e5e7eb",
              }}
            >
              {highlighted}
            </pre>

            <textarea
              spellCheck={false}
              value={script}
              onChange={(e) => {
                const value = e.currentTarget.value;
                setScript(value);
              }}
              onScroll={(e) => {
                if (!preRef.current) return;
                preRef.current.scrollTop = e.currentTarget.scrollTop;
                preRef.current.scrollLeft = e.currentTarget.scrollLeft;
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
                <Text fw={700}>{spec.name || "Untitled block"}</Text>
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
                      <Paper key={`${port.name}-${port.conditional}`} withBorder p={6}>
                        <Group justify="space-between" gap="xs">
                          <Text size="xs" fw={600}>
                            {port.display || port.name}
                            {port.display ? ` (${port.name})` : ""}
                          </Text>
                          {port.conditional && (
                            <Badge size="xs" color="yellow" variant="light">
                              conditional
                            </Badge>
                          )}
                        </Group>
                        {port.typeExpr && (
                          <Text size="xs" c="dimmed" style={{ wordBreak: "break-word" }}>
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
                          {port.display || port.name}
                        </Text>
                        {port.typeExpr && (
                          <Text size="xs" c="dimmed" style={{ wordBreak: "break-word" }}>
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
                            {p.display || p.name}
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