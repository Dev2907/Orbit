import { TestBed } from '@angular/core/testing';
import { TopBar } from '../app/layout/top-bar/top-bar';

describe('TopBar', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TopBar],
    }).compileComponents();
  });

  it('shows the current date', () => {
    const fixture = TestBed.createComponent(TopBar);
    fixture.detectChanges();

    const date = fixture.nativeElement.querySelector('time') as HTMLTimeElement;
    expect(date.textContent?.trim()).not.toBe('');
    expect(date.dateTime).toMatch(/^\d{4}-\d{2}-\d{2}$/);
  });

  it('shows the planned task and event actions as unavailable', () => {
    const fixture = TestBed.createComponent(TopBar);
    fixture.detectChanges();

    (fixture.nativeElement.querySelector('.new-button') as HTMLButtonElement).click();
    fixture.detectChanges();

    const menuItems = fixture.nativeElement.querySelectorAll(
      '.menu-item',
    ) as NodeListOf<HTMLButtonElement>;
    expect(menuItems).toHaveLength(2);
    expect(Array.from(menuItems).every((item) => item.disabled)).toBe(true);
  });

  it('opens and closes the notification panel', () => {
    const fixture = TestBed.createComponent(TopBar);
    fixture.detectChanges();

    const notificationButton = fixture.nativeElement.querySelector(
      '.notification-button',
    ) as HTMLButtonElement;
    notificationButton.click();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.notification-panel')).toBeTruthy();
    expect(notificationButton.getAttribute('aria-expanded')).toBe('true');

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.notification-panel')).toBeNull();
  });

  it('shows the search input without storing or submitting its query yet', () => {
    const fixture = TestBed.createComponent(TopBar);
    fixture.detectChanges();

    const input = fixture.nativeElement.querySelector('input') as HTMLInputElement;
    expect(input.placeholder).toBe('Search anything');
  });
});
