import { WorkshopCatalogItem } from '../../../core/models/garage.model';

export type LineType = WorkshopCatalogItem['lineType'];

export const LINE_TYPES: { value: LineType; label: string }[] = [
  { value: 'OTHER', label: 'Forfait' },
  { value: 'PART', label: 'Pièce' },
  { value: 'LABOR', label: 'Main d\'œuvre' },
];

export function lineTypeLabel(type: LineType): string {
  return LINE_TYPES.find(t => t.value === type)?.label ?? '';
}

const cents = (value: number): number => Math.round((value + Number.EPSILON) * 100) / 100;

/** Mêmes arrondis que l'API (MoneyMath) : le prix affiché à la saisie est celui enregistré. */
export function htFromTtc(ttc: number, rate: number): number {
  return cents(ttc * 100 / (100 + rate));
}

export function ttcFromHt(ht: number, rate: number): number {
  return cents(ht + cents(ht * rate / 100));
}

export function normalizeName(value: string): string {
  return value.normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/\s+/g, ' ').toLowerCase().trim();
}

/** Noms portés par plusieurs lignes actives : l'ancienne liste double pouvait donner deux prix. */
export function duplicateNames(items: WorkshopCatalogItem[]): string[] {
  const seen = new Map<string, WorkshopCatalogItem[]>();
  items.filter(i => i.active).forEach(i => {
    const key = normalizeName(i.name);
    seen.set(key, [...(seen.get(key) ?? []), i]);
  });
  return [...seen.values()].filter(group => group.length > 1).map(group => group[0].name);
}
