import { Text, TextInput, NumberInput, Select, Switch } from "@mantine/core";

import type { Parameter } from "@/_generated/api";

interface ParameterFieldProps {
  parameter: Parameter;
}

export const ParameterField = ({ parameter }: ParameterFieldProps) => {
  const { label, type } = parameter;

  switch (type.type) {
    case "string":
      return <TextInput label={label} />;

    case "number":
      return <NumberInput label={label} />;

    case "enum":
      return (
        <Select
          label={label}
          data={type.variants.map((variant) => ({
            value: variant.key,
            label: variant.label,
          }))}
        />
      );

    case "bool":
      return <Switch label={label} />;

    case "filePath":
    case "list":
    default: {
      return <Text c="dimmed">{label}: Неизвестный тип</Text>;
    }
  }
};
