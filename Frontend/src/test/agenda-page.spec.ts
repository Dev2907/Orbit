import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { BehaviorSubject, of, throwError } from 'rxjs';
import { AgendaPage } from '../app/agenda/agenda-page';
import { AgendaApiService, AgendaResponse } from '../app/agenda/agenda-api.service';
import { parseDateKey, shiftDate } from '../app/shared/calendar-date';
import { TaskApiService } from '../app/tasks/task-api.service';

describe('AgendaPage', () => {
    it('validates dates and shifts across month boundaries', () => {
        expect(parseDateKey('2030-02-30')).toBeNull();
        expect(parseDateKey('not-a-date')).toBeNull();
        expect(shiftDate('2030-01-31', 1)).toBe('2030-02-01');
        expect(shiftDate('2030-01-01', -1)).toBe('2029-12-31');
    });

    it('loads one request per page, groups linked tasks and updates completion', async () => {
        const params = new BehaviorSubject(convertToParamMap({ date: '2030-01-15' }));
        const task: AgendaResponse['tasks'][number] = {
            id: 'task-1',
            name: 'Read notes',
            eventId: null,
            eventName: null,
            deadline: '2030-01-15T12:00:00Z',
            priority: 3,
            status: 'OPEN',
            tags: [],
            archived: false,
            remindBeforeMinutes: 30,
        };
        const event: AgendaResponse['events'][number] = {
            id: 'event-1',
            name: 'Viva',
            startsAt: '2030-01-15T09:00:00Z',
            endsAt: '2030-01-15T10:00:00Z',
            tags: [],
            archived: false,
            remindBeforeMinutes: null,
        };
        const getDay = vi.fn((_date: string, page: number) =>
            of({
                tasks: [{ ...task, id: page ? 'task-2' : task.id }],
                events: page ? [] : [event],
                relatedTasks: page
                    ? []
                    : [
                          {
                              ...task,
                              id: 'linked-1',
                              eventId: event.id,
                              name: 'Prepare notes',
                              tags: ['Study'],
                              deadline: null,
                          },
                      ],
                taskTotal: 21,
                completed: 1,
                eventTotal: 1,
                hasMore: page === 0,
            } satisfies AgendaResponse),
        );
        const setCompletion = vi.fn(() => of(undefined));
        await TestBed.configureTestingModule({
            imports: [AgendaPage],
            providers: [
                provideRouter([]),
                { provide: ActivatedRoute, useValue: { queryParamMap: params } },
                { provide: AgendaApiService, useValue: { getDay } },
                { provide: TaskApiService, useValue: { setCompletion } },
            ],
        }).compileComponents();
        const fixture = TestBed.createComponent(AgendaPage);
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        expect(getDay).toHaveBeenCalledOnce();
        expect(getDay).toHaveBeenCalledWith('2030-01-15', 0);
        const rows = fixture.nativeElement.querySelectorAll(
            '.timeline-row',
        ) as NodeListOf<HTMLElement>;
        expect(rows[0].textContent).toContain('Viva');
        expect(rows[1].textContent).toContain('Read notes');
        expect(rows[0].querySelector('.linked-task')?.textContent).toContain('Prepare notes');
        expect(rows[0].querySelector('.linked-task')?.textContent).toContain('Study');
        expect(
            fixture.nativeElement
                .querySelector('[role="progressbar"]')
                .getAttribute('aria-valuenow'),
        ).toBe('5');
        (fixture.nativeElement.querySelectorAll('.filters button')[2] as HTMLButtonElement).click();
        fixture.detectChanges();
        expect(fixture.nativeElement.querySelectorAll('.timeline-row')).toHaveLength(1);
        (fixture.nativeElement.querySelectorAll('.filters button')[0] as HTMLButtonElement).click();
        (fixture.nativeElement.querySelector('.load-more') as HTMLButtonElement).click();
        fixture.detectChanges();
        expect(getDay).toHaveBeenCalledTimes(2);
        expect(getDay).toHaveBeenLastCalledWith('2030-01-15', 1);
        const checkbox = fixture.nativeElement.querySelector(
            '.task-row > .row-card .completion-check input',
        ) as HTMLInputElement;
        checkbox.click();
        expect(setCompletion).toHaveBeenCalledWith('task-1', true);
    });

    it('retries failed loads and requests the new day when the route changes', async () => {
        const params = new BehaviorSubject(convertToParamMap({ date: '2030-01-15' }));
        const getDay = vi
            .fn()
            .mockReturnValueOnce(throwError(() => new Error('offline')))
            .mockReturnValue(
                of({
                    tasks: [],
                    events: [],
                    relatedTasks: [],
                    taskTotal: 0,
                    completed: 0,
                    eventTotal: 0,
                    hasMore: false,
                } satisfies AgendaResponse),
            );
        await TestBed.configureTestingModule({
            imports: [AgendaPage],
            providers: [
                provideRouter([]),
                { provide: ActivatedRoute, useValue: { queryParamMap: params } },
                { provide: AgendaApiService, useValue: { getDay } },
                { provide: TaskApiService, useValue: {} },
            ],
        }).compileComponents();
        const fixture = TestBed.createComponent(AgendaPage);
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain(
            'Could not load',
        );
        (fixture.nativeElement.querySelector('.error button') as HTMLButtonElement).click();
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
        const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
        (
            fixture.nativeElement.querySelector('[aria-label="Next day"]') as HTMLButtonElement
        ).click();
        expect(navigate).toHaveBeenCalledWith(['/agenda'], { queryParams: { date: '2030-01-16' } });
        params.next(convertToParamMap({ date: '2030-01-16' }));
        fixture.detectChanges();
        await fixture.whenStable();
        expect(getDay).toHaveBeenLastCalledWith('2030-01-16', 0);
    });
});
