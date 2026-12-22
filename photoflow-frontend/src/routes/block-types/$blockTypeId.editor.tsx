import { createFileRoute } from "@tanstack/react-router";

import { BlockTypeEditorPage } from "@/pages/block-editor";

export const Route = createFileRoute("/block-types/$blockTypeId/editor")({
  component: BlockTypeEditorPage,
});
