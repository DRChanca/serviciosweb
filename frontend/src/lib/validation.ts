// Mensajes y reglas de validación local (docs/diseno.md, «Contrato común»). Devuelven el mensaje o undefined.

export const MSG_REQUIRED = 'Completa este campo';
export const MSG_SELECT = 'Selecciona una opción';
export const MSG_INTEGER = 'Introduce un identificador entero';
export const msgMaxLength = (max: number) => `Máximo ${max} caracteres`;

export function validateText(
  value: string,
  rules: { required?: boolean; max?: number; min?: number; minMessage?: string } = {},
): string | undefined {
  const blank = value.trim() === '';
  if (rules.required && blank) return MSG_REQUIRED;
  if (!blank && rules.max !== undefined && value.trim().length > rules.max) return msgMaxLength(rules.max);
  if (!blank && rules.min !== undefined && value.length < rules.min) return rules.minMessage ?? MSG_REQUIRED;
  return undefined;
}

export function validateSelect(value: string | number | null | undefined): string | undefined {
  return value === '' || value === null || value === undefined ? MSG_SELECT : undefined;
}

/** Id numérico opcional (campo «Id de cuenta a vincular»). Vacío es válido. */
export function validateOptionalId(value: string): string | undefined {
  const v = value.trim();
  if (v === '') return undefined;
  return /^\d+$/.test(v) && Number(v) > 0 && Number.isSafeInteger(Number(v)) ? undefined : MSG_INTEGER;
}

/** '' → null, '12' → 12. Usar tras validateOptionalId. */
export function parseOptionalId(value: string): number | null {
  const v = value.trim();
  return v === '' ? null : Number(v);
}

/** Quita las claves sin error. Útil para construir el objeto de errores locales. */
export function compactErrors<K extends string>(errors: Partial<Record<K, string | undefined>>): Partial<Record<K, string>> {
  const out: Partial<Record<K, string>> = {};
  for (const key of Object.keys(errors) as K[]) {
    const message = errors[key];
    if (message) out[key] = message;
  }
  return out;
}
