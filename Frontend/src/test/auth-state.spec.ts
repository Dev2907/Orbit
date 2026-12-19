import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthStateService } from '../app/auth/auth-state.service';
import { AuthTokenResponse } from '../app/auth/auth-api.service';

const session: AuthTokenResponse = {
    accessToken: 'access-token-value',
    tokenType: 'Bearer',
    expiresInSeconds: 900,
    user: { id: 'user-id', email: 'orbit@example.com', username: 'orbit_user' },
};

describe('AuthStateService', () => {
    let authState: AuthStateService;
    let httpTestingController: HttpTestingController;

    beforeEach(() => {
        TestBed.configureTestingModule({
            providers: [provideHttpClient(), provideHttpClientTesting()],
        });
        authState = TestBed.inject(AuthStateService);
        httpTestingController = TestBed.inject(HttpTestingController);
    });

    afterEach(() => httpTestingController.verify());

    it('signs in through the API and keeps the access token in memory', () => {
        authState
            .login({ identifier: 'orbit_user', password: 'correct horse battery staple' })
            .subscribe();

        const request = httpTestingController.expectOne('/api/auth/login');
        expect(request.request.method).toBe('POST');
        expect(request.request.withCredentials).toBe(true);
        expect(request.request.body).toEqual({
            identifier: 'orbit_user',
            password: 'correct horse battery staple',
        });
        request.flush(session);

        expect(authState.accessToken()).toBe('access-token-value');
        expect(authState.user()?.username).toBe('orbit_user');
    });

    it('restores an existing login by refreshing the HttpOnly cookie', () => {
        let restored = false;
        authState.ensureAuthenticated().subscribe((authenticated) => (restored = authenticated));

        const request = httpTestingController.expectOne('/api/auth/refresh');
        expect(request.request.method).toBe('POST');
        expect(request.request.withCredentials).toBe(true);
        request.flush(session);

        expect(restored).toBe(true);
        expect(authState.accessToken()).toBe('access-token-value');
        expect(authState.user()?.username).toBe('orbit_user');
    });

    it('refreshes the session before allowing navigation when the access token has expired', () => {
        authState.login({ identifier: 'orbit_user', password: 'password' }).subscribe();
        httpTestingController
            .expectOne('/api/auth/login')
            .flush({ ...session, expiresInSeconds: 0 });

        let restored = false;
        authState.ensureAuthenticated().subscribe((authenticated) => (restored = authenticated));
        httpTestingController.expectOne('/api/auth/refresh').flush(session);

        expect(restored).toBe(true);
    });

    it('clears local auth state when the refresh cookie is no longer valid', () => {
        let restored = true;
        authState.ensureAuthenticated().subscribe((authenticated) => (restored = authenticated));

        httpTestingController.expectOne('/api/auth/refresh').flush(
            {
                code: 'REFRESH_TOKEN_INVALID',
                message: 'Refresh token is invalid or expired.',
                fieldErrors: {},
            },
            { status: 401, statusText: 'Unauthorized' },
        );

        expect(restored).toBe(false);
        expect(authState.accessToken()).toBeNull();
        expect(authState.user()).toBeNull();
    });
});
