import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { routes } from '../app/app.routes';
import { TopBar } from '../app/layout/top-bar/top-bar';

describe('TopBar', () => {
    beforeEach(async () => {
        await TestBed.configureTestingModule({
            imports: [TopBar],
            providers: [provideRouter(routes)],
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

    it('shows the search input without storing or submitting its query yet', () => {
        const fixture = TestBed.createComponent(TopBar);
        fixture.detectChanges();

        const input = fixture.nativeElement.querySelector('input') as HTMLInputElement;
        expect(input.placeholder).toBe('Search anything');
    });
});
