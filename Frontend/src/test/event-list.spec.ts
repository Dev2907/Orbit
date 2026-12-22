import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { EventApiService, EventListResponse } from '../app/events/event-api.service';
import { EventListPage } from '../app/events/event-list/event-list';

describe('EventListPage', () => {
  it('requests the selected page and filters by status', async () => {
    const response: EventListResponse = {
      events: [{ id: 'event-1', name: 'Viva', startsAt: '2026-12-23T09:00:00Z', endsAt: '2026-12-23T10:00:00Z', tags: ['Study'] }],
      total: 12, allCount: 12, upcomingCount: 10, pastCount: 2, page: 0, size: 10,
    };
    const listEvents = vi.fn(() => of(response));
    await TestBed.configureTestingModule({ imports: [EventListPage], providers: [provideRouter([]),
      { provide: EventApiService, useValue: { listEvents } }] }).compileComponents();
    const fixture = TestBed.createComponent(EventListPage);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(listEvents).toHaveBeenCalledWith('', 'all', 0, 10, 'upcoming', '', '');
    expect(fixture.nativeElement.querySelectorAll('.event-row')).toHaveLength(1);
    (fixture.nativeElement.querySelector('[aria-label="Next page"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    await fixture.whenStable();
    expect(listEvents).toHaveBeenCalledWith('', 'all', 1, 10, 'upcoming', '', '');
    const buttons = fixture.nativeElement.querySelectorAll('.status-tabs button') as NodeListOf<HTMLButtonElement>;
    buttons[2].click();
    fixture.detectChanges();
    await fixture.whenStable();
    expect(listEvents).toHaveBeenCalledWith('', 'past', 0, 10, 'upcoming', '', '');
  });
});
