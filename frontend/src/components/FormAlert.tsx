export interface FormAlertProps {
  message?: string | null;
  fieldErrors?: Partial<Record<string, string>>;
  labels?: Record<string, string>;
}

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
