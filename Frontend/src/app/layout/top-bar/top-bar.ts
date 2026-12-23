import { Component, ElementRef, HostListener, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

type OpenPopover = 'new' | 'notifications' | null;

@Component({
    imports: [RouterLink],
    selector: 'orbit-top-bar',
    templateUrl: './top-bar.html',
    styleUrl: './top-bar.css',
})
export class TopBar {
    private readonly host = inject(ElementRef<HTMLElement>);

    protected readonly openPopover = signal<OpenPopover>(null);

    private readonly today = new Date();
    protected readonly fullDate = new Intl.DateTimeFormat(undefined, {
        weekday: 'long',
        month: 'long',
        day: 'numeric',
        year: 'numeric',
    }).format(this.today);
    protected readonly compactDate = new Intl.DateTimeFormat(undefined, {
        weekday: 'short',
        month: 'short',
        day: 'numeric',
    }).format(this.today);
    protected readonly shortDate = new Intl.DateTimeFormat(undefined, {
        month: 'short',
        day: 'numeric',
    }).format(this.today);
    protected readonly isoDate = [
        this.today.getFullYear(),
        String(this.today.getMonth() + 1).padStart(2, '0'),
        String(this.today.getDate()).padStart(2, '0'),
    ].join('-');

    protected togglePopover(popover: Exclude<OpenPopover, null>): void {
        this.openPopover.update((current) => (current === popover ? null : popover));
    }

    protected closePopover(): void {
        this.openPopover.set(null);
    }

    @HostListener('document:click', ['$event'])
    protected closeWhenClickingOutside(event: MouseEvent): void {
        if (!this.host.nativeElement.contains(event.target as Node)) {
            this.openPopover.set(null);
        }
    }

    @HostListener('document:keydown.escape')
    protected closeOnEscape(): void {
        this.closePopover();
    }
}
