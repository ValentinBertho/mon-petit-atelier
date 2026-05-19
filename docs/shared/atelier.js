/* Atelier — interactions partagées */
(function () {
  'use strict';

  // ── Reveal-on-scroll ─────────────────────────────────────────────
  const io = new IntersectionObserver(
    (entries) => {
      entries.forEach((e) => {
        if (e.isIntersecting) {
          e.target.classList.add('in');
          io.unobserve(e.target);
        }
      });
    },
    { threshold: 0.12, rootMargin: '0px 0px -8% 0px' }
  );
  document.querySelectorAll('.reveal').forEach((el) => io.observe(el));

  // ── Smooth scroll for anchor links (sidebar/toc) ─────────────────
  document.querySelectorAll('a[href^="#"]').forEach((a) => {
    a.addEventListener('click', (ev) => {
      const id = a.getAttribute('href');
      if (id && id.length > 1) {
        const tgt = document.querySelector(id);
        if (tgt) {
          ev.preventDefault();
          window.scrollTo({ top: tgt.getBoundingClientRect().top + window.scrollY - 24, behavior: 'smooth' });
          history.replaceState(null, '', id);
        }
      }
    });
  });

  // ── Active sidebar link based on scroll position ─────────────────
  const navLinks = document.querySelectorAll('[data-toc] a');
  if (navLinks.length) {
    const sections = Array.from(navLinks)
      .map((a) => document.querySelector(a.getAttribute('href')))
      .filter(Boolean);
    const update = () => {
      const y = window.scrollY + 120;
      let active = sections[0];
      for (const s of sections) {
        if (s.offsetTop <= y) active = s;
      }
      navLinks.forEach((a) => {
        a.classList.toggle('active', a.getAttribute('href') === '#' + active.id);
      });
    };
    window.addEventListener('scroll', update, { passive: true });
    update();
  }

  // ── Reading progress bar ─────────────────────────────────────────
  const progress = document.querySelector('[data-progress]');
  if (progress) {
    const upd = () => {
      const h = document.documentElement.scrollHeight - window.innerHeight;
      progress.style.transform = `scaleX(${h > 0 ? window.scrollY / h : 0})`;
    };
    window.addEventListener('scroll', upd, { passive: true });
    upd();
  }
})();
