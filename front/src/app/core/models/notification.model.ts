export interface Notification {
  id: string;
  type: string;
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
  linkType?: string | null;
  linkId?: string | null;
}

const LINK_ROUTES: Record<string, string> = {
  APPOINTMENT: '/appointments',
  QUOTE: '/quotes',
  INVOICE: '/invoices',
  REPAIR_ORDER: '/repair-orders',
  CLIENT: '/clients',
};

/** La fiche qu'ouvre une notification, ou null si elle n'en a pas (anciennes notifications). */
export function notificationLink(n: Pick<Notification, 'linkType' | 'linkId'>): string[] | null {
  const base = n.linkType ? LINK_ROUTES[n.linkType] : undefined;
  return base && n.linkId ? [base, n.linkId] : null;
}
