import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { TaskFormPage } from '../app/tasks/task-form/task-form';
import { TaskApiService } from '../app/tasks/task-api.service';
import { TaskResponse } from '../app/tasks/task-create-request';
import { EventApiService } from '../app/events/event-api.service';
import { CalendarApiService } from '../app/calendar/calendar-api.service';
import { of, throwError } from 'rxjs';

describe('TaskFormPage', () => {
    const savedTask: TaskResponse = {
        id: 'task-1',
        calendarId: 'calendar-1',
        eventId: null,
        name: 'Read chapter',
        description: '',
        deadline: '2026-12-20T10:00:00Z',
        remindBeforeMinutes: 30,
        priority: 2,
        status: 'ACTIVE',
        tags: ['study', 'exam'],
        links: [],
        createdAt: '2026-12-19T10:00:00Z',
        updatedAt: '2026-12-19T10:00:00Z',
    };
    let createTask: ReturnType<typeof vi.fn>;
    let searchSelectableEvents: ReturnType<typeof vi.fn>;
    let getDayPreview: ReturnType<typeof vi.fn>;
    let getTask: ReturnType<typeof vi.fn>;

    beforeEach(async () => {
        createTask = vi.fn(() => of(savedTask));
        getTask = vi.fn((id: string) => of({ ...savedTask, id, name: `Task ${id}` }));
        searchSelectableEvents = vi.fn(() => of([]));
        getDayPreview = vi.fn((date: string) =>
            of({
                date,
                total: 1,
                items: [{ id: 'event-1', name: 'Viva', type: 'event', time: '10:00' }],
            }),
        );
        await TestBed.configureTestingModule({
            imports: [TaskFormPage],
            providers: [
                provideRouter([]),
                { provide: EventApiService, useValue: { searchSelectableEvents } },
                { provide: CalendarApiService, useValue: { getDayPreview } },
                {
                    provide: TaskApiService,
                    useValue: {
                        getTags: () => of(['Exam', 'Study', 'Project']),
                        createTask,
                        getTask,
                    },
                },
            ],
        }).compileComponents();
    });

    it('opens a different task from the schedule when the form route is reused', async () => {
        getDayPreview.mockReturnValue(
            of({
                date: '2030-01-15',
                total: 1,
                items: [{ id: 'task-2', name: 'Other task', type: 'task', time: '10:00' }],
            }),
        );
        TestBed.inject(Router).resetConfig([{ path: 'tasks/:taskId', component: TaskFormPage }]);
        const harness = await RouterTestingHarness.create();
        await harness.navigateByUrl('/tasks/task-1', TaskFormPage);
        await harness.fixture.whenStable();
        harness.detectChanges();
        const link = harness.routeNativeElement?.querySelector(
            '.schedule-item',
        ) as HTMLAnchorElement;
        expect(link.getAttribute('href')).toBe('/tasks/task-2');
        link.click();
        await harness.fixture.whenStable();
        harness.detectChanges();
        expect(TestBed.inject(Router).url).toBe('/tasks/task-2');
        expect(getTask).toHaveBeenLastCalledWith('task-2');
        expect(
            (harness.routeNativeElement?.querySelector('#task-name') as HTMLInputElement).value,
        ).toBe('Task task-2');
    });

    it('previews the selected deadline day without reloading when only the time changes', async () => {
        const fixture = TestBed.createComponent(TaskFormPage);
        fixture.detectChanges();
        await fixture.whenStable();
        expect(getDayPreview).not.toHaveBeenCalled();
        const date = fixture.nativeElement.querySelector('#task-deadline') as HTMLInputElement;
        date.value = '2030-01-15';
        date.dispatchEvent(new Event('input'));
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        expect(getDayPreview).toHaveBeenCalledWith('2030-01-15', null);
        expect(fixture.nativeElement.querySelector('.schedule-item')?.textContent).toContain(
            'Viva',
        );
        const time = fixture.nativeElement.querySelector('#task-deadline-time') as HTMLInputElement;
        time.value = '14:30';
        time.dispatchEvent(new Event('input'));
        fixture.detectChanges();
        await fixture.whenStable();
        expect(getDayPreview).toHaveBeenCalledTimes(1);
        expect(fixture.nativeElement.querySelector('.schedule-deadline')?.textContent).toContain(
            '14:30',
        );
    });

    it('requires a task name before sending a request', () => {
        const fixture = TestBed.createComponent(TaskFormPage);
        fixture.detectChanges();

        const name = fixture.nativeElement.querySelector('#task-name') as HTMLInputElement;
        name.dispatchEvent(new Event('blur'));
        fixture.detectChanges();

        expect(createTask).not.toHaveBeenCalled();
        expect(fixture.nativeElement.textContent).toContain('Enter a task name.');
    });

    it('allows no more than three link entries', () => {
        const fixture = TestBed.createComponent(TaskFormPage);
        fixture.detectChanges();

        const addLinkButton = () =>
            fixture.nativeElement.querySelector('.add-link') as HTMLButtonElement | null;
        addLinkButton()?.click();
        fixture.detectChanges();
        addLinkButton()?.click();
        fixture.detectChanges();
        addLinkButton()?.click();
        fixture.detectChanges();

        expect(fixture.nativeElement.querySelectorAll('.link-row')).toHaveLength(3);
        expect(addLinkButton()).toBeNull();
    });

    it('shows the time remaining after a deadline is selected', () => {
        const fixture = TestBed.createComponent(TaskFormPage);
        fixture.detectChanges();
        const deadline = fixture.nativeElement.querySelector('#task-deadline') as HTMLInputElement;
        const twoDaysFromNow = new Date(Date.now() + 2 * 24 * 60 * 60 * 1000 + 2 * 60 * 60 * 1000);
        twoDaysFromNow.setSeconds(0, 0);
        deadline.value = [
            twoDaysFromNow.getFullYear(),
            String(twoDaysFromNow.getMonth() + 1).padStart(2, '0'),
            String(twoDaysFromNow.getDate()).padStart(2, '0'),
        ].join('-');
        deadline.dispatchEvent(new Event('input'));
        const time = fixture.nativeElement.querySelector('#task-deadline-time') as HTMLInputElement;
        time.value = `${String(twoDaysFromNow.getHours()).padStart(2, '0')}:${String(twoDaysFromNow.getMinutes()).padStart(2, '0')}`;
        time.dispatchEvent(new Event('input'));
        fixture.detectChanges();

        expect(fixture.nativeElement.textContent).toContain('Time till deadline');
        expect(fixture.nativeElement.textContent).toContain('2d');
    });

    it('shows matching saved tags and adds a selected suggestion', () => {
        const fixture = TestBed.createComponent(TaskFormPage);
        fixture.detectChanges();
        const tagInput = fixture.nativeElement.querySelector('#tag-entry') as HTMLInputElement;
        tagInput.value = 'stu';
        tagInput.dispatchEvent(new Event('input'));
        fixture.detectChanges();

        expect(fixture.nativeElement.querySelectorAll('[role="option"]')).toHaveLength(1);
        expect(fixture.nativeElement.querySelector('[role="option"]').textContent).toContain(
            'Study',
        );
        (fixture.nativeElement.querySelector('[role="option"]') as HTMLButtonElement).click();
        fixture.detectChanges();

        expect(fixture.nativeElement.querySelector('.tag-chip').textContent).toContain('Study');
        expect(fixture.nativeElement.querySelectorAll('[role="option"]')).toHaveLength(0);
    });

    it('saves a date without a time at the end of the local day', () => {
        const fixture = TestBed.createComponent(TaskFormPage);
        fixture.detectChanges();
        const name = fixture.nativeElement.querySelector('#task-name') as HTMLInputElement;
        name.value = 'Submit assignment';
        name.dispatchEvent(new Event('input'));
        const date = fixture.nativeElement.querySelector('#task-deadline') as HTMLInputElement;
        date.value = '2030-01-15';
        date.dispatchEvent(new Event('input'));
        fixture.detectChanges();
        expect(
            (fixture.nativeElement.querySelector('#task-deadline-time') as HTMLInputElement).value,
        ).toBe('');
        (fixture.nativeElement.querySelector('button[type="submit"]') as HTMLButtonElement).click();
        expect(createTask).toHaveBeenCalledWith(
            expect.objectContaining({
                deadline: new Date('2030-01-15T23:59:59.999').toISOString(),
            }),
        );
    });

    it('searches after one character and sends the selected event id with the task', async () => {
        vi.useFakeTimers();
        try {
            searchSelectableEvents.mockReturnValue(
                of([
                    {
                        id: 'event-1',
                        name: 'Viva exam',
                        startsAt: '2026-12-23T09:00:00Z',
                        endsAt: '2026-12-23T10:00:00Z',
                    },
                ]),
            );
            const fixture = TestBed.createComponent(TaskFormPage);
            fixture.detectChanges();

            const eventInput = fixture.nativeElement.querySelector(
                '#task-event',
            ) as HTMLInputElement;
            eventInput.value = 'V';
            eventInput.dispatchEvent(new Event('input'));
            fixture.detectChanges();

            await vi.advanceTimersByTimeAsync(250);
            fixture.detectChanges();

            expect(searchSelectableEvents).toHaveBeenCalledWith('V');
            const suggestion = fixture.nativeElement.querySelector(
                '.event-suggestion',
            ) as HTMLButtonElement;
            expect(suggestion.textContent).toContain('Viva exam');
            suggestion.click();
            fixture.detectChanges();

            const taskName = fixture.nativeElement.querySelector('#task-name') as HTMLInputElement;
            taskName.value = 'Prepare viva questions';
            taskName.dispatchEvent(new Event('input'));
            fixture.detectChanges();
            (
                fixture.nativeElement.querySelector('button[type="submit"]') as HTMLButtonElement
            ).click();

            expect(createTask).toHaveBeenCalledWith(
                expect.objectContaining({ eventId: 'event-1' }),
            );
        } finally {
            vi.useRealTimers();
        }
    });

    it('sends a normalized task request to the API and displays the created task', () => {
        const fixture = TestBed.createComponent(TaskFormPage);
        fixture.detectChanges();
        const setValue = (selector: string, value: string) => {
            const input = fixture.nativeElement.querySelector(selector) as HTMLInputElement;
            input.value = value;
            input.dispatchEvent(new Event('input'));
        };

        setValue('#task-name', '  Read chapter  ');
        setValue('#task-deadline', '2026-12-20');
        setValue('#task-deadline-time', '15:30');
        setValue('#tag-entry', ' study, exam, study ');
        fixture.nativeElement
            .querySelector('#tag-entry')
            .dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
        setValue('#link-label-0', 'Obsidian note');
        setValue('#link-url-0', 'https://github.com/example/notes');
        fixture.detectChanges();
        (fixture.nativeElement.querySelector('button[type="submit"]') as HTMLButtonElement).click();
        fixture.detectChanges();

        expect(createTask).toHaveBeenCalledWith({
            name: 'Read chapter',
            description: '',
            eventId: null,
            deadline: new Date('2026-12-20T15:30').toISOString(),
            remindBeforeMinutes: 30,
            priority: 2,
            completed: false,
            tags: ['study', 'exam'],
            links: [{ label: 'Obsidian note', url: 'https://github.com/example/notes' }],
        });
        expect(fixture.nativeElement.textContent).toContain('Saved to cloud');
        expect(fixture.nativeElement.textContent).toContain('Save changes');
    });

    it('sends a task as completed when the checkbox is selected', () => {
        const fixture = TestBed.createComponent(TaskFormPage);
        fixture.detectChanges();
        const setValue = (selector: string, value: string) => {
            const input = fixture.nativeElement.querySelector(selector) as HTMLInputElement;
            input.value = value;
            input.dispatchEvent(new Event('input'));
        };

        setValue('#task-name', 'Read chapter');
        setValue('#task-deadline', '2026-12-20');
        (fixture.nativeElement.querySelector('#task-completed') as HTMLInputElement).click();
        fixture.detectChanges();
        (fixture.nativeElement.querySelector('button[type="submit"]') as HTMLButtonElement).click();

        expect(createTask).toHaveBeenCalledWith(expect.objectContaining({ completed: true }));
    });

    it('shows a connection error and leaves the form available to retry', () => {
        createTask.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 0 })));
        const fixture = TestBed.createComponent(TaskFormPage);
        fixture.detectChanges();
        const setValue = (selector: string, value: string) => {
            const input = fixture.nativeElement.querySelector(selector) as HTMLInputElement;
            input.value = value;
            input.dispatchEvent(new Event('input'));
        };

        setValue('#task-name', 'Read chapter');
        setValue('#task-deadline', '2026-12-20');
        fixture.detectChanges();
        (fixture.nativeElement.querySelector('button[type="submit"]') as HTMLButtonElement).click();
        fixture.detectChanges();

        expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain(
            'Could not reach the server',
        );
        expect(
            (fixture.nativeElement.querySelector('#task-name') as HTMLInputElement).disabled,
        ).toBe(false);
    });
});
