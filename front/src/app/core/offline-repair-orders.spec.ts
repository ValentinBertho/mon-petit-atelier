import {
  clearOfflineRepairOrders, offlineRepairOrder, offlineRepairOrderList, saveRepairOrder, saveRepairOrderList
} from './offline-repair-orders';
import { RepairOrder } from './models/repair-order.model';

describe('offline-repair-orders', () => {
  const order = (id: string, status: string) => ({ id, status } as RepairOrder);

  beforeEach(() => clearOfflineRepairOrders());
  afterEach(() => clearOfflineRepairOrders());

  it('ne garde que les OR en cours', () => {
    saveRepairOrderList('g1', [order('a', 'IN_PROGRESS'), order('b', 'INVOICED'), order('c', 'WAITING_PARTS')]);
    expect(offlineRepairOrderList('g1')!.orders.map(o => o.id)).toEqual(['a', 'c']);
    expect(offlineRepairOrder('g1', 'b')).toBeNull();
  });

  it("ignore la copie d'un autre jour", () => {
    saveRepairOrder('g1', order('a', 'OPEN'));
    const raw = JSON.parse(localStorage.getItem('mpa-offline-or:g1')!);
    raw.day = '2000-01-01';
    localStorage.setItem('mpa-offline-or:g1', JSON.stringify(raw));
    expect(offlineRepairOrder('g1', 'a')).toBeNull();
  });

  it('retire un OR terminé de la copie, et tout à la déconnexion', () => {
    saveRepairOrder('g1', order('a', 'IN_PROGRESS'));
    expect(offlineRepairOrder('g1', 'a')).not.toBeNull();
    saveRepairOrder('g1', order('a', 'COMPLETED'));
    expect(offlineRepairOrder('g1', 'a')).toBeNull();
    saveRepairOrder('g1', order('b', 'OPEN'));
    clearOfflineRepairOrders();
    expect(offlineRepairOrder('g1', 'b')).toBeNull();
  });
});
