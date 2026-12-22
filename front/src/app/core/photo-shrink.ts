/** Côté le plus long d'une photo envoyée : assez pour lire une usure, dix fois plus léger que l'original. */
export const PHOTO_MAX_SIDE = 1600;
const JPEG_QUALITY = 0.82;

/** Dimensions réduites sans jamais agrandir une petite image. */
export function shrunkSize(width: number, height: number, maxSide = PHOTO_MAX_SIDE): { width: number; height: number } {
  const ratio = Math.min(1, maxSide / Math.max(width, height));
  return { width: Math.round(width * ratio), height: Math.round(height * ratio) };
}

/**
 * Réduit une photo prise au téléphone avant l'envoi : au-delà de 5 Mo l'API la refuse, et le réseau
 * d'un atelier est lent. La copie ne garde pas les métadonnées de l'original (position GPS, appareil).
 * Une image que le navigateur ne sait pas lire part telle quelle : l'API dira si elle est acceptée.
 */
export async function shrinkPhoto(file: File): Promise<File> {
  const url = URL.createObjectURL(file);
  try {
    const image = await loadImage(url);
    const { width, height } = shrunkSize(image.naturalWidth, image.naturalHeight);
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    const context = canvas.getContext('2d');
    if (!context) return file;
    // Le JPEG n'a pas de transparence : sans fond, une capture d'écran transparente deviendrait noire.
    context.fillStyle = '#fff';
    context.fillRect(0, 0, width, height);
    context.drawImage(image, 0, 0, width, height);
    const blob = await new Promise<Blob | null>(resolve => canvas.toBlob(resolve, 'image/jpeg', JPEG_QUALITY));
    return blob ? new File([blob], 'photo.jpg', { type: 'image/jpeg' }) : file;
  } catch {
    return file;
  } finally {
    URL.revokeObjectURL(url);
  }
}

function loadImage(url: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const image = new Image();
    image.onload = () => resolve(image);
    image.onerror = () => reject(new Error('Image illisible'));
    image.src = url;
  });
}
