import type { SelectHTMLAttributes } from 'react';
import { cx } from './cx';
import { useFieldControl } from './FormField';

export interface SelectOption {
  value: string;
  label: string;
  disabled?: boolean;
}

export interface SelectProps extends Omit<SelectHTMLAttributes<HTMLSelectElement>, 'value' | 'onChange'> {
  value: string;
  options: readonly SelectOption[];
  onChange: (value: string) => void;
  /** Primera opción vacía («Selecciona…», «Todos»…). Omitir para no tenerla. */
  placeholder?: string;
}

/**
 * select.input. Los valores son cadenas: convierte ids con String(id) / Number(value).
 * Sin opciones muestra «No hay opciones disponibles» y queda desactivado.
 */
export function Select({ value, options, onChange, placeholder, className, id, disabled, ...rest }: SelectProps) {
  const control = useFieldControl(id);
  const empty = options.length === 0;
  return (
    <select
      {...control}
      {...rest}
      className={cx('input', className)}
      value={empty ? '' : value}
      disabled={disabled || empty}
      onChange={(e) => onChange(e.target.value)}
    >
      {empty ? (
        <option value="">No hay opciones disponibles</option>
      ) : (
        placeholder !== undefined && <option value="">{placeholder}</option>
      )}
      {options.map((o) => (
        <option key={o.value} value={o.value} disabled={o.disabled}>
          {o.label}
        </option>
      ))}
    </select>
  );
}
