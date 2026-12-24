import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { BehaviorSubject, of, throwError } from 'rxjs';
import { CalendarApiService } from '../app/calendar/calendar-api.service';
import { CalendarPage } from '../app/calendar/calendar-page';

describe('CalendarPage', () => {
    it('loads the visible month once and links each day to its agenda', async () => {
        const params = new BehaviorSubject(convertToParamMap({ month: '2030-01' }));
        const getRange = vi.fn(() =>
            of({
                spans: [
                    { id: 'long', name: 'Project month', start: '2030-01-01', end: '2030-01-31' },
                    { id: 'overlap', name: 'Workshop', start: '2030-01-08', end: '2030-01-10' },
                ],
                summary: {
                    date: '2030-01-15',
                    tasks: 3,
                    events: 2,
                    dueSoon: 1,
                    todayItems: [],
                    upcoming: [
                        {
                            id: '1',
                            name: 'Viva',
                            type: 'event',
                            date: '2030-01-15',
                            time: '09:00',
                            ongoing: false,
                        },
                    ],
                },
                days: [
                    {
                        date: '2030-01-15',
                        total: 5,
                        items: [
                            {
                                id: '1',
                                name: 'Viva',
                                type: 'event' as const,
                                time: '09:00',
                                status: null,
                                priority: null,
                            },
                            {
                                id: '2',
                                name: 'Read notes',
                                type: 'task' as const,
                                time: '10:00',
                                status: 'OPEN',
                                priority: 2,
                            },
                            {
                                id: '3',
                                name: 'Review',
                                type: 'task' as const,
                                time: '11:00',
                                status: 'OPEN',
                                priority: 1,
                            },
                        ],
                    },
                ],
            }),
        );
        await TestBed.configureTestingModule({
            imports: [CalendarPage],
            providers: [
                provideRouter([]),
                { provide: ActivatedRoute, useValue: { queryParamMap: params } },
                { provide: CalendarApiService, useValue: { getRange } },
            ],
        }).compileComponents();
        const fixture = TestBed.createComponent(CalendarPage);
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        expect(getRange).toHaveBeenCalledOnce();
        expect(getRange).toHaveBeenCalledWith('2029-12-31', 35);
        const spans = fixture.nativeElement.querySelectorAll(
            '.event-span',
        ) as NodeListOf<HTMLElement>;
        expect(spans.length).toBe(6);
        expect(fixture.nativeElement.querySelectorAll('.event-span.span-start').length).toBe(2);
        expect(fixture.nativeElement.querySelectorAll('.event-span.span-end').length).toBe(2);
        const day = fixture.nativeElement.querySelector(
            '[aria-label*="6 items"]',
        ) as HTMLAnchorElement;
        expect(day.textContent).toContain('Viva');
        expect(day.textContent).toContain('+2 more');
        expect(day.getAttribute('href')).toContain('/agenda?date=2030-01-15');
        expect(fixture.nativeElement.querySelector('.calendar-rail .stats')?.textContent).toContain(
            'Due in 24h',
        );
        expect(fixture.nativeElement.querySelector('.up-next a')?.textContent).toContain('Viva');
        const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
        const capture = fixture.nativeElement.querySelector('.capture input') as HTMLInputElement;
        capture.value = 'Study group';
        capture.dispatchEvent(new Event('input'));
        fixture.detectChanges();
        (
            fixture.nativeElement.querySelector(
                '.capture-actions button[type="button"]',
            ) as HTMLButtonElement
        ).click();
        expect(navigate).toHaveBeenCalledWith(['/events/new'], {
            queryParams: { name: 'Study group' },
        });
        (
            fixture.nativeElement.querySelector('[aria-label="Next month"]') as HTMLButtonElement
        ).click();
        expect(navigate).toHaveBeenCalledWith(['/calendar'], { queryParams: { month: '2030-02' } });
        params.next(convertToParamMap({ month: '2030-02' }));
        fixture.detectChanges();
        await fixture.whenStable();
        expect(getRange).toHaveBeenCalledTimes(2);
    });

    it('retries failed calendar loads', async () => {
        const getRange = vi
            .fn()
            .mockReturnValueOnce(throwError(() => new Error('offline')))
            .mockReturnValue(of({ days: [] }));
        await TestBed.configureTestingModule({
            imports: [CalendarPage],
            providers: [
                provideRouter([]),
                {
                    provide: ActivatedRoute,
                    useValue: {
                        queryParamMap: new BehaviorSubject(convertToParamMap({ month: 'invalid' })),
                    },
                },
                { provide: CalendarApiService, useValue: { getRange } },
            ],
        }).compileComponents();
        const fixture = TestBed.createComponent(CalendarPage);
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        expect(fixture.nativeElement.querySelector('[role="alert"]')).not.toBeNull();
        (fixture.nativeElement.querySelector('.error button') as HTMLButtonElement).click();
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        expect(getRange).toHaveBeenCalledTimes(2);
        expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
    });
});
