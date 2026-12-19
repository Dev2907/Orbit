import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, Routes } from '@angular/router';
import { of } from 'rxjs';
import { AuthStateService } from '../app/auth/auth-state.service';
import { authGuard } from '../app/auth/auth.guard';

@Component({ standalone: true, template: '' })
class TestPage {}

describe('authGuard', () => {
    it('redirects unauthenticated visitors to sign in and remembers the requested URL', async () => {
        const routes: Routes = [
            { path: 'signin', component: TestPage },
            { path: 'private', component: TestPage, canActivate: [authGuard] },
        ];

        TestBed.configureTestingModule({
            imports: [TestPage],
            providers: [
                provideRouter(routes),
                { provide: AuthStateService, useValue: { ensureAuthenticated: () => of(false) } },
            ],
        });

        const router = TestBed.inject(Router);
        await router.navigateByUrl('/private');

        expect(router.url).toContain('/signin');
        expect(router.url).toContain('returnUrl');
        expect(decodeURIComponent(router.url)).toContain('/private');
    });
});
