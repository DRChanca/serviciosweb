import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { ConfirmDialog } from './ConfirmDialog';

describe('ConfirmDialog', () => {
  it('enfoca la acción segura, Escape cierra y el error mantiene el diálogo', async () => {
    const onClose = vi.fn();
    const onConfirm = vi.fn();
    const { rerender } = render(
      <ConfirmDialog
        open
        title="¿Eliminar a Ana López?"
        description="La cuenta vinculada se mantiene."
        confirmLabel="Eliminar paciente"
        onConfirm={onConfirm}
        onClose={onClose}
      />,
    );
    expect(screen.getByRole('dialog', { hidden: true })).toHaveAccessibleName('¿Eliminar a Ana López?');
    expect(screen.getByRole('button', { name: 'Volver', hidden: true })).toHaveFocus();
    expect(screen.getByText('Esta acción no se puede deshacer.')).toBeInTheDocument();

    await userEvent.keyboard('{Escape}');
    expect(onClose).toHaveBeenCalledTimes(1);

    await userEvent.click(screen.getByRole('button', { name: 'Eliminar paciente', hidden: true }));
    expect(onConfirm).toHaveBeenCalledTimes(1);

    rerender(
      <ConfirmDialog
        open
        title="¿Eliminar a Ana López?"
        confirmLabel="Eliminar paciente"
        onConfirm={onConfirm}
        onClose={onClose}
        busy
        error="No se puede eliminar"
      />,
    );
    expect(screen.getByRole('alert', { hidden: true })).toHaveTextContent('No se puede eliminar');
    await userEvent.keyboard('{Escape}');
    expect(onClose).toHaveBeenCalledTimes(1);
  });
});
