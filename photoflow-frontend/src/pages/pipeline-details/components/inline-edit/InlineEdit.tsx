import { Group, Button, TextInput } from "@mantine/core";
import { CornerDownLeft } from "lucide-react";
import { useState, type PropsWithChildren } from "react";

interface EditFormProps {
  initialValue?: string;
  placeholder?: string;
  isSaving?: boolean;
  onSave?: (value: string) => void;
  onCancel?: () => void;
}

const EditForm = ({
  initialValue,
  placeholder,
  isSaving,
  onSave,
  onCancel,
}: EditFormProps) => {
  const [value, setValue] = useState(initialValue ?? "");
  const trimmed = value.trim();

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        if (!trimmed) return;
        onSave?.(trimmed);
      }}
    >
      <Group gap="xs">
        <TextInput
          value={value}
          placeholder={placeholder}
          flex={1}
          autoFocus
          disabled={isSaving}
          onChange={(event) => setValue(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === "Escape" && !isSaving) {
              onCancel?.();
            }
          }}
        />
        <Button
          type="submit"
          color="green"
          rightSection={<CornerDownLeft size={20} />}
          disabled={!trimmed}
          loading={isSaving}
        >
          Save
        </Button>
        <Button
          type="button"
          variant="light"
          color="gray"
          aria-label="Cancel editing"
          onClick={onCancel}
          disabled={isSaving}
        >
          Cancel
        </Button>
      </Group>
    </form>
  );
};

export interface InlineEditProps extends EditFormProps, PropsWithChildren {
  isEditing: boolean;
}

export const InlineEdit = ({
  isEditing,
  children,
  ...props
}: InlineEditProps) =>
  isEditing ? <EditForm {...props} /> : children;
