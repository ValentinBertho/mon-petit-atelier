/**
 * Origine d'une inscription, gardée dans le navigateur jusqu'à la demande d'atelier :
 * la valeur de `?source=` (jamais l'adresse d'où vient le visiteur) et le jeton anonyme de
 * l'essai sans inscription.
 */
const SOURCE_KEY = 'mpa-source';
const TRIAL_KEY = 'mpa-trial';

export function cleanCampaign(raw: string | null | undefined): string | null {
  const value = (raw ?? '').trim().toLowerCase();
  return /^[a-z0-9][a-z0-9_-]{0,39}$/.test(value) ? value : null;
}

export function rememberCampaign(raw: string | null | undefined): void {
  const value = cleanCampaign(raw);
  if (value) safeSet(SOURCE_KEY, value);
}

export function rememberedCampaign(): string | null {
  return cleanCampaign(safeGet(SOURCE_KEY));
}

export function rememberTrial(token: string | null | undefined): void {
  if (token && /^[A-Za-z0-9]{16,64}$/.test(token)) safeSet(TRIAL_KEY, token);
}

export function rememberedTrial(): string | null {
  const token = safeGet(TRIAL_KEY);
  return token && /^[A-Za-z0-9]{16,64}$/.test(token) ? token : null;
}

function safeGet(key: string): string | null {
  try { return localStorage.getItem(key); } catch { return null; }
}

function safeSet(key: string, value: string): void {
  try { localStorage.setItem(key, value); } catch { /* navigation privée */ }
}
