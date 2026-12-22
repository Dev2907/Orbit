import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { TaskApiService, TaskListResponse } from '../app/tasks/task-api.service';
import { TaskListPage } from '../app/tasks/task-list/task-list';

describe('TaskListPage', () => {
  it('requests one server page and refreshes after a completion change', async () => {
    const response: TaskListResponse = {
      tasks: [{ id: 'task-1', name: 'Read chapter', eventName: 'Study session', deadline: null, priority: 2, status: 'OPEN', tags: ['Study'], archived: false }],
      total: 12, allCount: 12, openCount: 11, completedCount: 1, page: 0, size: 10,
    };
    const listTasks = vi.fn(() => of(response));
    const setCompletion = vi.fn(() => of(undefined));
    const archiveTask = vi.fn(() => of(undefined));
    await TestBed.configureTestingModule({
      imports: [TaskListPage],
      providers: [provideRouter([]), { provide: TaskApiService, useValue: { listTasks, setCompletion, archiveTask } }],
    }).compileComponents();
    const fixture = TestBed.createComponent(TaskListPage);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(listTasks).toHaveBeenCalledWith('', 'all', 0, 10, 'created', '', '');
    expect(fixture.nativeElement.querySelectorAll('.task-row')).toHaveLength(1);
    (fixture.nativeElement.querySelector('[aria-label="Next page"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    await fixture.whenStable();
    expect(listTasks).toHaveBeenCalledWith('', 'all', 1, 10, 'created', '', '');
    const checkbox = fixture.nativeElement.querySelector('input[type="checkbox"]') as HTMLInputElement;
    checkbox.click();
    expect(setCompletion).toHaveBeenCalledWith('task-1', true);
    (fixture.nativeElement.querySelector('orbit-list-item-menu .more') as HTMLButtonElement).click();
    fixture.detectChanges();
    (fixture.nativeElement.querySelector('.archive') as HTMLButtonElement).click();
    expect(archiveTask).toHaveBeenCalledWith('task-1');
  });
});
