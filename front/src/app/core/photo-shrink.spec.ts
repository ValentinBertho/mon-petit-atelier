import { shrinkPhoto, shrunkSize } from './photo-shrink';

function dimensions(file: File): Promise<{ width: number; height: number }> {
  return createImageBitmap(file).then(({ width, height }) => ({ width, height }));
}

describe('shrinkPhoto', () => {
  it('ramène le grand côté à 1600 px et n\'agrandit jamais', () => {
    expect(shrunkSize(4032, 3024)).toEqual({ width: 1600, height: 1200 });
    expect(shrunkSize(3024, 4032)).toEqual({ width: 1200, height: 1600 });
    expect(shrunkSize(800, 600)).toEqual({ width: 800, height: 600 });
  });

  it('rend un JPEG réduit', async () => {
    const canvas = document.createElement('canvas');
    canvas.width = 3200;
    canvas.height = 2400;
    canvas.getContext('2d')!.fillRect(0, 0, 3200, 2400);
    const blob = await new Promise<Blob>(resolve => canvas.toBlob(b => resolve(b!), 'image/png'));

    const photo = await shrinkPhoto(new File([blob], 'IMG_0042.png', { type: 'image/png' }));

    expect(photo.type).toBe('image/jpeg');
    expect(photo.name).toBe('photo.jpg');
    expect(await dimensions(photo)).toEqual({ width: 1600, height: 1200 });
  });

  it('laisse partir telle quelle une image illisible par le navigateur', async () => {
    const file = new File(['pas une image'], 'photo.heic', { type: 'image/heic' });
    expect(await shrinkPhoto(file)).toBe(file);
  });
});
