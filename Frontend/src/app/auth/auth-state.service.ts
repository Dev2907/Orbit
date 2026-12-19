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
    login(request: LoginRequest): Observable<AuthTokenResponse> {
        return this.authApi.login(request).pipe(tap((response) => this.acceptSession(response)));
    }

    ensureAuthenticated(): Observable<boolean> {
        if (this.hasUsableAccessToken()) return of(true);
        return this.refreshSession();
    }

    refreshAfterUnauthorized(tokenUsed: string | null): Observable<boolean> {
        const currentToken = this.accessTokenState();
        if (currentToken && currentToken !== tokenUsed && this.hasUsableAccessToken())
            return of(true);
        return this.refreshSession();
    }

    clearSession(): void {
        this.accessTokenState.set(null);
        this.accessTokenExpiresAt.set(0);
        this.authenticatedUserState.set(null);
    }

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
            shareReplay({ bufferSize: 1, refCount: false }),
        );
        this.refreshInFlight = refreshRequest;
        return refreshRequest;
    }

    private acceptSession(response: AuthTokenResponse): void {
        this.accessTokenState.set(response.accessToken);
        this.accessTokenExpiresAt.set(Date.now() + response.expiresInSeconds * 1000);
        this.authenticatedUserState.set(response.user);
    }

    private hasUsableAccessToken(): boolean {
        return this.accessTokenState() !== null && this.accessTokenExpiresAt() > Date.now() + 1000;
    }
}
