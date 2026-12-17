import { useState } from 'react';
import { RouterProvider } from 'react-router';
import { SessionProvider } from './auth';
import { ToastProvider } from './components';
import { createAppRouter } from './router';

export function App() {
  const [router] = useState(createAppRouter);
  return (
    <SessionProvider>
      <ToastProvider>
        <RouterProvider router={router} />
      </ToastProvider>
    </SessionProvider>
  );
}
