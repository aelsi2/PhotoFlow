export interface ParsedParam {
  kind: string;
  name: string;
  display?: string;
  extra?: string;
}

export interface ParsedPort {
  name: string;
  display?: string;
  typeExpr?: string;
  tags: string[];
  conditional?: boolean;
}

export interface ParsedBlockSpec {
  name?: string;
  isRoot?: boolean;
  params: ParsedParam[];
  inputs: ParsedPort[];
  outputs: ParsedPort[];
  hasConditionalInputs: boolean;
  enums: string[];
  hasRunBlock: boolean;
}

export const INITIAL_SCRIPT = `blockType {
    name "Scale Image (ImageMagick)"
    root false
}

params {
    number "scale" display("Scale (%)") min(1) max(500) defaultValue(50)
}

inputs {
    input "image" type(Types.PNG | Types.JPEG | Types.TIFF | Types.WEBP)
}

outputs {
    output "scaled" type(Types.PNG | Types.JPEG | Types.TIFF | Types.WEBP) tags {
        with inputs["image"].tags
    }
}

run {
    def inPath = inputs["image"].path
    def outPath = outputs["scaled"].getPath(inputs["image"].type)
    def pct = "\${params["scale"]}%"

    sh "magick", inPath, "-resize", pct, outPath
}`;

function stripLineComments(source: string): string {
  return source.replace(/\/\/.*$/gm, "");
}

function extractBraceBlock(
  source: string,
  headerPattern: RegExp,
): string | null {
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
    const minVal = /min\(([^)]+)\)/.exec(rest)?.[1]?.trim();
    const maxVal = /max\(([^)]+)\)/.exec(rest)?.[1]?.trim();
    const range = /range\(([^)]+)\)/.exec(rest)?.[1]?.trim();
    const defVal = /(?:default|defaultValue)\(([^)]+)\)/
      .exec(rest)?.[1]
      ?.trim();
    const variants = /variants\(([^)]+)\)/.exec(rest)?.[1]?.trim();
    const type = /type\(([^)]+)\)/.exec(rest)?.[1]?.trim();

    const bounds =
      range ??
      (minVal !== undefined || maxVal !== undefined
        ? `${minVal ?? ""}..${maxVal ?? ""}`
        : undefined);

    const extras = [
      type ? `type: ${type}` : null,
      bounds ? `range: ${bounds}` : null,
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

export function parseGroovyBlockSpec(script: string): ParsedBlockSpec {
  const clean = stripLineComments(script);

  const blockTypeBody = extractBraceBlock(clean, /\bblockType\s*\{/);
  const name = blockTypeBody
    ? /\bname\s+"([^"]+)"/.exec(blockTypeBody)?.[1]
    : undefined;
  const rootRaw = blockTypeBody
    ? /\b(?:isRoot|root)\s+(true|false)/.exec(blockTypeBody)?.[1]
    : undefined;

  const paramsBody = extractBraceBlock(clean, /\bparams\s*\{/);
  const inputsBody = extractBraceBlock(clean, /\binputs\s*\{/);
  const outputsBody = extractBraceBlock(clean, /\boutputs\s*\{/);
  const hasRunBlock = /\brun\s*\{/.test(clean);

  const parsedInputs = parsePortsFromSection(inputsBody, "input");
  const parsedOutputs = parsePortsFromSection(outputsBody, "output");

  const enums = Array.from(
    clean.matchAll(/\b([A-Z0-9_]+)\s*=\s*choice\s*\{/g),
  ).map((m) => m[1]);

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

export function findScriptErrors(script: string): string[] {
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
