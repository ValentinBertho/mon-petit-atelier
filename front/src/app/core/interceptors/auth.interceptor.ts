import { HttpInterceptorFn } from '@angular/common/http';
import { environment } from '../../../environments/environment';
import { APP_VERSION } from '../app-version';

/**
 * La session tient dans un cookie httpOnly posé par l'API : il suffit de demander au navigateur
 * de l'envoyer. Aucun jeton n'est lu ni ajouté par le script. Les appels à l'API portent la
 * version de l'application, pour repérer les écrans restés sur une ancienne version.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(environment.apiUrl)) return next(req.clone({ withCredentials: true }));
  return next(req.clone({ withCredentials: true, setHeaders: { 'X-App-Version': APP_VERSION } }));
};
