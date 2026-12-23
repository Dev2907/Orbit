import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { EventApiService, EventListResponse } from '../app/events/event-api.service';
import { EventListPage } from '../app/events/event-list/event-list';

describe('EventListPage', () => {
    it('keeps archived search when changing the event status filter', async () => {
        const response: EventListResponse = {
            events: [],
            total: 0,
            allCount: 0,
            upcomingCount: 0,
            pastCount: 0,
            page: 0,
            size: 10,
        };
        const listEvents = vi.fn(() => of(response));
        await TestBed.configureTestingModule({
            imports: [EventListPage],
            providers: [provideRouter([]), { provide: EventApiService, useValue: { listEvents } }],
        }).compileComponents();
        const fixture = TestBed.createComponent(EventListPage);
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        const search = fixture.nativeElement.querySelector(
            'input[type="search"]',
        ) as HTMLInputElement;
        search.value = '#archived viva';
        search.dispatchEvent(new Event('input'));
        await vi.waitFor(() =>
            expect(listEvents).toHaveBeenCalledWith(
                '#archived viva',
                'all',
                0,
                10,
                'upcoming',
                '',
                '',
            ),
        );
        (
            fixture.nativeElement.querySelectorAll('.status-tabs button')[2] as HTMLButtonElement
        ).click();
        fixture.detectChanges();
        await fixture.whenStable();
        expect(listEvents).toHaveBeenCalledWith(
            '#archived viva',
            'past',
            0,
            10,
            'upcoming',
            '',
            '',
        );
    });

    it('restores an archived event from the row menu', async () => {
        const response: EventListResponse = {
            events: [
                {
                    id: 'event-1',
                    name: 'Old viva',
                    startsAt: '2026-12-23T09:00:00Z',
                    endsAt: '2026-12-23T10:00:00Z',
                    tags: [],
                    archived: true,
                    remindBeforeMinutes: null,
                },
            ],
            total: 1,
            allCount: 1,
            upcomingCount: 1,
            pastCount: 0,
            page: 0,
            size: 10,
        };
        const restoreEvent = vi.fn(() => of(undefined));
        await TestBed.configureTestingModule({
            imports: [EventListPage],
            providers: [
                provideRouter([]),
                {
                    provide: EventApiService,
                    useValue: { listEvents: () => of(response), restoreEvent },
                },
            ],
        }).compileComponents();
        const fixture = TestBed.createComponent(EventListPage);
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        (
            fixture.nativeElement.querySelector('orbit-list-item-menu .more') as HTMLButtonElement
        ).click();
        fixture.detectChanges();
        const restore = fixture.nativeElement.querySelector('.archive') as HTMLButtonElement;
        expect(restore.textContent?.trim()).toBe('Restore this event');
        restore.click();
        expect(restoreEvent).toHaveBeenCalledWith('event-1');
    });

    it('requests the selected page and filters by status', async () => {
        const response: EventListResponse = {
            events: [
                {
                    id: 'event-1',
                    name: 'Viva',
                    startsAt: '2026-12-23T09:00:00Z',
                    endsAt: '2026-12-23T10:00:00Z',
                    tags: ['Study'],
                    archived: false,
                    remindBeforeMinutes: null,
                },
            ],
            total: 12,
            allCount: 12,
            upcomingCount: 10,
            pastCount: 2,
            page: 0,
            size: 10,
        };
        const listEvents = vi.fn(() => of(response));
        const archiveEvent = vi.fn(() => of(undefined));
        await TestBed.configureTestingModule({
            imports: [EventListPage],
            providers: [
                provideRouter([]),
                { provide: EventApiService, useValue: { listEvents, archiveEvent } },
            ],
        }).compileComponents();
        const fixture = TestBed.createComponent(EventListPage);
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        expect(listEvents).toHaveBeenCalledWith('', 'all', 0, 10, 'upcoming', '', '');
        expect(fixture.nativeElement.querySelectorAll('.event-row')).toHaveLength(1);
        (
            fixture.nativeElement.querySelector('[aria-label="Next page"]') as HTMLButtonElement
        ).click();
        fixture.detectChanges();
        await fixture.whenStable();
        expect(listEvents).toHaveBeenCalledWith('', 'all', 1, 10, 'upcoming', '', '');
        const buttons = fixture.nativeElement.querySelectorAll(
            '.status-tabs button',
        ) as NodeListOf<HTMLButtonElement>;
        buttons[2].click();
        fixture.detectChanges();
        await fixture.whenStable();
        expect(listEvents).toHaveBeenCalledWith('', 'past', 0, 10, 'upcoming', '', '');
        (
            fixture.nativeElement.querySelector('orbit-list-item-menu .more') as HTMLButtonElement
        ).click();
        fixture.detectChanges();
        const archive = fixture.nativeElement.querySelector('.archive') as HTMLButtonElement;
        expect(archive.textContent?.trim()).toBe('Archive this event');
        archive.click();
        expect(archiveEvent).toHaveBeenCalledWith('event-1');
    });
});
