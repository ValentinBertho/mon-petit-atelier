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
  token?: string;
  refreshToken?: string;
  /** Identifiant du compte (absent d'un profil mémorisé avant la v0.97). */
  userId?: string;
  email: string;
  firstName: string;
  lastName: string;
  role: string;
  garageId: string;
  clientId: string;
  redirectUrl?: string;
  activeModules?: string[];
  /** Type de l'atelier (AUTO, MOTO, CYCLE, MULTI). Absent pour un client ou une session antérieure. */
  garageType?: string;
  /** E-mail de l'admin qui observe ce compte — absent hors session « voir en tant que ». */
  impersonatedBy?: string;
  /** Expiration du jeton d'observation (epoch ms), pour le compte à rebours du bandeau. */
  impersonationExpiresAt?: number;
  /** Atelier d'essai en libre accès : date de suppression (ISO), absente pour un vrai compte. */
  demoExpiresAt?: string;
  /** Jeton anonyme de l'essai, gardé à part pour relier une future demande d'atelier. */
  trialToken?: string;
  /** Compte ADMIN : mot de passe correct, code de l'application d'authentification attendu. */
  mfaRequired?: boolean;
  /** Aucune application encore associée : afficher le QR code avant de demander le code. */
  mfaSetupRequired?: boolean;
  /** Jeton intermédiaire (5 min) à renvoyer avec le code. */
  mfaToken?: string;
}

export interface MfaSetupResponse {
  otpauthUri: string;
  qrCodeDataUrl: string | null;
  /** Secret en clair pour une saisie manuelle dans l'application. */
  secret: string;
}
