/* Guides : choix « Garage auto / Atelier vélo ».
   La version est posée sur <html data-v> par le petit script en tête de page (avant l'affichage) ;
   ici, les boutons la changent, la mémorisent et la reportent dans l'adresse (?atelier=velo). */
(function () {
  'use strict';
  var KEY = 'mpa-guide-version';
  var root = document.documentElement;

  function apply(v) {
    root.setAttribute('data-v', v);
    document.querySelectorAll('[data-set-v]').forEach(function (b) {
      b.setAttribute('aria-pressed', String(b.getAttribute('data-set-v') === v));
    });
    document.querySelectorAll('a[data-keep-v]').forEach(function (a) {
      var url = new URL(a.getAttribute('href'), location.href);
      if (v === 'velo') url.searchParams.set('atelier', 'velo'); else url.searchParams.delete('atelier');
      a.setAttribute('href', url.pathname.split('/').pop() + url.search + url.hash);
    });
    document.querySelectorAll('video[data-src-auto]').forEach(function (vid) {
      var src = vid.getAttribute('data-src-' + v);
      var poster = vid.getAttribute('data-poster-' + v);
      if (vid.getAttribute('src') !== src) {
        vid.pause();
        vid.setAttribute('poster', poster);
        vid.setAttribute('src', src);
      }
    });
  }

  document.querySelectorAll('[data-set-v]').forEach(function (b) {
    b.addEventListener('click', function () {
      var v = b.getAttribute('data-set-v');
      try { localStorage.setItem(KEY, v); } catch (e) { /* navigation privée */ }
      var url = new URL(location.href);
      if (v === 'velo') url.searchParams.set('atelier', 'velo'); else url.searchParams.delete('atelier');
      history.replaceState(null, '', url.pathname + url.search + url.hash);
      apply(v);
    });
  });

  // Une seule vidéo à la fois sur la page.
  document.addEventListener('play', function (e) {
    document.querySelectorAll('video').forEach(function (vid) {
      if (vid !== e.target) vid.pause();
    });
  }, true);

  apply(root.getAttribute('data-v') === 'velo' ? 'velo' : 'auto');
})();
