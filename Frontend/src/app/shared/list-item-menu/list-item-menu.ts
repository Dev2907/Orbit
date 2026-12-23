import { Component, ElementRef, HostListener, inject, input, output, signal } from '@angular/core';

@Component({
    selector: 'orbit-list-item-menu',
    template: `
        <button
            type="button"
            class="more"
            [attr.aria-label]="'Options for ' + itemName()"
            aria-haspopup="true"
            [attr.aria-expanded]="open()"
            (click)="open.set(!open())"
        >
            <svg viewBox="0 0 24 24" aria-hidden="true">
                <circle cx="12" cy="6" r="1.7" />
                <circle cx="12" cy="12" r="1.7" />
                <circle cx="12" cy="18" r="1.7" />
            </svg>
        </button>
        @if (open()) {
            <div class="popup" [style.top.px]="popupTop()" [style.left.px]="popupLeft()">
                @if (archived()) {
                    <button type="button" class="archive" (click)="requestRestore()">
                        Restore this {{ itemType() }}
                    </button>
                } @else {
                    <button type="button" class="archive" (click)="requestArchive()">
                        Archive this {{ itemType() }}
                    </button>
                }
                <button type="button" class="delete" (click)="requestDelete()">
                    Delete this {{ itemType() }}
                </button>
            </div>
        }
    `,
    styles: `
        :host {
            display: block;
            width: 34px;
        }
        button {
            font: inherit;
            cursor: pointer;
        }
        .more {
            display: grid;
            place-items: center;
            width: 34px;
            height: 34px;
            padding: 0;
            border: 1px solid #28364a;
            border-radius: 7px;
            background: #171f2e;
            color: #bdc9d8;
        }
        .more svg {
            width: 24px;
            height: 24px;
            fill: currentColor;
        }
        .more:hover,
        .more[aria-expanded='true'] {
            border-color: #63adf5;
            color: #e8f0fa;
        }
        .popup {
            position: fixed;
            z-index: 50;
            padding: 5px;
            border: 1px solid #28364a;
            border-radius: 9px;
            background: #171f2e;
            box-shadow: 0 8px 24px #0006;
        }
        .archive,
        .delete {
            display: block;
            width: 156px;
            min-height: 36px;
            padding: 0 10px;
            border: 0;
            border-radius: 5px;
            background: transparent;
            text-align: left;
            font-size: 13px;
        }
        .archive {
            color: #bdc9d8;
        }
        .archive:hover {
            background: #21354d;
        }
        .delete {
            color: #f28d9d;
        }
        .delete:hover {
            background: #271b26;
        }
        button:focus-visible {
            outline: 2px solid #63adf5;
            outline-offset: 2px;
        }
    `,
})
export class ListItemMenu {
    readonly itemName = input.required<string>();
    readonly itemType = input.required<'task' | 'event'>();
    readonly archived = input(false);
    readonly deleteRequested = output<void>();
    readonly archiveRequested = output<void>();
    readonly restoreRequested = output<void>();
    protected readonly open = signal(false);
    protected readonly popupTop = signal(0);
    protected readonly popupLeft = signal(0);
    private readonly host = inject(ElementRef<HTMLElement>);

    @HostListener('click')
    protected positionMenu(): void {
        const rect = this.host.nativeElement.getBoundingClientRect();
        this.popupLeft.set(Math.max(8, rect.right - 168));
        const height = 84;
        this.popupTop.set(
            rect.bottom + height + 4 > window.innerHeight
                ? Math.max(8, rect.top - height - 4)
                : rect.bottom + 4,
        );
    }

    @HostListener('document:click', ['$event'])
    protected closeOutside(event: MouseEvent): void {
        if (!this.host.nativeElement.contains(event.target as Node)) this.open.set(false);
    }

    @HostListener('document:keydown.escape')
    protected close(): void {
        this.open.set(false);
    }

    protected requestDelete(): void {
        this.open.set(false);
        this.deleteRequested.emit();
    }
    protected requestArchive(): void {
        this.open.set(false);
        this.archiveRequested.emit();
    }
    protected requestRestore(): void {
        this.open.set(false);
        this.restoreRequested.emit();
    }
}
