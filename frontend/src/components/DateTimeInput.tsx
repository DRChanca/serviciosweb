import { cx } from './cx';
import { useFieldControl } from './FormField';
import type { BaseInputProps } from './TextInput';

export interface DateTimeInputProps extends Omit<BaseInputProps, 'min' | 'max'> {
  /** Formato del input: `yyyy-MM-ddTHH:mm`. Convierte con toDateTimeInput / fromDateTimeInput. */
  value: string;
  onChange: (value: string) => void;
  min?: string;
  max?: string;
}

export function DateTimeInput({ value, onChange, className, id, ...rest }: DateTimeInputProps) {
  const control = useFieldControl(id);
  return (
    <input
      {...control}
      {...rest}
      type="datetime-local"
      className={cx('input', className)}
      value={value}
      onChange={(e) => onChange(e.target.value)}
    />
  );
}

export interface DateInputProps extends Omit<BaseInputProps, 'min' | 'max'> {
  /** `yyyy-MM-dd`. */
  value: string;
  onChange: (value: string) => void;
  min?: string;
  max?: string;
}

export function DateInput({ value, onChange, className, id, ...rest }: DateInputProps) {
  const control = useFieldControl(id);
  return (
    <input
      {...control}
      {...rest}
      type="date"
      className={cx('input', className)}
      value={value}
      onChange={(e) => onChange(e.target.value)}
    />
  );
}
