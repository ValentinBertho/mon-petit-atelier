export interface User {
  id: string;
  email: string;
  firstName: string;
  lastName: string;
  phone: string;
  role: string;
  garageId: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  firstName: string;
  lastName: string;
  phone?: string;
}

export interface AuthResponse {
  token: string;
  refreshToken: string;
  email: string;
  firstName: string;
  lastName: string;
  role: string;
  garageId: string;
  clientId: string;
  redirectUrl?: string;
  activeModules?: string[];
  /** E-mail de l'admin qui observe ce compte — absent hors session « voir en tant que ». */
  impersonatedBy?: string;
  /** Expiration du jeton d'observation (epoch ms), pour le compte à rebours du bandeau. */
  impersonationExpiresAt?: number;
}
