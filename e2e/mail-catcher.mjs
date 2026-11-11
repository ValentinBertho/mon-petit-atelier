// Faux service Resend pour les tests de bout en bout.
//
// L'API envoie ses e-mails à POST {RESEND_BASE_URL}/emails. En pointant RESEND_BASE_URL ici, les
// e-mails (code de réservation, lien magique…) restent sur la machine et les tests les relisent
// par GET /emails?to=<adresse>. Rien ne part sur Internet. Aucune dépendance : module http de Node.
import http from 'node:http';

const port = Number(process.env.MAIL_CATCHER_PORT ?? 4599);
const emails = [];

const server = http.createServer((req, res) => {
  const url = new URL(req.url, `http://localhost:${port}`);
  if (req.method === 'POST' && url.pathname === '/emails') {
    let body = '';
    req.on('data', chunk => (body += chunk));
    req.on('end', () => {
      const payload = JSON.parse(body || '{}');
      const id = `e2e-${emails.length + 1}`;
      for (const to of [].concat(payload.to ?? [])) {
        emails.push({ id, to: String(to).toLowerCase(), subject: payload.subject, html: payload.html, at: Date.now() });
      }
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ id }));
    });
    return;
  }
  if (req.method === 'GET' && url.pathname === '/emails') {
    const to = url.searchParams.get('to')?.toLowerCase();
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify(to ? emails.filter(e => e.to === to) : emails));
    return;
  }
  if (req.method === 'GET' && url.pathname === '/health') {
    res.writeHead(200);
    res.end('ok');
    return;
  }
  res.writeHead(404);
  res.end();
});

server.listen(port, () => console.log(`[mail-catcher] à l'écoute sur http://localhost:${port}`));
