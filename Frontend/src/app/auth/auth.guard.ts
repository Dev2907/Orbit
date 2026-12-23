import { inject } from '@angular/core';
import { CanActivateChildFn, CanActivateFn, Router } from '@angular/router';
import { map } from 'rxjs';
import { AuthStateService } from './auth-state.service';

/** Restore the session or redirect unauthenticated navigation to sign-in. */
function requireAuthentication(returnUrl: string) {
    const authState = inject(AuthStateService);
    const router = inject(Router);

    return authState.ensureAuthenticated().pipe(
        map((authenticated) => {
            if (authenticated) return true;
            return router.createUrlTree(['/signin'], {
                queryParams: { returnUrl },
            });
        }),
    );
}

export const authGuard: CanActivateFn = (_route, state) => requireAuthentication(state.url);
export const authChildGuard: CanActivateChildFn = (_route, state) =>
    requireAuthentication(state.url);
