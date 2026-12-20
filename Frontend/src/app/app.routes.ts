import { Routes } from '@angular/router';
import { authChildGuard, authGuard } from './auth/auth.guard';
import { WorkspaceShell } from './layout/workspace-shell/workspace-shell';

export const routes: Routes = [
    {
        path: 'signin',
        loadComponent: () => import('./auth/signin/signin-page').then((m) => m.SigninPage),
    },
    {
        path: 'signup',
        loadComponent: () => import('./auth/signup/signup-page').then((m) => m.SignupPage),
    },
    {
        path: '',
        component: WorkspaceShell,
        canActivate: [authGuard],
        canActivateChild: [authChildGuard],
        children: [
            { path: '', pathMatch: 'full', redirectTo: 'calendar' },
            {
                path: 'calendar',
                loadComponent: () => import('./calendar/calendar-page').then((m) => m.CalendarPage),
            },
            {
                path: 'agenda',
                loadComponent: () => import('./agenda/agenda-page').then((m) => m.AgendaPage),
            },
            {
                path: 'tasks/new',
                loadComponent: () =>
                    import('./tasks/create-task/create-task').then((m) => m.CreateTaskPage),
            },
            {
                path: 'events/new',
                loadComponent: () =>
                    import('./events/create-event/create-event').then((m) => m.CreateEventPage),
            },
            { path: '**', redirectTo: 'calendar' },
        ],
    },
];
