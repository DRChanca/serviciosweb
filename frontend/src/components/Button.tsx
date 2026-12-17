import type { ButtonHTMLAttributes, ReactNode, Ref } from 'react';
import { Link } from 'react-router';
import { cx } from './cx';

export type ButtonVariant = 'secondary' | 'primary' | 'ghost' | 'danger' | 'link';

const VARIANT_CLASS: Record<ButtonVariant, string> = {
  secondary: '',
  primary: 'btn-primary',
  ghost: 'btn-ghost',
  danger: 'btn-danger',
  link: 'btn-link',
};

export interface ButtonProps extends Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'type'> {
  variant?: ButtonVariant;
  type?: 'button' | 'submit' | 'reset';
  /** Desactiva y muestra `loadingText` (por defecto «Guardando…»). */
  loading?: boolean;
  loadingText?: string;
  icon?: ReactNode;
  ref?: Ref<HTMLButtonElement>;
}

/** Botón real para acciones. Para destinos usa ButtonLink. */
export function Button({
  variant = 'secondary',
  type = 'button',
  loading = false,
  loadingText = 'Guardando…',
  icon,
  disabled,
  className,
  children,
  ...rest
}: ButtonProps) {
  return (
    <button
      {...rest}
      type={type}
      className={cx('btn', VARIANT_CLASS[variant], className)}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
    >
      {icon}
      {loading ? loadingText : children}
    </button>
  );
}

export interface ButtonLinkProps {
  to: string;
  variant?: Exclude<ButtonVariant, 'link'>;
  icon?: ReactNode;
  className?: string;
  children: ReactNode;
  'aria-label'?: string;
}

/** Enlace con aspecto de botón (p. ej. «Pedir cita» que navega). */
export function ButtonLink({ to, variant = 'secondary', icon, className, children, ...rest }: ButtonLinkProps) {
  return (
    <Link to={to} className={cx('btn', VARIANT_CLASS[variant], className)} {...rest}>
      {icon}
      {children}
    </Link>
  );
}
