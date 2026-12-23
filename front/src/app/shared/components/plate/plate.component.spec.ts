import { TestBed } from '@angular/core/testing';
import { PlateComponent } from './plate.component';

describe('PlateComponent', () => {
  function render(inputs: { value?: string | null; serial?: string | null }): HTMLElement {
    const fixture = TestBed.configureTestingModule({ imports: [PlateComponent] }).createComponent(PlateComponent);
    fixture.componentRef.setInput('value', inputs.value ?? null);
    fixture.componentRef.setInput('serial', inputs.serial ?? null);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('dessine la plaque avec sa bande « F »', () => {
    const el = render({ value: 'AB-123-CD' });
    expect(el.querySelector('.plate__text')?.textContent).toBe('AB-123-CD');
    expect(el.querySelector('.plate__band')?.textContent).toBe('F');
  });

  it('montre le numéro de série d\'un vélo à la place de la plaque', () => {
    const el = render({ value: 'AB-123-CD', serial: 'WSBC604' });
    expect(el.querySelector('.plate')).toBeNull();
    expect(el.querySelector('.serial')?.textContent).toBe('WSBC604');
  });

  it('n\'affiche rien sans plaque ni numéro', () => {
    expect(render({}).textContent?.trim()).toBe('');
  });
});
