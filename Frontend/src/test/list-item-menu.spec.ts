import { TestBed } from '@angular/core/testing';
import { ListItemMenu } from '../app/shared/list-item-menu/list-item-menu';

describe('ListItemMenu', () => {
  it('opens the menu and emits a delete request only when selected', async () => {
    await TestBed.configureTestingModule({ imports: [ListItemMenu] }).compileComponents();
    const fixture = TestBed.createComponent(ListItemMenu);
    fixture.componentRef.setInput('itemName', 'Read chapter');
    fixture.componentRef.setInput('itemType', 'task');
    const onDelete = vi.fn();
    fixture.componentInstance.deleteRequested.subscribe(onDelete);
    fixture.detectChanges();
    const trigger = fixture.nativeElement.querySelector('button') as HTMLButtonElement;
    trigger.click();
    fixture.detectChanges();
    expect(trigger.getAttribute('aria-expanded')).toBe('true');
    expect(onDelete).not.toHaveBeenCalled();
    const action = fixture.nativeElement.querySelector('.delete') as HTMLButtonElement;
    expect(action.textContent?.trim()).toBe('Delete this task');
    action.click();
    fixture.detectChanges();
    expect(onDelete).toHaveBeenCalledOnce();
    expect(trigger.getAttribute('aria-expanded')).toBe('false');
  });

  it('closes when clicking outside the menu', async () => {
    await TestBed.configureTestingModule({ imports: [ListItemMenu] }).compileComponents();
    const fixture = TestBed.createComponent(ListItemMenu);
    fixture.componentRef.setInput('itemName', 'Exam');
    fixture.componentRef.setInput('itemType', 'event');
    fixture.detectChanges();
    (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
    document.body.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.delete')).toBeNull();
  });
});
