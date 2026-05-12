import { inject } from '@angular/core';
import { HttpInterceptorFn } from '@angular/common/http';
import { AuthService } from '../services/auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);

  // Always send cookies (httpOnly jwt cookie) for authenticated endpoints
  let clonedReq = req.clone({ withCredentials: true });

  if (req.url.includes('/public/')) {
    return next(clonedReq);
  }

  // Also attach Authorization header for backward compatibility
  // (used by API clients, mobile apps, and SSE connections)
  const token = authService.getToken();
  if (token) {
    clonedReq = clonedReq.clone({
      setHeaders: {
        Authorization: `Bearer ${token}`
      }
    });
  }

  return next(clonedReq);
};
