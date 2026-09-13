import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule, DatePipe, CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdminService } from '../../../../core/services/admin.service';
import { Order, OrderStatus } from '../../../../shared/models/order.model';

export type StatusFilter = 'all' | 'today' | OrderStatus;

@Component({
  selector: 'app-admin-orders',
  standalone: true,
  imports: [CommonModule, DatePipe, CurrencyPipe, FormsModule],
  templateUrl: './admin-orders.html',
  styleUrl: './admin-orders.scss',
})
export class AdminOrders implements OnInit {
  private readonly adminService = inject(AdminService);

  readonly selectedFilter = signal<StatusFilter>('all');
  readonly updatingOrderId = signal<string | null>(null);
  readonly actionError = signal<string | null>(null);

  /** Cancellation modal state */
  readonly cancellingOrderId = signal<string | null>(null);
  readonly adminCancelReason = signal('');
  readonly isSubmittingCancel = signal(false);
  readonly adminCancelError = signal<string | null>(null);

  /** Admin note editing state */
  readonly editingNoteOrderId = signal<string | null>(null);
  readonly adminNoteText = signal('');
  readonly isSavingNote = signal(false);
  readonly adminNoteError = signal<string | null>(null);

  readonly orders = this.adminService.adminOrders;
  readonly isLoading = this.adminService.isLoading;
  readonly error = this.adminService.error;

  readonly filterTabs: { label: string; value: StatusFilter }[] = [
    { label: 'All Orders', value: 'all' },
    { label: 'Today', value: 'today' },
    { label: 'Confirmed', value: 'confirmed' },
    { label: 'Preparing', value: 'preparing' },
    { label: 'Ready', value: 'ready' },
    { label: 'Out for Delivery', value: 'out_for_delivery' },
    { label: 'Delivered', value: 'delivered' },
    { label: 'Cancelled', value: 'cancelled' },
  ];

  /**
   * Filtered & operationally prioritized orders.
   * Active kitchen queue (confirmed, preparing, ready, out_for_delivery) prioritizes oldest first (FIFO)
   * so orders are not forgotten. Delivered and Cancelled lists sort newest first.
   */
  readonly filteredOrders = computed(() => {
    const list = this.orders();
    const filter = this.selectedFilter();

    let filtered = list;

    if (filter === 'today') {
      const todayStr = new Date().toDateString();
      filtered = list.filter((order) => new Date(order.createdAt).toDateString() === todayStr);
    } else if (filter !== 'all') {
      filtered = list.filter((order) => order.status === filter);
    }

    // Operational sorting
    return [...filtered].sort((a, b) => {
      const isAActive = ['confirmed', 'preparing', 'ready', 'out_for_delivery'].includes(a.status);
      const isBActive = ['confirmed', 'preparing', 'ready', 'out_for_delivery'].includes(b.status);

      const timeA = new Date(a.createdAt).getTime();
      const timeB = new Date(b.createdAt).getTime();

      if (filter === 'delivered' || filter === 'cancelled') {
        return timeB - timeA; // Newest first for historical inspection
      }

      if (filter === 'all' || filter === 'today') {
        if (isAActive && !isBActive) return -1;
        if (!isAActive && isBActive) return 1;
        if (isAActive && isBActive) return timeA - timeB; // Oldest first for active orders
        return timeB - timeA; // Newest first for completed/cancelled
      }

      // For specific active filter tabs: oldest first (FIFO fulfillment)
      return timeA - timeB;
    });
  });

  ngOnInit(): void {
    this.loadOrders();
  }

  loadOrders(): void {
    this.actionError.set(null);
    const filter = this.selectedFilter();
    const statusParam =
      filter === 'all' || filter === 'today' ? undefined : (filter as OrderStatus);
    this.adminService.getOrders(statusParam).subscribe({
      error: () => {}, // Handled by service error signal
    });
  }

  onSelectFilter(filter: StatusFilter): void {
    this.selectedFilter.set(filter);
    this.loadOrders();
  }

  updateStatus(orderId: string, newStatus: OrderStatus, reason?: string): void {
    this.actionError.set(null);
    this.updatingOrderId.set(orderId);

    const call$ = reason
      ? this.adminService.updateOrderStatus(orderId, newStatus, reason)
      : this.adminService.updateOrderStatus(orderId, newStatus);

    call$.subscribe({
      next: () => {
        this.updatingOrderId.set(null);
      },
      error: (err: Error) => {
        this.updatingOrderId.set(null);
        this.actionError.set(err.message || 'Failed to update status.');
      },
    });
  }

  /** Open Admin cancellation dialog */
  openCancelModal(orderId: string): void {
    this.cancellingOrderId.set(orderId);
    this.adminCancelReason.set('');
    this.adminCancelError.set(null);
  }

  closeCancelModal(): void {
    if (this.isSubmittingCancel()) return;
    this.cancellingOrderId.set(null);
    this.adminCancelError.set(null);
  }

  submitAdminCancel(): void {
    const orderId = this.cancellingOrderId();
    if (!orderId) return;

    const reason = this.adminCancelReason().trim();
    if (reason.length < 3) {
      this.adminCancelError.set('Please provide a reason with at least 3 characters.');
      return;
    }

    this.isSubmittingCancel.set(true);
    this.adminCancelError.set(null);

    this.adminService.updateOrderStatus(orderId, 'cancelled', reason).subscribe({
      next: () => {
        this.isSubmittingCancel.set(false);
        this.cancellingOrderId.set(null);
      },
      error: (err: Error) => {
        this.isSubmittingCancel.set(false);
        this.adminCancelError.set(err.message || 'Failed to cancel order.');
      },
    });
  }

  /** Edit Admin Operational Note */
  openEditNote(order: Order): void {
    this.editingNoteOrderId.set(order.id);
    this.adminNoteText.set(order.adminNote || '');
    this.adminNoteError.set(null);
  }

  closeEditNote(): void {
    if (this.isSavingNote()) return;
    this.editingNoteOrderId.set(null);
    this.adminNoteError.set(null);
  }

  saveAdminNote(orderId: string): void {
    this.isSavingNote.set(true);
    this.adminNoteError.set(null);

    this.adminService.updateAdminNote(orderId, this.adminNoteText()).subscribe({
      next: () => {
        this.isSavingNote.set(false);
        this.editingNoteOrderId.set(null);
      },
      error: (err: Error) => {
        this.isSavingNote.set(false);
        this.adminNoteError.set(err.message || 'Failed to save admin note.');
      },
    });
  }
}
