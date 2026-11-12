// Gestes « humains » filmables : curseur visible, déplacements fluides, frappe au clavier.
export const CURSOR_SCRIPT = ({ touch }) => {
  const install = () => {
    if (document.getElementById('__demo_cursor')) return;
    const c = document.createElement('div');
    c.id = '__demo_cursor';
    c.style.cssText = 'position:fixed;left:-100px;top:-100px;z-index:2147483647;pointer-events:none;transition:transform .12s ease;';
    c.innerHTML = touch
      ? '<div style="width:34px;height:34px;margin:-17px 0 0 -17px;border-radius:50%;background:rgba(30,30,30,.28);border:2px solid rgba(255,255,255,.9);box-shadow:0 2px 8px rgba(0,0,0,.25)"></div>'
      : '<svg width="28" height="28" viewBox="0 0 24 24" style="filter:drop-shadow(0 2px 3px rgba(0,0,0,.35))"><path d="M4 2l16 9.5-7 1.6-3.6 6.9z" fill="#111" stroke="#fff" stroke-width="1.6" stroke-linejoin="round"/></svg>';
    document.documentElement.appendChild(c);
    if (touch) c.style.opacity = '0';
    const ring = (x, y) => {
      const r = document.createElement('div');
      r.style.cssText = `position:fixed;left:${x}px;top:${y}px;width:12px;height:12px;margin:-6px 0 0 -6px;border-radius:50%;border:3px solid #E8531A;z-index:2147483646;pointer-events:none;transition:all .45s ease-out;opacity:.9`;
      document.documentElement.appendChild(r);
      requestAnimationFrame(() => { r.style.width = r.style.height = '54px'; r.style.margin = '-27px 0 0 -27px'; r.style.opacity = '0'; });
      setTimeout(() => r.remove(), 600);
    };
    addEventListener('mousemove', e => { c.style.left = e.clientX + 'px'; c.style.top = e.clientY + 'px'; }, true);
    addEventListener('mousedown', e => {
      c.style.transform = 'scale(.82)'; ring(e.clientX, e.clientY);
      if (touch) c.style.opacity = '1';
    }, true);
    addEventListener('mouseup', () => { c.style.transform = ''; if (touch) setTimeout(() => (c.style.opacity = '0'), 250); }, true);
  };
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', install); else install();
};

const sleep = ms => new Promise(r => setTimeout(r, ms));
const ease = t => (t < .5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2);

export function human(page) {
  let pos = { x: page.viewportSize().width / 2, y: page.viewportSize().height / 2 };
  const h = {
    sleep,
    async moveTo(target, { duration = 650 } = {}) {
      let x, y;
      if (typeof target === 'object' && 'x' in target) ({ x, y } = target);
      else {
        const loc = typeof target === 'string' ? page.locator(target).first() : target;
        await loc.waitFor({ state: 'visible', timeout: 15000 });
        await loc.scrollIntoViewIfNeeded();
        const b = await loc.boundingBox();
        x = b.x + b.width / 2; y = b.y + b.height / 2;
      }
      const steps = Math.max(8, Math.round(duration / 16));
      const from = { ...pos };
      for (let i = 1; i <= steps; i++) {
        const k = ease(i / steps);
        await page.mouse.move(from.x + (x - from.x) * k, from.y + (y - from.y) * k);
        await sleep(duration / steps);
      }
      pos = { x, y };
    },
    async click(target, opts = {}) {
      await h.moveTo(target, opts);
      await sleep(opts.pause ?? 180);
      await page.mouse.down(); await sleep(90); await page.mouse.up();
      await sleep(opts.after ?? 450);
    },
    async type(target, text, { delay = 55 } = {}) {
      await h.click(target, { after: 150 });
      await page.keyboard.type(text, { delay });
      await sleep(250);
    },
    async scroll(dy, { duration = 900 } = {}) {
      const steps = Math.max(10, Math.round(duration / 16));
      let done = 0;
      for (let i = 1; i <= steps; i++) {
        const target = Math.round(dy * ease(i / steps));
        await page.evaluate(([dy, x, y]) => {
          let el = document.elementFromPoint(x, y);
          while (el && el !== document.body) {
            const st = getComputedStyle(el);
            if (/(auto|scroll)/.test(st.overflowY) && el.scrollHeight > el.clientHeight) break;
            el = el.parentElement;
          }
          (el && el !== document.body ? el : document.scrollingElement).scrollBy(0, dy);
        }, [target - done, pos.x, pos.y]);
        done = target;
        await sleep(duration / steps);
      }
      await sleep(200);
    },
    async settle(ms = 700) {
      await page.waitForLoadState('networkidle').catch(() => {});
      await sleep(ms);
    },
  };
  return h;
}
