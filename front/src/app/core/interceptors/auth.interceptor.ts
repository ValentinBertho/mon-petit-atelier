import { HttpInterceptorFn } from '@angular/common/http';

/**
 * La session tient dans un cookie httpOnly posé par l'API : il suffit de demander au navigateur
 * de l'envoyer. Aucun jeton n'est lu ni ajouté par le script.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => next(req.clone({ withCredentials: true }));
