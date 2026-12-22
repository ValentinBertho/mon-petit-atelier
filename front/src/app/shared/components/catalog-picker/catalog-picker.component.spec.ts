import { CatalogPickerComponent } from './catalog-picker.component';
import { WorkshopCatalogItem } from '../../../core/models/garage.model';

const item = (id: string, name: string, active = true): WorkshopCatalogItem =>
  ({ id, name, defaultPriceHt: 10, tvaRate: 20, priceTtc: 12, lineType: 'PART', bookable: false, active, createdAt: '' });

describe('CatalogPickerComponent', () => {
  let picker: CatalogPickerComponent;

  beforeEach(() => {
    picker = new CatalogPickerComponent();
    picker.items = [item('1', 'Plaquettes de frein avant'), item('2', 'Filtre à huile'), item('3', 'Vidange', false)];
  });

  it('trouve un article sans tenir compte des accents ni de la casse, et ignore les inactifs', () => {
    picker.query = 'FILTRE A';
    expect(picker.results.map(i => i.id)).toEqual(['2']);
    picker.query = 'vid';
    expect(picker.results).toEqual([]);
  });

  it('Entrée ajoute le premier résultat et vide la recherche', () => {
    const picked: WorkshopCatalogItem[] = [];
    picker.picked.subscribe(i => picked.push(i));
    picker.query = 'plaq';
    picker.pickFirst();
    expect(picked.map(i => i.id)).toEqual(['1']);
    expect(picker.query).toBe('');
  });
});
