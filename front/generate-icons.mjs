// Script de génération des icones PWA
import sharp from 'sharp';
import { readFileSync } from 'fs';
import { join, dirname } from 'path';
import { fileURLToPath } from 'url';

const __dirname = dirname(fileURLToPath(import.meta.url));

const svgBuffer = readFileSync(join(__dirname, 'src/assets/icons/icon-base.svg'));

const sizes = [72, 96, 128, 144, 152, 192, 384, 512];

for (const size of sizes) {
  await sharp(svgBuffer)
    .resize(size, size)
    .png()
    .toFile(join(__dirname, `src/assets/icons/icon-${size}x${size}.png`));
  console.log(`Generated icon-${size}x${size}.png`);
}

// Icone maskable (avec padding 20% pour la safe zone)
await sharp(svgBuffer)
  .resize(512, 512)
  .png()
  .toFile(join(__dirname, 'src/assets/icons/icon-maskable-512x512.png'));
console.log('Generated icon-maskable-512x512.png');

// Apple touch icon 180x180
await sharp(svgBuffer)
  .resize(180, 180)
  .png()
  .toFile(join(__dirname, 'src/assets/icons/apple-touch-icon.png'));
console.log('Generated apple-touch-icon.png');

console.log('All icons generated!');
