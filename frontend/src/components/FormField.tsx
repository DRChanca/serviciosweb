import { createContext, useContext, useId, type ReactNode } from 'react';
import { cx } from './cx';

interface FieldContextValue {
  id: string;
  describedBy: string | undefined;
  invalid: boolean;
  required: boolean;
}

const FieldContext = createContext<FieldContextValue | null>(null);

/** Props ARIA que los controles toman del FormField que los envuelve. */
export function useFieldControl(explicitId?: string) {
  const field = useContext(FieldContext);
  return {
    id: explicitId ?? field?.id,
    'aria-describedby': field?.describedBy,
    'aria-invalid': field?.invalid ? (true as const) : undefined,
    required: field?.required || undefined,
  };
}

export interface FormFieldProps {
  label: ReactNode;
  /** Id del control. Si falta se genera uno. */
  id?: string;
  hint?: ReactNode;
  error?: string;
  required?: boolean;
  /** Añade «(opcional)» a la etiqueta. */
  optional?: boolean;
  className?: string;
  /** Un único control: TextInput, Select, DateTimeInput, DateInput, SearchInput o Textarea. */
  children: ReactNode;
}

/**
 * Etiqueta + control + ayuda + error. El control recibe id, aria-invalid y aria-describedby
 * automáticamente si es uno de los controles de este módulo.
 */
export function FormField({ label, id, hint, error, required = false, optional, className, children }: FormFieldProps) {
  const generated = useId();
  const controlId = id ?? `f${generated}`;
  const hintId = hint ? `${controlId}-hint` : undefined;
  const errorId = error ? `${controlId}-error` : undefined;
  const describedBy = [hintId, errorId].filter(Boolean).join(' ') || undefined;
  return (
    <FieldContext.Provider value={{ id: controlId, describedBy, invalid: !!error, required }}>
      <div className={cx('field', className)}>
        <label htmlFor={controlId}>
          {label}
          {optional && <span className="optional"> (opcional)</span>}
        </label>
        {children}
        {hint && (
          <span className="hint" id={hintId}>
            {hint}
          </span>
        )}
        {error && (
          <span className="field-error" id={errorId}>
            {error}
          </span>
        )}
      </div>
    </FieldContext.Provider>
  );
}
