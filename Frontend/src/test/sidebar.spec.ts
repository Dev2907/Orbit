import { TestBed } from '@angular/core/testing';
import { Sidebar } from '../app/layout/sidebar/sidebar';

describe('Sidebar', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Sidebar],
    }).compileComponents();
  });

  it('selects the clicked section', async () => {
    const fixture = TestBed.createComponent(Sidebar);
    fixture.componentRef.setInput('activeSection', 'Calendar');
    fixture.componentInstance.sectionSelected.subscribe((section) =>
      fixture.componentRef.setInput('activeSection', section),
    );
    fixture.detectChanges();

    const activeButton = fixture.nativeElement.querySelector(
      'button[aria-current="page"]',
    ) as HTMLButtonElement;
    expect(activeButton.textContent).toContain('Calendar');

    const navButtons = fixture.nativeElement.querySelectorAll(
      'nav button',
    ) as NodeListOf<HTMLButtonElement>;
    const agendaButton = Array.from(navButtons).find((button: HTMLButtonElement) =>
      button.textContent?.includes('Agenda'),
    ) as HTMLButtonElement;
    agendaButton.click();
    fixture.detectChanges();

    expect(agendaButton.getAttribute('aria-current')).toBe('page');
    expect(fixture.nativeElement.querySelector('.sidebar-open')).toBeNull();
  });

  it('opens and closes the mobile navigation drawer', () => {
    const fixture = TestBed.createComponent(Sidebar);
    fixture.componentRef.setInput('activeSection', 'Calendar');
    fixture.detectChanges();

    const menuButton = fixture.nativeElement.querySelector(
      '.menu-toggle',
    ) as HTMLButtonElement;
    menuButton.click();
    fixture.detectChanges();

    expect(menuButton.getAttribute('aria-expanded')).toBe('true');
    expect(fixture.nativeElement.querySelector('.sidebar-open')).toBeTruthy();

    const backdrop = fixture.nativeElement.querySelector(
      '.backdrop',
    ) as HTMLButtonElement;
    backdrop.click();
    fixture.detectChanges();

    expect(menuButton.getAttribute('aria-expanded')).toBe('false');
    expect(fixture.nativeElement.querySelector('.sidebar-open')).toBeNull();
  });
});
