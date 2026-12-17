import type { InputHTMLAttributes, TextareaHTMLAttributes } from 'react';
import { cx } from './cx';
import { useFieldControl } from './FormField';

export type BaseInputProps = Omit<InputHTMLAttributes<HTMLInputElement>, 'value' | 'onChange' | 'type'>;

export interface TextInputProps extends BaseInputProps {
  value: string;
  onChange: (value: string) => void;
  type?: 'text' | 'password' | 'number' | 'email' | 'tel';
}

/** input.input de texto. Dentro de FormField hereda id y atributos ARIA. */
export function TextInput({ value, onChange, type = 'text', className, id, ...rest }: TextInputProps) {
  const control = useFieldControl(id);
  return (
    <input
      {...control}
      {...rest}
      type={type}
      className={cx('input', className)}
      value={value}
      onChange={(e) => onChange(e.target.value)}
    />
  );
}

export interface TextareaProps extends Omit<TextareaHTMLAttributes<HTMLTextAreaElement>, 'value' | 'onChange'> {
  value: string;
  onChange: (value: string) => void;
}

export function Textarea({ value, onChange, className, id, ...rest }: TextareaProps) {
  const control = useFieldControl(id);
  return (
    <textarea
      {...control}
      {...rest}
      className={cx('input', className)}
      value={value}
      onChange={(e) => onChange(e.target.value)}
    />
  );
}
