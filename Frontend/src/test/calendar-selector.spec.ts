import { TestBed } from '@angular/core/testing';
import { CalendarSelectorComponent } from '../app/shared/calendar-selector/calendar-selector';

describe('CalendarSelectorComponent', () => {
    it('marks today in the current month, including when selected', async () => {
        await TestBed.configureTestingModule({
            imports: [CalendarSelectorComponent],
        }).compileComponents();
        const fixture = TestBed.createComponent(CalendarSelectorComponent);
        fixture.detectChanges();
        (fixture.nativeElement.querySelector('.date-range-trigger') as HTMLButtonElement).click();
        fixture.detectChanges();
        const today = new Date();
        const key = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
        const current = fixture.nativeElement.querySelector(
            '[aria-current="date"]',
        ) as HTMLButtonElement;
        expect(current.getAttribute('aria-label')).toBe(key);
        expect(current.classList.contains('today')).toBe(true);
        current.click();
        fixture.componentRef.setInput('startDate', key);
        fixture.componentRef.setInput('endDate', key);
        fixture.detectChanges();
        expect(current.classList.contains('range-edge')).toBe(true);
        expect(current.classList.contains('today')).toBe(true);
        (
            fixture.nativeElement.querySelector('[aria-label="Next month"]') as HTMLButtonElement
        ).click();
        fixture.detectChanges();
        expect(fixture.nativeElement.querySelector('[aria-current="date"]')).toBeNull();
        (
            fixture.nativeElement.querySelector(
                '[aria-label="Previous month"]',
            ) as HTMLButtonElement
        ).click();
        fixture.detectChanges();
        expect(fixture.nativeElement.querySelector('[aria-current="date"]')).not.toBeNull();
    });
});
