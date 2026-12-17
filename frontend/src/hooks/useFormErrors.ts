import { useCallback, useEffect, useRef, useState } from 'react';
import { isApiError, MSG_CONNECTION, MSG_FORBIDDEN_ACTION } from '../api/client';

export interface FromApiErrorOptions {
  /** Mensaje por estado que sustituye al del servidor (p. ej. {409: 'No se puede eliminar…'}). */
  messages?: Partial<Record<number, string>>;
  /** Traduce claves del backend a nombres de campo del formulario si difieren. */
  fieldMap?: Record<string, string>;
}

/**
 * Errores de un formulario: por campo y un aviso general.
 * - `setLocal(errors)`: validación local. Enfoca el primer campo con error.
 * - `fromApiError(err)`: 400 con fieldErrors → por campo (+ resumen si hay varios); el resto → aviso.
 *   Devuelve true si el error tenía errores de campo.
 * Pon `ref={form.formRef}` en el <form> para que funcione el foco.
 */
export function useFormErrors<F extends string = string>() {
  const [fieldErrors, setFieldErrors] = useState<Partial<Record<F, string>>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [focusTick, setFocusTick] = useState(0);
  const formRef = useRef<HTMLFormElement | null>(null);

  useEffect(() => {
    if (focusTick === 0) return;
    const root = formRef.current;
    const target =
      root?.querySelector<HTMLElement>('[aria-invalid="true"]') ?? root?.querySelector<HTMLElement>('[data-form-alert]');
    target?.focus();
  }, [focusTick]);

  const clear = useCallback(() => {
    setFieldErrors({});
    setFormError(null);
  }, []);

  const clearField = useCallback((field: F) => {
    setFieldErrors((prev) => {
      if (!(field in prev)) return prev;
      const next = { ...prev };
      delete next[field];
      return next;
    });
  }, []);

  const setField = useCallback((field: F, message: string | undefined) => {
    setFieldErrors((prev) => {
      const next = { ...prev };
      if (message) next[field] = message;
      else delete next[field];
      return next;
    });
  }, []);

  /** Devuelve true si no hay errores. */
  const setLocal = useCallback((errors: Partial<Record<F, string | undefined>>): boolean => {
    const clean: Partial<Record<F, string>> = {};
    for (const key of Object.keys(errors) as F[]) {
      const message = errors[key];
      if (message) clean[key] = message;
    }
    setFieldErrors(clean);
    setFormError(null);
    const ok = Object.keys(clean).length === 0;
    if (!ok) setFocusTick((t) => t + 1);
    return ok;
  }, []);

  const fromApiError = useCallback((error: unknown, options: FromApiErrorOptions = {}): boolean => {
    let hadFields = false;
    if (isApiError(error) && error.hasFieldErrors && error.status === 400) {
      const mapped: Partial<Record<F, string>> = {};
      for (const [key, message] of Object.entries(error.fieldErrors ?? {})) {
        mapped[(options.fieldMap?.[key] ?? key) as F] = message;
      }
      setFieldErrors(mapped);
      setFormError(Object.keys(mapped).length > 1 ? 'Revisa los campos marcados' : null);
      hadFields = true;
    } else {
      setFieldErrors({});
      const override = isApiError(error) ? options.messages?.[error.status] : undefined;
      if (override) setFormError(override);
      else if (isApiError(error)) setFormError(error.kind === 'forbidden' ? MSG_FORBIDDEN_ACTION : error.message);
      else setFormError(MSG_CONNECTION);
    }
    setFocusTick((t) => t + 1);
    return hadFields;
  }, []);

  return {
    formRef,
    fieldErrors,
    formError,
    errorFor: (field: F) => fieldErrors[field],
    hasErrors: Object.keys(fieldErrors).length > 0 || !!formError,
    setLocal,
    setField,
    setFormError,
    fromApiError,
    clear,
    clearField,
  };
}

export type FormErrors<F extends string = string> = ReturnType<typeof useFormErrors<F>>;
