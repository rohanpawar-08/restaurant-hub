import { CartItem } from './cart-item.model';
import { CustomerDetails, OrderDeliveryDetails, PaymentMethod } from './checkout.model';

export type OrderStatus =
  | 'confirmed'
  | 'preparing'
  | 'ready'
  | 'out_for_delivery'
  | 'delivered'
  | 'cancelled';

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
}
