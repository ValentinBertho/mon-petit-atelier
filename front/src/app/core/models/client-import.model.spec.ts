import { ClientImportColumn, columnsToFields, countLabel, importFieldGroups } from './client-import.model';

describe('client-import.model', () => {
  it('garde le rang des colonnes ignorées', () => {
    const column = (index: number, field: string | null): ClientImportColumn => ({ index, title: '', example: '', field });
    expect(columnsToFields([column(0, 'LAST_NAME'), column(1, null), column(3, 'PHONE')])).toBe('LAST_NAME,,,PHONE');
  });

  it('ne propose ni plaque ni contrôle technique à un atelier vélo', () => {
    const values = (type: string) => importFieldGroups(type)[1].fields.map(f => f.value);
    expect(values('CYCLE')).toContain('SERIAL');
    expect(values('CYCLE')).not.toContain('PLATE');
    expect(values('CYCLE')).not.toContain('MOT_DATE');
    expect(values('AUTO')).not.toContain('SERIAL');
    expect(values('MULTI')).toContain('SERIAL');
  });

  it('nomme ce qui est ajouté', () => {
    expect(countLabel(1, 2, false)).toBe('1 client et 2 véhicules');
    expect(countLabel(0, 1, true)).toBe('1 vélo');
  });
});
