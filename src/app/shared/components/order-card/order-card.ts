import { Component, computed, inject, input, output, signal } from '@angular/core';
import { CurrencyPipe, DatePipe, NgClass } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Order, OrderStatus, ReorderPreviewResponse } from '../../models/order.model';
import { PaymentMethod } from '../../models/checkout.model';
import { Food } from '../../models/food.model';
import { OrderService } from '../../../core/services/order.service';
import { CartService } from '../../../core/services/cart.service';

export interface TimelineStep {
  key: string;
  label: string;
  timestamp?: string | null;
  reached: boolean;
  current?: boolean;
  isCancelled?: boolean;
  reason?: string | null;
}

@Component({
  selector: 'app-order-card',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, NgClass, FormsModule],
  templateUrl: './order-card.html',
  styleUrl: './order-card.scss',
})
export class OrderCard {
  private readonly orderService = inject(OrderService);
  private readonly cartService = inject(CartService);
  private readonly router = inject(Router);

  /** Required input signal with order data */
  readonly order = input.required<Order>();

  /** Event emitted when this order is successfully cancelled */
  readonly orderCancelled = output<Order>();

  /** Local signal controlling expanded details panel */
  readonly isExpanded = signal(false);

  /** Reorder state signals */
  readonly isReordering = signal(false);
  readonly reorderFeedback = signal<{
    type: 'success' | 'warning' | 'error';
    message: string;
    unavailableNames?: string[];
  } | null>(null);

  /** Cancellation modal signals */
  readonly showCancelModal = signal(false);
  readonly cancelReason = signal('');
  readonly isCancelling = signal(false);
  readonly cancelError = signal<string | null>(null);

  /** Whether the current order is eligible for customer cancellation (only CONFIRMED) */
  readonly canCancel = computed(() => this.order().status === 'confirmed');

  /** Computed total item count across all line items */
  readonly totalItemCount = computed(() =>
    this.order().items.reduce((acc, item) => acc + item.quantity, 0)
  );

  /** Computed preview text of the first few items */
  readonly itemsPreviewText = computed(() => {
    const items = this.order().items;
    if (!items || items.length === 0) {
      return 'No items';
    }
    return items
      .map((item) => `${item.quantity} × ${item.food.name}`)
      .join(', ');
  });

  /**
   * Computed visual operational timeline steps with reached timestamps.
   * Real server timestamps are displayed for reached statuses; unreached statuses show no fake timestamps.
   */
  readonly timelineSteps = computed<TimelineStep[]>(() => {
    const o = this.order();

    if (o.status === 'cancelled') {
      return [
        {
          key: 'confirmed',
          label: 'Order Confirmed',
          timestamp: o.confirmedAt || o.createdAt,
          reached: true,
          isCancelled: false,
        },
        {
          key: 'cancelled',
          label: 'Cancelled',
          timestamp: o.cancelledAt,
          reached: true,
          isCancelled: true,
          reason: o.cancellationReason || 'Order was cancelled.',
        },
      ];
    }

    return [
      {
        key: 'confirmed',
        label: 'Order Confirmed',
        timestamp: o.confirmedAt || o.createdAt,
        reached: true,
        current: o.status === 'confirmed',
      },
      {
        key: 'preparing',
        label: 'Preparing in Kitchen',
        timestamp: o.preparingAt,
        reached: ['preparing', 'ready', 'out_for_delivery', 'delivered'].includes(o.status),
        current: o.status === 'preparing',
      },
      {
        key: 'ready',
        label: 'Ready for Pickup',
        timestamp: o.readyAt,
        reached: ['ready', 'out_for_delivery', 'delivered'].includes(o.status),
        current: o.status === 'ready',
      },
      {
        key: 'out_for_delivery',
        label: 'Out for Delivery',
        timestamp: o.outForDeliveryAt,
        reached: ['out_for_delivery', 'delivered'].includes(o.status),
        current: o.status === 'out_for_delivery',
      },
      {
        key: 'delivered',
        label: 'Delivered',
        timestamp: o.deliveredAt,
        reached: o.status === 'delivered',
        current: o.status === 'delivered',
      },
    ];
  });

  /** Toggle expanded state */
  toggleDetails(): void {
    this.isExpanded.update((expanded) => !expanded);
  }

  /** Open cancellation modal */
  openCancelModal(): void {
    if (!this.canCancel()) return;
    this.cancelReason.set('');
    this.cancelError.set(null);
    this.showCancelModal.set(true);
  }

  /** Close cancellation modal */
  closeCancelModal(): void {
    if (this.isCancelling()) return;
    this.showCancelModal.set(false);
    this.cancelError.set(null);
  }

  /** Submit cancellation request to backend */
  submitCancellation(): void {
    const reason = this.cancelReason().trim();
    if (reason.length < 3) {
      this.cancelError.set('Please provide a reason with at least 3 characters.');
      return;
    }

    this.isCancelling.set(true);
    this.cancelError.set(null);

    this.orderService.cancelOrder(this.order().id, reason).subscribe({
      next: (cancelledOrder: Order) => {
        this.isCancelling.set(false);
        this.showCancelModal.set(false);
        this.orderCancelled.emit(cancelledOrder);
      },
      error: (err: Error) => {
        this.isCancelling.set(false);
        this.cancelError.set(
          err.message ||
            'This order can no longer be cancelled because preparation has started.'
        );
      },
    });
  }

  /**
   * Reorder items from this historical order against current live menu state and pricing.
   */
  reorder(): void {
    if (this.isReordering()) return;
    this.isReordering.set(true);
    this.reorderFeedback.set(null);

    this.orderService.getReorderPreview(this.order().id).subscribe({
      next: (preview: ReorderPreviewResponse) => {
        this.isReordering.set(false);

        if (!preview.canReorder || !preview.items || preview.items.length === 0) {
          const reasons = (preview.unavailableItems || []).map(
            (u) => `${u.name}: ${u.reason}`
          );
          this.reorderFeedback.set({
            type: 'error',
            message: 'None of the items from this order are currently available for reorder.',
            unavailableNames: reasons,
          });
          return;
        }

        // Add available items with live authoritatively verified current prices
        preview.items.forEach((item) => {
          const food: Food = {
            id: String(item.foodId),
            name: item.name,
            description: '',
            category: item.categoryName || 'Main Course',
            categorySlug: (item.categoryName || 'main-course').toLowerCase().replace(/\s+/g, '-'),
            price: item.currentPrice,
            rating: 4.5,
            image: item.imageUrl || '',
            isVeg: item.veg ?? true,
            isPopular: false,
            isAvailable: true,
          };
          this.cartService.addCartItem(food, item.quantity);
        });

        if (preview.unavailableItems && preview.unavailableItems.length > 0) {
          const reasons = preview.unavailableItems.map(
            (u) => `${u.name} (${u.reason})`
          );
          this.reorderFeedback.set({
            type: 'warning',
            message: `${preview.items.length} item(s) added to cart at current prices. Some items could not be added:`,
            unavailableNames: reasons,
          });
        } else {
          this.reorderFeedback.set({
            type: 'success',
            message: 'All items added to your cart at current prices! Redirecting to cart...',
          });
          setTimeout(() => {
            this.router.navigate(['/cart']);
          }, 1200);
        }
      },
      error: (err: Error) => {
        this.isReordering.set(false);
        this.reorderFeedback.set({
          type: 'error',
          message: err.message || 'Failed to reorder items. Please try again.',
        });
      },
    });
  }

  dismissFeedback(): void {
    this.reorderFeedback.set(null);
  }

  /** Human-readable status label */
  getStatusLabel(status: OrderStatus): string {
    switch (status) {
      case 'confirmed':
        return 'Confirmed';
      case 'preparing':
        return 'Preparing';
      case 'ready':
        return 'Ready for Pickup';
      case 'out_for_delivery':
        return 'Out for Delivery';
      case 'delivered':
        return 'Delivered';
      case 'cancelled':
        return 'Cancelled';
      default:
        return status;
    }
  }

  /** Status CSS modifier class */
  getStatusClass(status: OrderStatus): string {
    switch (status) {
      case 'confirmed':
        return 'status-confirmed';
      case 'preparing':
        return 'status-preparing';
      case 'ready':
        return 'status-ready';
      case 'out_for_delivery':
        return 'status-out-for-delivery';
      case 'delivered':
        return 'status-delivered';
      case 'cancelled':
        return 'status-cancelled';
      default:
        return 'status-default';
    }
  }

  /** Status badge icon */
  getStatusIcon(status: OrderStatus): string {
    switch (status) {
      case 'confirmed':
        return '✓';
      case 'preparing':
        return '🍳';
      case 'ready':
        return '🔔';
      case 'out_for_delivery':
        return '🛵';
      case 'delivered':
        return '📦';
      case 'cancelled':
        return '✕';
      default:
        return '📋';
    }
  }

  /** Human-readable payment method label */
  getPaymentMethodLabel(method: PaymentMethod): string {
    switch (method) {
      case 'cod':
        return 'Cash on Delivery';
      case 'upi':
        return 'UPI Payment';
      case 'card':
        return 'Credit / Debit Card';
      default:
        return method;
    }
  }
}
