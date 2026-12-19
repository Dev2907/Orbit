import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CreateTaskPage } from '../app/tasks/create-task/create-task';
import { TaskApiService } from '../app/tasks/task-api.service';
import { TaskRequestStore } from '../app/tasks/task-request-store';
import { of } from 'rxjs';

describe('CreateTaskPage', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CreateTaskPage],
      providers: [
        provideRouter([]),
        { provide: TaskApiService, useValue: { getTags: () => of(['Exam', 'Study', 'Project']) } },
      ],
    }).compileComponents();
  });

  it('requires a name and deadline before sending a request', () => {
    const fixture = TestBed.createComponent(CreateTaskPage);
    fixture.detectChanges();

    (fixture.nativeElement.querySelector('button[type="submit"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(TestBed.inject(TaskRequestStore).requests()).toHaveLength(0);
    expect(fixture.nativeElement.textContent).toContain('Enter a task name.');
    expect(fixture.nativeElement.textContent).toContain('Choose a deadline.');
  });

  it('allows no more than three link entries', () => {
    const fixture = TestBed.createComponent(CreateTaskPage);
    fixture.detectChanges();

    const addLinkButton = () => fixture.nativeElement.querySelector('.add-link') as HTMLButtonElement | null;
    addLinkButton()?.click();
    fixture.detectChanges();
    addLinkButton()?.click();
    fixture.detectChanges();
    addLinkButton()?.click();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelectorAll('.link-row')).toHaveLength(3);
    expect(addLinkButton()).toBeNull();
  });

  it('shows matching saved tags and adds a selected suggestion', () => {
    const fixture = TestBed.createComponent(CreateTaskPage);
    fixture.detectChanges();
    const tagInput = fixture.nativeElement.querySelector('#tag-entry') as HTMLInputElement;
    tagInput.value = 'stu';
    tagInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelectorAll('[role="option"]')).toHaveLength(1);
    expect(fixture.nativeElement.querySelector('[role="option"]').textContent).toContain('Study');
    (fixture.nativeElement.querySelector('[role="option"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.tag-chip').textContent).toContain('Study');
    expect(fixture.nativeElement.querySelectorAll('[role="option"]')).toHaveLength(0);
  });

  it('sends a normalized task request to the frontend receiver on save', () => {
    const fixture = TestBed.createComponent(CreateTaskPage);
    fixture.detectChanges();
    const setValue = (selector: string, value: string) => {
      const input = fixture.nativeElement.querySelector(selector) as HTMLInputElement;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };

    setValue('#task-name', '  Read chapter  ');
    setValue('#task-deadline', '2026-12-20T15:30');
    setValue('#tag-entry', ' study, exam, study ');
    fixture.nativeElement.querySelector('#tag-entry').dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
    setValue('#link-label-0', 'Obsidian note');
    setValue('#link-url-0', 'https://github.com/example/notes');
    fixture.detectChanges();
    (fixture.nativeElement.querySelector('button[type="submit"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(TestBed.inject(TaskRequestStore).requests()).toEqual([
      {
        name: 'Read chapter',
        description: '',
        deadline: new Date('2026-12-20T15:30').toISOString(),
        remindBeforeMinutes: 30,
        priority: 2,
        tags: ['study', 'exam'],
        links: [{ label: 'Obsidian note', url: 'https://github.com/example/notes' }],
      },
    ]);
    expect(fixture.nativeElement.textContent).toContain('Task request received');
  });
});
