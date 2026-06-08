// Configuration utilisée pour le build Docker / local : l'API est servie en
// même origine via le proxy nginx (location /api/ -> backend), donc apiUrl est
// relatif. Aucun problème de CORS, aucun port à coder en dur.
export const environment = {
  production: true,
  apiUrl: '/api',
  appVersion: '1.1.0',
  sentryDsn: ''
};
