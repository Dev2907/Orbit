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

    it('offers archive for tasks and emits the archive request', async () => {
        await TestBed.configureTestingModule({ imports: [ListItemMenu] }).compileComponents();
        const fixture = TestBed.createComponent(ListItemMenu);
        fixture.componentRef.setInput('itemName', 'Read chapter');
        fixture.componentRef.setInput('itemType', 'task');
        const onArchive = vi.fn();
        fixture.componentInstance.archiveRequested.subscribe(onArchive);
        fixture.detectChanges();
        (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
        fixture.detectChanges();
        const archive = fixture.nativeElement.querySelector('.archive') as HTMLButtonElement;
        expect(archive.textContent?.trim()).toBe('Archive this task');
        archive.click();
        fixture.detectChanges();
        expect(onArchive).toHaveBeenCalledOnce();
        expect(fixture.nativeElement.querySelector('.archive')).toBeNull();
    });

    it('offers restore for an archived task', async () => {
        await TestBed.configureTestingModule({ imports: [ListItemMenu] }).compileComponents();
        const fixture = TestBed.createComponent(ListItemMenu);
        fixture.componentRef.setInput('itemName', 'Old task');
        fixture.componentRef.setInput('itemType', 'task');
        fixture.componentRef.setInput('archived', true);
        const onRestore = vi.fn();
        fixture.componentInstance.restoreRequested.subscribe(onRestore);
        fixture.detectChanges();
        (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
        fixture.detectChanges();
        const restore = fixture.nativeElement.querySelector('.archive') as HTMLButtonElement;
        expect(restore.textContent?.trim()).toBe('Restore this task');
        restore.click();
        expect(onRestore).toHaveBeenCalledOnce();
    });
});
