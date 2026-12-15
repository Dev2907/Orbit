import { TestBed } from '@angular/core/testing';
import { App } from '../app/app';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
    }).compileComponents();
  });

  it('should create the app shell with Orbit navigation', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;

    expect(compiled.querySelector('orbit-sidebar')).toBeTruthy();
    expect(compiled.querySelector('h1')?.textContent).toContain('Calendar');
  });
});
