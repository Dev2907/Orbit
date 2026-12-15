import { Component, signal } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Sidebar, SidebarSection } from './layout/sidebar/sidebar';

@Component({
  imports: [RouterOutlet, Sidebar],
  selector: 'orbit-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  protected readonly activeSection = signal<SidebarSection>('Calendar');
}
