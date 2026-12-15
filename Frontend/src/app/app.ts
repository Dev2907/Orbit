import { Component, signal } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Sidebar, SidebarSection } from './layout/sidebar/sidebar';
import { TopBar } from './layout/top-bar/top-bar';

@Component({
  imports: [RouterOutlet, Sidebar, TopBar],
  selector: 'orbit-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  protected readonly activeSection = signal<SidebarSection>('Calendar');
}
