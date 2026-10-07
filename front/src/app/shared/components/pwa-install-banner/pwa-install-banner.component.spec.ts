import { detectMobilePlatform } from './pwa-install-banner.component';

describe('detectMobilePlatform', () => {
  it('reconnaît un iPhone', () => {
    const ua = 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1';
    expect(detectMobilePlatform(ua, 'iPhone', 5)).toBe('ios');
  });

  it('reconnaît un iPad qui se présente comme un Mac', () => {
    const ua = 'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15';
    expect(detectMobilePlatform(ua, 'MacIntel', 5)).toBe('ios');
  });

  it('reconnaît Android', () => {
    const ua = 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0 Mobile Safari/537.36';
    expect(detectMobilePlatform(ua, 'Linux armv8l', 5)).toBe('android');
  });

  it('ignore un Mac de bureau', () => {
    const ua = 'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15';
    expect(detectMobilePlatform(ua, 'MacIntel', 0)).toBeNull();
  });

  it('ignore un PC Windows', () => {
    const ua = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0 Safari/537.36';
    expect(detectMobilePlatform(ua, 'Win32', 0)).toBeNull();
  });
});
