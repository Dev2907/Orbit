import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { TaskListPage } from '../app/tasks/task-list/task-list';

describe('TaskListPage', () => {
  it('uses the ten-task default and resets the page when searching', async () => {
    await TestBed.configureTestingModule({
      imports: [TaskListPage],
      providers: [provideRouter([])],
    }).compileComponents();
    const fixture = TestBed.createComponent(TaskListPage);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('.task-row')).toHaveLength(5);
    expect((fixture.nativeElement.querySelector('[aria-label="Next page"]') as HTMLButtonElement).disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('.page-summary').textContent).toContain('1–5 of 5');
    const pageSize = fixture.nativeElement.querySelector('.page-size select') as HTMLSelectElement;
    expect(pageSize.value).toBe('10');
    const search = fixture.nativeElement.querySelector('input[type="search"]') as HTMLInputElement;
    search.value = 'NLP';
    search.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[aria-current="page"]').textContent).toContain('1');
    expect(fixture.nativeElement.querySelectorAll('.task-row')).toHaveLength(1);
  });

  it('filters tasks and toggles completion in the preview', async () => {
    await TestBed.configureTestingModule({
      imports: [TaskListPage],
      providers: [provideRouter([])],
    }).compileComponents();
    const fixture = TestBed.createComponent(TaskListPage);
    fixture.detectChanges();
    const search = fixture.nativeElement.querySelector('input[type="search"]') as HTMLInputElement;
    search.value = 'NLP';
    search.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('.task-row')).toHaveLength(1);
    const checkbox = fixture.nativeElement.querySelector('input[type="checkbox"]') as HTMLInputElement;
    checkbox.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.task-row.completed')).toBeTruthy();
  });
});
