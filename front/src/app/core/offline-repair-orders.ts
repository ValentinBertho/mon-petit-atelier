import { RepairOrder } from './models/repair-order.model';

/**
 * Copie des OR en cours, pour les relire quand le réseau de l'atelier tombe.
 *
 * Seuls les OR pas encore terminés sont gardés, et seulement pour la journée : le lendemain, la
 * copie est ignorée puis remplacée. Effacée à la déconnexion. Lecture seule : rien ne s'enregistre
 * sans réseau.
 */
const PREFIX = 'mpa-offline-or:';
const ACTIVE = ['DRAFT', 'OPEN', 'IN_PROGRESS', 'WAITING_PARTS'];

interface OfflineCopy {
  day: string;
  savedAt: string;
  list: RepairOrder[];
  details: Record<string, RepairOrder>;
}

function today(): string {
  return new Date().toLocaleDateString('fr-CA');
}

function read(garageId: string): OfflineCopy {
  try {
    const copy = JSON.parse(localStorage.getItem(PREFIX + garageId) || 'null') as OfflineCopy | null;
    if (copy && copy.day === today()) return copy;
  } catch { /* copie illisible : on repart de zéro */ }
  return { day: today(), savedAt: '', list: [], details: {} };
}

function write(garageId: string, copy: OfflineCopy): void {
  copy.savedAt = new Date().toISOString();
  try {
    localStorage.setItem(PREFIX + garageId, JSON.stringify(copy));
  } catch { /* stockage plein : pas de copie, l'écran marche comme avant */ }
}

export function isActiveRepairOrder(ro: RepairOrder): boolean {
  return ACTIVE.includes(ro.status);
}

export function saveRepairOrderList(garageId: string, orders: RepairOrder[]): void {
  const copy = read(garageId);
  copy.list = orders.filter(isActiveRepairOrder);
  const kept = new Set(copy.list.map(ro => ro.id));
  for (const id of Object.keys(copy.details)) {
    if (!kept.has(id)) delete copy.details[id];
  }
  write(garageId, copy);
}

export function saveRepairOrder(garageId: string, ro: RepairOrder): void {
  const copy = read(garageId);
  if (isActiveRepairOrder(ro)) {
    copy.details[ro.id] = ro;
  } else {
    delete copy.details[ro.id];
  }
  write(garageId, copy);
}

/** La copie du jour, ou null s'il n'y en a pas. */
export function offlineRepairOrderList(garageId: string): { orders: RepairOrder[]; savedAt: Date } | null {
  const copy = read(garageId);
  return copy.savedAt && copy.list.length ? { orders: copy.list, savedAt: new Date(copy.savedAt) } : null;
}

export function offlineRepairOrder(garageId: string, id: string): { order: RepairOrder; savedAt: Date } | null {
  const copy = read(garageId);
  const order = copy.details[id] ?? copy.list.find(ro => ro.id === id);
  return order && copy.savedAt ? { order, savedAt: new Date(copy.savedAt) } : null;
}

export function clearOfflineRepairOrders(): void {
  Object.keys(localStorage).filter(k => k.startsWith(PREFIX)).forEach(k => localStorage.removeItem(k));
}
