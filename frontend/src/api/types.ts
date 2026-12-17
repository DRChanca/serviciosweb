// Contrato de /api/v1/clinica (docs/requisitos.md §4). Los nombres siguen los DTO del backend.

/** `yyyy-MM-ddTHH:mm:ss[.fffffffff]`, hora de pared sin zona. Ver src/lib/dates.ts. */
export type LocalDateTime = string;
/** `yyyy-MM-dd`. */
export type LocalDate = string;

export type Rol = 'PACIENTE' | 'MEDICO' | 'ENFERMERO';
export type TipoProfesional = 'MEDICO' | 'ENFERMERO';
export type EstadoTratamiento = 'EN_CURSO' | 'PARADO' | 'FINALIZADO';

export const ROLES: readonly Rol[] = ['PACIENTE', 'MEDICO', 'ENFERMERO'];
export const STAFF_ROLES: readonly Rol[] = ['MEDICO', 'ENFERMERO'];
export const ESTADOS_TRATAMIENTO: readonly EstadoTratamiento[] = ['EN_CURSO', 'PARADO', 'FINALIZADO'];

// ---- Auth ----

export interface UserProfileResponse {
  id: number;
  username: string;
  rol: Rol;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  /** Segundos. */
  expiresIn: number;
  user: UserProfileResponse;
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface RegisterRequest {
  username: string;
  password: string;
  rol: Rol;
  nombre?: string;
  /** Solo con rol MEDICO; con otro rol no debe enviarse. */
  numeroRegistro?: string;
}

// ---- Pacientes ----

export interface PacienteRequest {
  nombre: string;
  /** Obligatorio en el tipo a propósito: omitirlo en un PUT desvincula la cuenta. */
  usuarioId: number | null;
}

export interface PacienteResponse {
  id: number;
  nombre: string;
  usuarioId: number | null;
}

// ---- Profesionales ----

export interface CreateMedicoRequest {
  nombre: string;
  numeroRegistro: string;
  usuarioId: number | null;
}

export interface CreateEnfermeroRequest {
  nombre: string;
  usuarioId: number | null;
}

export interface UpdateProfesionalRequest {
  nombre: string;
  /** Obligatorio en médicos; null en enfermeros. */
  numeroRegistro: string | null;
  /** Obligatorio en el tipo a propósito: omitirlo desvincula la cuenta. */
  usuarioId: number | null;
}

export interface ProfesionalResponse {
  id: number;
  tipo: TipoProfesional;
  nombre: string;
  numeroRegistro: string | null;
  maxCoches: number;
  usuarioId: number | null;
}

// ---- Coches y parking (siempre del profesional autenticado) ----

export interface AddCocheRequest {
  matricula: string;
}

export interface MatriculaParkingResponse {
  id: number;
  matricula: string;
  profesionalId: number;
}

export interface EstanciaParkingResponse {
  id: number;
  matricula: string;
  horaLlegada: LocalDateTime;
  /** null mientras el coche sigue dentro. */
  horaSalida: LocalDateTime | null;
}

// ---- Citas ----

export interface CreateCitaRequest {
  profesionalId: number;
  fecha: LocalDateTime;
}

export interface UpdateCitaRequest {
  profesionalId: number;
  /** Obligatorio para el personal; el backend lo ignora si edita un paciente. */
  pacienteId?: number | null;
  fecha: LocalDateTime;
}

export interface CitaResponse {
  id: number;
  profesionalId: number;
  pacienteId: number;
  fecha: LocalDateTime;
}

// ---- Tratamientos ----

export interface CreateTratamientoRequest {
  nombre: string;
  pacienteId: number;
  /** Por defecto EN_CURSO. */
  estado?: EstadoTratamiento | null;
}

export interface UpdateTratamientoRequest {
  nombre: string;
  /** Obligatorio en el tipo a propósito: omitirlo reasigna el tratamiento a quien edita. */
  profesionalId: number;
  pacienteId: number;
  estado: EstadoTratamiento;
}

export interface TratamientoResponse {
  id: number;
  nombre: string;
  profesionalId: number;
  pacienteId: number;
  estado: EstadoTratamiento;
}

// ---- Nóminas ----

export interface NominaRequest {
  dineroAlMes: number;
  profesionalId: number;
}

export interface NominaResponse {
  id: number;
  dineroAlMes: number;
  profesionalId: number;
}

// ---- Errores ----

export interface ApiErrorBody {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors?: Record<string, string>;
}
