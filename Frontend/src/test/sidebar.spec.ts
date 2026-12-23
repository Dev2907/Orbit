import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { provideRouter } from '@angular/router';
import { Sidebar } from '../app/layout/sidebar/sidebar';
import { routes } from '../app/app.routes';
import { AuthStateService } from '../app/auth/auth-state.service';
import { of } from 'rxjs';
import { EventApiService } from '../app/events/event-api.service';

describe('Sidebar', () => {
    beforeEach(async () => {
        await TestBed.configureTestingModule({
            imports: [Sidebar],
            providers: [
                provideRouter(routes),
                {
                    provide: EventApiService,
                    useValue: { getSidebarCounts: () => of({ taskCount: 7, eventCount: 3 }) },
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

    it('shows task and event counts with navigation links', () => {
        const fixture = TestBed.createComponent(Sidebar);
        fixture.detectChanges();
        expect(
            fixture.nativeElement.querySelector('a[href="/tasks"] .nav-count').textContent.trim(),
        ).toBe('7');
        expect(
            fixture.nativeElement.querySelector('a[href="/events"] .nav-count').textContent.trim(),
        ).toBe('3');
    });

    it('uses route links for Calendar and Agenda', async () => {
        const fixture = TestBed.createComponent(Sidebar);
        await TestBed.inject(Router).navigateByUrl('/calendar');
        await fixture.whenStable();
        fixture.detectChanges();

        const calendarLink = fixture.nativeElement.querySelector(
            'a[href="/calendar"]',
        ) as HTMLAnchorElement;
        const agendaLink = fixture.nativeElement.querySelector(
            'a[href="/agenda"]',
        ) as HTMLAnchorElement;
        expect(calendarLink.classList.contains('nav-item-active')).toBe(true);
        expect(calendarLink.getAttribute('aria-current')).toBe('page');

        agendaLink.click();
        await fixture.whenStable();
        fixture.detectChanges();

        expect(agendaLink.classList.contains('nav-item-active')).toBe(true);
        expect(agendaLink.getAttribute('aria-current')).toBe('page');
        expect(calendarLink.classList.contains('nav-item-active')).toBe(false);
    });

    it('shows the signed-in username and derives the avatar initials from it', () => {
        const fixture = TestBed.createComponent(Sidebar);
        fixture.detectChanges();

        expect(fixture.nativeElement.querySelector('.profile-name').textContent.trim()).toBe(
            'orbit_user',
        );
        expect(fixture.nativeElement.querySelector('.profile-avatar').textContent.trim()).toBe(
            'OR',
        );
    });

    it('links to Tasks and marks it active on task routes', async () => {
        const fixture = TestBed.createComponent(Sidebar);
        await TestBed.inject(Router).navigateByUrl('/tasks/new');
        await fixture.whenStable();
        fixture.detectChanges();

        const tasksIndicator =
            fixture.nativeElement.querySelector('a[routerLink="/tasks"]') ??
            fixture.nativeElement.querySelector('a[href="/tasks"]');
        expect(tasksIndicator.tagName).toBe('A');
        expect(tasksIndicator.getAttribute('aria-current')).toBe('page');
        expect(tasksIndicator.classList.contains('nav-item-active')).toBe(true);
    });

    it('opens and closes the mobile navigation drawer', () => {
        const fixture = TestBed.createComponent(Sidebar);
        fixture.detectChanges();

        const menuButton = fixture.nativeElement.querySelector('.menu-toggle') as HTMLButtonElement;
        menuButton.click();
        fixture.detectChanges();

        expect(menuButton.getAttribute('aria-expanded')).toBe('true');
        expect(fixture.nativeElement.querySelector('.sidebar-open')).toBeTruthy();

        const backdrop = fixture.nativeElement.querySelector('.backdrop') as HTMLButtonElement;
        backdrop.click();
        fixture.detectChanges();

        expect(menuButton.getAttribute('aria-expanded')).toBe('false');
        expect(fixture.nativeElement.querySelector('.sidebar-open')).toBeNull();
    });
});
