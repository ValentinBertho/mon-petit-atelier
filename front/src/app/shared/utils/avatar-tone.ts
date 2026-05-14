export function avatarTone(seed: string): 1|2|3|4|5|6 {
  let h = 0;
  for (let i = 0; i < seed.length; i++) h = ((h << 5) - h + seed.charCodeAt(i)) | 0;
  return ((Math.abs(h) % 6) + 1) as 1|2|3|4|5|6;
}
