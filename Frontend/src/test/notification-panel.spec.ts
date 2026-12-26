import { TestBed } from '@angular/core/testing';
import { NotificationPanel } from '../app/notifications/notification-panel/notification-panel';

describe('NotificationPanel', () => {
    beforeEach(async () => {
        await TestBed.configureTestingModule({ imports: [NotificationPanel] }).compileComponents();
    });

    it('shows an informative empty state', () => {
        const fixture = TestBed.createComponent(NotificationPanel);
        fixture.componentRef.setInput('items', []);
        fixture.componentRef.setInput('notificationCount', 0);
        fixture.componentRef.setInput('loaded', true);
        fixture.detectChanges();
        expect(fixture.nativeElement.querySelector('.empty-state').textContent).toContain("You're all caught up");
        expect(fixture.nativeElement.querySelector('.read-all')).toBeNull();
    });

    it('groups reminders and emits the selected item', () => {
        const fixture = TestBed.createComponent(NotificationPanel);
        const item = { id: 'n1', taskId: 't1', eventId: null, message: 'Study',
            createdAt: new Date().toISOString() };
        let selected: unknown;
        fixture.componentInstance.selected.subscribe((value) => selected = value);
        fixture.componentRef.setInput('items', [item]);
        fixture.componentRef.setInput('notificationCount', 1);
        fixture.componentRef.setInput('loaded', true);
        fixture.detectChanges();
        expect(fixture.nativeElement.querySelector('h3').textContent.trim()).toBe('Today');
        expect(fixture.nativeElement.querySelector('.unread-dot')).toBeTruthy();
        fixture.nativeElement.querySelector('.notification-item').click();
        expect(selected).toEqual(item);
    });
});
