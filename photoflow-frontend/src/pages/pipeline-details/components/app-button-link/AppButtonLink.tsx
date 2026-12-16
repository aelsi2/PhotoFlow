import { Button, type ButtonProps } from "@mantine/core";
import { createLink, type LinkComponent } from "@tanstack/react-router";

interface MantineButtonProps extends Omit<ButtonProps, "href"> {
  ref?: React.Ref<HTMLAnchorElement>;
}

const MantineButtonComponent = ({ ref, ...props }: MantineButtonProps) => (
  <Button component="a" ref={ref} {...props} />
);

const CreatedButtonLink = createLink(MantineButtonComponent);

export const AppButtonLink: LinkComponent<typeof CreatedButtonLink> = (
  props,
) => <CreatedButtonLink preload="intent" {...props} />;
