import { Component, HostListener, input, output, signal } from '@angular/core';

export type SidebarSection = 'Calendar' | 'Agenda' | 'Tasks';

@Component({
  selector: 'orbit-sidebar',
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.css',
})
export class Sidebar {
  readonly activeSection = input.required<SidebarSection>();
  readonly sectionSelected = output<SidebarSection>();
  protected readonly mobileMenuOpen = signal(false);

  protected selectSection(section: SidebarSection): void {
    this.sectionSelected.emit(section);
    this.mobileMenuOpen.set(false);
  }

  protected toggleMobileMenu(): void {
    this.mobileMenuOpen.update((open) => !open);
  }

  protected closeMobileMenu(): void {
    this.mobileMenuOpen.set(false);
  }

  @HostListener('document:keydown.escape')
  protected closeOnEscape(): void {
    this.closeMobileMenu();
  }
}
