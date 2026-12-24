export type FacadeBuilding = 'TOWNHOUSE' | 'BRICK_WORKSHOP' | 'SHED';
export type FacadeSign = 'PAINTED' | 'DECO' | 'NEON' | 'MODERN';

/** Réglages de la façade d'un garage (« Ma page »). Couleurs en #RRGGBB. */
export interface Facade {
  building: FacadeBuilding;
  sign: FacadeSign;
  /** Portes d'atelier, de 1 à 3. Sans effet pour un atelier vélo, qui a une vitrine. */
  bays: number;
  accent: string;
  wall: string;
  door: string;
  /** Texte de l'enseigne. Vide : le nom du garage. */
  signText: string | null;
}

export interface FacadeGarage {
  name: string;
  zipCode?: string | null;
  addressLine1?: string | null;
  garageType?: string | null;
  facade?: Facade | null;
}

export interface FacadeState {
  open?: boolean;
  night?: boolean;
  /** Guirlande de fin d'année. */
  garlands?: boolean;
  /** Ardoise posée sur le trottoir : titre, jour, heure. */
  slot?: [string, string, string] | null;
}

export interface FacadeFrame {
  width: number;
  height: number;
  id?: string;
  margin?: number;
  air?: number;
  foot?: number;
}

export const SIGN_FONTS: Record<FacadeSign, { family: string; weight: number; uppercase: boolean }>;
export const BUILDINGS: Record<FacadeBuilding, string>;
export const SIGNS: Record<FacadeSign, string>;
/** Couleurs proposées et leur nom. */
export const ACCENTS: Record<string, string>;
export const WALLS: Record<string, string>;
export const DOORS: Record<string, string>;

/** « Garage des Tilleuls » : le mot courant et le nom propre. */
export function splitName(name: string): [string, string];
export function defaultFacade(garage: FacadeGarage): Facade;
export function facadeSvg(garage: FacadeGarage, options: FacadeState & FacadeFrame): string;
export function inkOn(color: string): string;
export function readable(color: string): string;
