export interface FormAlertProps {
  /** Mensaje general (400 sin fieldErrors, 409, red…). */
  message?: string | null;
  /** Errores de campo para el resumen cuando hay más de uno. */
  fieldErrors?: Partial<Record<string, string>>;
  /** Etiquetas visibles de cada campo para el resumen. */
  labels?: Record<string, string>;
}

/** Aviso dentro de un formulario o diálogo. Recibe el foco si no hay campo con error. */
export function FormAlert({ message, fieldErrors, labels }: FormAlertProps) {
  const entries = Object.entries(fieldErrors ?? {}).filter(([, v]) => !!v);
  const showSummary = entries.length > 1;
  if (!message && !showSummary) return null;
  return (
    <div className="alert stack tight" role="alert" tabIndex={-1} data-form-alert>
      {message && <p>{message}</p>}
      {showSummary && (
        <ul className="error-summary">
          {entries.map(([key, value]) => (
            <li key={key}>
              {labels?.[key] ? `${labels[key]}: ` : ''}
              {value}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
