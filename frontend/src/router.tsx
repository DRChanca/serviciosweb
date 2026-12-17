import { createBrowserRouter, type RouteObject } from 'react-router';
import {
  AppLayout,
  ForbiddenRoute,
  LoginPage,
  NotFoundRoute,
  PublicOnly,
  RegisterPage,
  RequireAuth,
  RequireOwnProfile,
  RequireRole,
  RootRedirect,
} from './auth';
import { AgendaPage } from './features/citas/AgendaPage';
import { MisCitasPage } from './features/citas/MisCitasPage';
import { MisCochesPage } from './features/coches/MisCochesPage';
import { InicioPage } from './features/inicio/InicioPage';
import { PerfilPage } from './features/inicio/PerfilPage';
import { NominaPage } from './features/nominas/NominaPage';
import { NominasPage } from './features/nominas/NominasPage';
import { PacientePage } from './features/pacientes/PacientePage';
import { PacientesPage } from './features/pacientes/PacientesPage';
import { ProfesionalPage } from './features/profesionales/ProfesionalPage';
import { ProfesionalesPage } from './features/profesionales/ProfesionalesPage';
import { TratamientoPage } from './features/tratamientos/TratamientoPage';
import { TratamientosPage } from './features/tratamientos/TratamientosPage';
import { E, M, P, S } from './routes';

export const routes: RouteObject[] = [
  { path: '/', element: <RootRedirect /> },
  {
    element: <PublicOnly />,
    children: [
      { path: '/login', element: <LoginPage /> },
      { path: '/registro', element: <RegisterPage /> },
    ],
  },
  {
    element: <RequireAuth />,
    children: [
      {
        element: <AppLayout />,
        children: [
          { path: '/inicio', element: <InicioPage /> },
          { path: '/profesionales', element: <ProfesionalesPage /> },
          { path: '/profesionales/:id', element: <ProfesionalPage /> },
          {
            element: <RequireRole roles={P} />,
            children: [
              { path: '/perfil', element: <PerfilPage /> },
              {
                element: <RequireOwnProfile title="Mis citas" />,
                children: [{ path: '/mis-citas', element: <MisCitasPage /> }],
              },
              {
                element: <RequireOwnProfile title="Mis tratamientos" />,
                children: [
                  { path: '/mis-tratamientos', element: <TratamientosPage /> },
                  { path: '/mis-tratamientos/:id', element: <TratamientoPage /> },
                ],
              },
            ],
          },
          {
            element: <RequireRole roles={S} />,
            children: [
              { path: '/pacientes', element: <PacientesPage /> },
              { path: '/pacientes/:id', element: <PacientePage /> },
              { path: '/agenda', element: <AgendaPage /> },
              { path: '/tratamientos', element: <TratamientosPage /> },
              { path: '/tratamientos/:id', element: <TratamientoPage /> },
              {
                element: <RequireOwnProfile title="Mis coches" />,
                children: [{ path: '/mis-coches', element: <MisCochesPage /> }],
              },
            ],
          },
          {
            element: <RequireRole roles={M} />,
            children: [
              { path: '/nominas', element: <NominasPage /> },
              { path: '/nominas/:id', element: <NominaPage /> },
            ],
          },
          {
            element: <RequireRole roles={E} />,
            children: [
              {
                element: <RequireOwnProfile title="Mis nóminas" />,
                children: [
                  { path: '/mis-nominas', element: <NominasPage /> },
                  { path: '/mis-nominas/:id', element: <NominaPage /> },
                ],
              },
            ],
          },
        ],
      },
    ],
  },
  { path: '/403', element: <ForbiddenRoute /> },
  { path: '*', element: <NotFoundRoute /> },
];

export const createAppRouter = () => createBrowserRouter(routes);
