import { cx } from './cx';
import { useFieldControl } from './FormField';
import type { BaseInputProps } from './TextInput';

export interface SearchInputProps extends BaseInputProps {
  value: string;
  onChange: (value: string) => void;
  /** Escape o la «x» nativa vacían el campo. */
  onClear?: () => void;
}

/** input type=search. Combinar con useDebouncedValue(value, 300) para buscar al escribir. */
export function SearchInput({ value, onChange, onClear, className, id, onKeyDown, ...rest }: SearchInputProps) {
  const control = useFieldControl(id);
  return (
    <input
      {...control}
      autoComplete="off"
      {...rest}
      type="search"
      className={cx('input', className)}
      value={value}
      onChange={(e) => {
        onChange(e.target.value);
        if (e.target.value === '') onClear?.();
      }}
      onKeyDown={(e) => {
        if (e.key === 'Escape' && value !== '') {
          e.preventDefault();
          onChange('');
          onClear?.();
        }
        onKeyDown?.(e);
      }}
    />
  );
}
