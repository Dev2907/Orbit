import { TestBed } from '@angular/core/testing';
import { App } from '../app/app';
import { provideRouter, Router } from '@angular/router';
import { routes } from '../app/app.routes';
import { AuthStateService } from '../app/auth/auth-state.service';
import { of } from 'rxjs';
import { NotificationApi } from '../app/notifications/notification-api';

describe('App', () => {
    beforeEach(async () => {
        await TestBed.configureTestingModule({
            imports: [App],
            providers: [
                provideRouter(routes),
                {
                    provide: NotificationApi,
                    useValue: { list: () => of({ items: [], notificationCount: 0 }) },
                },
                {
                    provide: AuthStateService,
                    useValue: {
                        ensureAuthenticated: () => of(true),
                        user: () => ({
                            id: 'user-1',
                            email: 'orbit@example.com',
                            username: 'orbit_user',
                        }),
                    },
                },
            ],
        }).compileComponents();
    });

    it('should create the app shell with Orbit navigation', async () => {
        const fixture = TestBed.createComponent(App);
        await TestBed.inject(Router).navigateByUrl('/calendar');
        await fixture.whenStable();
        const compiled = fixture.nativeElement as HTMLElement;

        expect(compiled.querySelector('orbit-sidebar')).toBeTruthy();
        expect(
            compiled.querySelector('orbit-calendar-page h1 .desktop-title')?.textContent,
        ).toContain('Your calendar');
    });

    it('opens the task form from the New task menu', async () => {
        const fixture = TestBed.createComponent(App);
        await TestBed.inject(Router).navigateByUrl('/calendar');
        await fixture.whenStable();
        fixture.detectChanges();

        (fixture.nativeElement.querySelector('.new-button') as HTMLButtonElement).click();
        fixture.detectChanges();
        (fixture.nativeElement.querySelector('.menu-item') as HTMLAnchorElement).click();
        await fixture.whenStable();
        fixture.detectChanges();

        expect(fixture.nativeElement.querySelector('orbit-task-form')).toBeTruthy();
        expect(fixture.nativeElement.querySelector('orbit-calendar-page')).toBeNull();

        const tasksIndicator = fixture.nativeElement.querySelector(
            'a[href="/tasks"]',
        ) as HTMLElement;
        expect(tasksIndicator.tagName).not.toBe('BUTTON');
        expect(tasksIndicator.getAttribute('aria-current')).toBe('page');

        (
            fixture.nativeElement.querySelector('a[routerLink="/calendar"]') as HTMLAnchorElement
        ).click();
        await fixture.whenStable();
        fixture.detectChanges();

        expect(fixture.nativeElement.querySelector('orbit-task-form')).toBeNull();
        expect(
            fixture.nativeElement.querySelector('orbit-calendar-page h1')?.textContent,
        ).toContain('Your calendar');
    });

    it('returns to Calendar when the task form is cancelled', async () => {
        const fixture = TestBed.createComponent(App);
        await TestBed.inject(Router).navigateByUrl('/calendar');
        await fixture.whenStable();
        fixture.detectChanges();

        (fixture.nativeElement.querySelector('.new-button') as HTMLButtonElement).click();
        fixture.detectChanges();
        (fixture.nativeElement.querySelector('.menu-item') as HTMLAnchorElement).click();
        await fixture.whenStable();
        fixture.detectChanges();

        (fixture.nativeElement.querySelector('.cancel-button') as HTMLButtonElement).click();
        await fixture.whenStable();
        fixture.detectChanges();

        expect(fixture.nativeElement.querySelector('orbit-task-form')).toBeNull();
        expect(
            fixture.nativeElement.querySelector('orbit-calendar-page h1')?.textContent,
        ).toContain('Your calendar');
        expect(
            fixture.nativeElement.querySelector('a[href="/tasks"]')?.getAttribute('aria-current'),
        ).toBeFalsy();
    });
});
