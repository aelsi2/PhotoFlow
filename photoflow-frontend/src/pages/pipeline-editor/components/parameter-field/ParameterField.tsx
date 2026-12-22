import { NumberInput, Select, Switch, Text, TextInput } from "@mantine/core";

import type { Parameter, ParamValue } from "@/_generated/api";

interface ParameterFieldProps {
  parameter: Parameter;
  value?: ParamValue;
  onChange?: (value: ParamValue) => void;
}

export const ParameterField = ({
  parameter,
  value,
  onChange,
}: ParameterFieldProps) => {
  const { key, label, type } = parameter;

  switch (type.type) {
    case "string": {
      const current = value?.type === "string" ? value.value : "";
      return (
        <TextInput
          key={key}
          label={label}
          value={current}
          onChange={(e) => {
            const next = e.currentTarget.value;
            onChange?.({ type: "string", value: next });
          }}
        />
      );
    }

    case "number": {
      const current = value?.type === "number" ? value.value : undefined;
      return (
        <NumberInput
          key={key}
          label={label}
          value={current}
          onChange={(next) => {
            if (typeof next === "number") {
              onChange?.({ type: "number", value: next });
            }
          }}
        />
      );
    }

    case "enum": {
      const current = value?.type === "variant" ? value.value : null;
      return (
        <Select
          key={key}
          label={label}
          value={current}
          data={type.variants.map((variant) => ({
            value: variant.key,
            label: variant.label,
          }))}
          onChange={(next) => {
            if (next) {
              onChange?.({ type: "variant", value: next });
            }
          }}
        />
      );
    }

    case "bool": {
      const checked = value?.type === "bool" ? value.value : false;
      return (
        <Switch
          key={key}
          label={label}
          checked={checked}
          onChange={(e) => {
            const nextChecked = e.currentTarget.checked;
            onChange?.({ type: "bool", value: nextChecked });
          }}
        />
      );
    }

    case "filePath": {
      const current = value?.type === "filePath" ? value.value : "";
      return (
        <TextInput
          key={key}
          label={label}
          value={current}
          onChange={(e) => {
            const next = e.currentTarget.value;
            onChange?.({ type: "filePath", value: next });
          }}
        />
      );
    }

    case "list":
    default:
      return <Text c="dimmed">{label}: Неизвестный тип</Text>;
  }
};
