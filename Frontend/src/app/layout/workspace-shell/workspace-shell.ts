import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Sidebar } from '../sidebar/sidebar';
import { TopBar } from '../top-bar/top-bar';

@Component({
    imports: [RouterOutlet, Sidebar, TopBar],
    selector: 'orbit-workspace-shell',
    styleUrl: './workspace-shell.css',
    templateUrl: './workspace-shell.html',
})
export class WorkspaceShell {}
