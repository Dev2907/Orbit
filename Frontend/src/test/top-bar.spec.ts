import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { routes } from '../app/app.routes';
import { TopBar } from '../app/layout/top-bar/top-bar';
import { NotificationApi, NotificationList } from '../app/notifications/notification-api';
import { Observable, of } from 'rxjs';
import { vi } from 'vitest';

describe('TopBar', () => {
    const api = {
        list: vi.fn((): Observable<NotificationList> => of({ items: [], notificationCount: 0 })),
        delete: vi.fn(() => of(undefined)),
        clear: vi.fn(() => of(undefined)),
    };
    beforeEach(async () => {
        vi.clearAllMocks();
        api.list.mockReturnValue(of({ items: [], notificationCount: 0 }));
        await TestBed.configureTestingModule({
            imports: [TopBar],
            providers: [provideRouter(routes), { provide: NotificationApi, useValue: api }],
        }).compileComponents();
    });

    it('shows the current date', () => {
        const fixture = TestBed.createComponent(TopBar);
        fixture.detectChanges();

        const date = fixture.nativeElement.querySelector('time') as HTMLTimeElement;
        expect(date.textContent?.trim()).not.toBe('');
        expect(date.dateTime).toMatch(/^\d{4}-\d{2}-\d{2}$/);
    });

    it('links to task and event creation', () => {
        const fixture = TestBed.createComponent(TopBar);
        fixture.detectChanges();

        (fixture.nativeElement.querySelector('.new-button') as HTMLButtonElement).click();
        fixture.detectChanges();

        const menuItems = fixture.nativeElement.querySelectorAll(
            '.menu-item',
        ) as NodeListOf<HTMLElement>;
        expect(menuItems).toHaveLength(2);
        expect(menuItems[0].tagName).toBe('A');
        expect(menuItems[0].getAttribute('href')).toBe('/tasks/new');
        expect(menuItems[1].tagName).toBe('A');
        expect(menuItems[1].getAttribute('href')).toBe('/events/new');
    });

    it('opens and closes the notification panel', () => {
        const fixture = TestBed.createComponent(TopBar);
        fixture.detectChanges();

        const notificationButton = fixture.nativeElement.querySelector(
            '.notification-button',
        ) as HTMLButtonElement;
        notificationButton.click();
        fixture.detectChanges();

        expect(fixture.nativeElement.querySelector('.notification-panel')).toBeTruthy();
        expect(notificationButton.getAttribute('aria-expanded')).toBe('true');

        document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
        fixture.detectChanges();

        expect(fixture.nativeElement.querySelector('.notification-panel')).toBeNull();
    });

    it('shows unread notifications and marks one read when opened', async () => {
        api.list.mockReturnValue(of({
            items: [{ id: 'n1', taskId: 'task-1', eventId: null, message: 'Task reminder: Study',
                createdAt: '2030-01-01T10:00:00Z' }],
            notificationCount: 1,
        }));
        const fixture = TestBed.createComponent(TopBar);
        fixture.detectChanges();
        (fixture.nativeElement.querySelector('.notification-button') as HTMLButtonElement).click();
        fixture.detectChanges();
        expect(fixture.nativeElement.querySelector('.notification-badge').textContent.trim()).toBe('1');
        (fixture.nativeElement.querySelector('.notification-item') as HTMLButtonElement).click();
        expect(api.delete).toHaveBeenCalledWith('n1');
    });

    it('shows a new reminder automatically without opening the bell', () => {
        vi.useFakeTimers();
        try {
            const fixture = TestBed.createComponent(TopBar);
            fixture.detectChanges();
            vi.advanceTimersByTime(0);
            const item = { id: 'new-1', taskId: 'task-1', eventId: null, message: 'Task reminder: Study',
                createdAt: '2030-01-01T10:00:00Z' };
            api.list.mockReturnValue(of({ items: [item], notificationCount: 1 }));
            vi.advanceTimersByTime(5_000);
            fixture.detectChanges();
            expect(fixture.nativeElement.querySelector('.notification-badge').textContent.trim()).toBe('1');
            expect(fixture.nativeElement.querySelector('.notification-toast').textContent).toContain('Study');
            vi.advanceTimersByTime(8_000);
            fixture.detectChanges();
            expect(fixture.nativeElement.querySelector('.notification-toast')).toBeNull();
            fixture.destroy();
        } finally {
            vi.useRealTimers();
        }
    });

    it('shows the search input without storing or submitting its query yet', () => {
        const fixture = TestBed.createComponent(TopBar);
        fixture.detectChanges();

        const input = fixture.nativeElement.querySelector('input') as HTMLInputElement;
        expect(input.placeholder).toBe('Search anything');
    });
});
