import { Injectable, inject, signal } from '@angular/core';
import { Observable, catchError, finalize, map, of, shareReplay, tap } from 'rxjs';
import {
    AuthApiService,
    AuthenticatedUser,
    AuthTokenResponse,
    LoginRequest,
} from './auth-api.service';

@Injectable({ providedIn: 'root' })
export class AuthStateService {
    private readonly authApi = inject(AuthApiService);
    private readonly accessTokenState = signal<string | null>(null);
    private readonly accessTokenExpiresAt = signal(0);
    private readonly authenticatedUserState = signal<AuthenticatedUser | null>(null);
    private refreshInFlight: Observable<boolean> | null = null;

    readonly accessToken = this.accessTokenState.asReadonly();
    readonly user = this.authenticatedUserState.asReadonly();
    /** Sign in and store the returned access token and user in memory. */
    login(request: LoginRequest): Observable<AuthTokenResponse> {
        return this.authApi.login(request).pipe(tap((response) => this.acceptSession(response)));
    }

    /** Use the current access token or try to restore the session. */
    ensureAuthenticated(): Observable<boolean> {
        if (this.hasUsableAccessToken()) return of(true);
        return this.refreshSession();
    }

    /** Reuse a newer token if another request already refreshed it. */
    refreshAfterUnauthorized(tokenUsed: string | null): Observable<boolean> {
        const currentToken = this.accessTokenState();
        if (currentToken && currentToken !== tokenUsed && this.hasUsableAccessToken())
            return of(true);
        return this.refreshSession();
    }

    /** Remove the in-memory session data. */
    clearSession(): void {
        this.accessTokenState.set(null);
        this.accessTokenExpiresAt.set(0);
        this.authenticatedUserState.set(null);
    }

    /** Share one refresh request among concurrent subscribers. */
    private refreshSession(): Observable<boolean> {
        if (this.refreshInFlight) return this.refreshInFlight;

        const refreshRequest = this.authApi.refresh().pipe(
            tap((response) => this.acceptSession(response)),
            map(() => true),
            catchError(() => {
                this.clearSession();
                return of(false);
            }),
            finalize(() => {
                this.refreshInFlight = null;
            }),
            // Concurrent subscribers must share the same HTTP refresh.
            shareReplay({ bufferSize: 1, refCount: false }),
        );
        this.refreshInFlight = refreshRequest;
        return refreshRequest;
    }

    /** Store the access token, its expiry, and the signed-in user. */
    private acceptSession(response: AuthTokenResponse): void {
        this.accessTokenState.set(response.accessToken);
        this.accessTokenExpiresAt.set(Date.now() + response.expiresInSeconds * 1000);
        this.authenticatedUserState.set(response.user);
    }

    /** Check whether the access token is still valid with a small expiry buffer. */
    private hasUsableAccessToken(): boolean {
        return this.accessTokenState() !== null && this.accessTokenExpiresAt() > Date.now() + 1000;
    }
}
