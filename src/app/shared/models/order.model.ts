import { CartItem } from './cart-item.model';
import { CustomerDetails, OrderDeliveryDetails, PaymentMethod } from './checkout.model';

export type OrderStatus =
  | 'confirmed'
  | 'preparing'
  | 'ready'
  | 'out_for_delivery'
  | 'delivered'
  | 'cancelled';

export interface OrderStatusHistoryItem {
  id: number;
  orderId: number;
  fromStatus: OrderStatus | null;
  toStatus: OrderStatus;
  changedByRole: 'CUSTOMER' | 'ADMIN' | 'SYSTEM' | string;
  note?: string | null;
  createdAt: string;
}

export interface Order {
  id: string;
  orderNumber?: string;
  items: CartItem[];
  customer: CustomerDetails;
  delivery?: OrderDeliveryDetails | null;
  paymentMethod: PaymentMethod;
  subtotal: number;
  deliveryFee: number;
  total: number;
  status: OrderStatus;
  createdAt: string;
  estimatedDeliveryMinutes?: number;

  // Phase 3 Operational & Lifecycle Extensions
  version?: number;
  confirmedAt?: string | null;
  preparingAt?: string | null;
  readyAt?: string | null;
  outForDeliveryAt?: string | null;
  deliveredAt?: string | null;
  cancelledAt?: string | null;
  cancellationReason?: string | null;
  cancelledByRole?: string | null;
  adminNote?: string | null;
  statusHistory?: OrderStatusHistoryItem[];
}
