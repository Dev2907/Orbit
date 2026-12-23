import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { HttpContextToken } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { AuthStateService } from './auth-state.service';

const AUTH_RETRIED = new HttpContextToken<boolean>(() => false);

/** Identify authentication endpoints that bypass the interceptor. */
function isPublicAuthRequest(url: string): boolean {
    return /^\/api\/auth\/(signup|login|refresh)(?:\?|$)/.test(url);
}

/** Redirect to sign-in with a local return URL. */
function signInWithReturnUrl(router: Router): void {
    const returnUrl = router.url;
    const queryParams =
        returnUrl.startsWith('/') && !returnUrl.startsWith('//') ? { returnUrl } : {};
    void router.navigate(['/signin'], { queryParams });
}

/** Attach the access token and retry once after a successful refresh. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
    if (!request.url.startsWith('/api/') || isPublicAuthRequest(request.url)) {
        return next(request);
    }

    const authState = inject(AuthStateService);
    const router = inject(Router);
    const tokenUsed = authState.accessToken();
    const authenticatedRequest = tokenUsed
        ? request.clone({ setHeaders: { Authorization: `Bearer ${tokenUsed}` } })
        : request;

    return next(authenticatedRequest).pipe(
        catchError((error: unknown) => {
            if (
                !(error instanceof HttpErrorResponse) ||
                error.status !== 401 ||
                request.context.get(AUTH_RETRIED)
            ) {
                return throwError(() => error);
            }

            return authState.refreshAfterUnauthorized(tokenUsed).pipe(
                switchMap((refreshed) => {
                    const newToken = authState.accessToken();
                    if (!refreshed || !newToken) {
                        authState.clearSession();
                        signInWithReturnUrl(router);
                        return throwError(() => error);
                    }

                    const retry = request.clone({
                        setHeaders: { Authorization: `Bearer ${newToken}` },
                        context: request.context.set(AUTH_RETRIED, true),
                    });
                    return next(retry).pipe(
                        catchError((retryError: unknown) => {
                            if (
                                retryError instanceof HttpErrorResponse &&
                                retryError.status === 401
                            ) {
                                authState.clearSession();
                                signInWithReturnUrl(router);
                            }
                            return throwError(() => retryError);
                        }),
                    );
                }),
            );
        }),
    );
};
