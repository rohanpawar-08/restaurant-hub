/**
 * Spring Boot Order REST API contract models.
 * Matches backend `CreateOrderRequest`, `OrderDeliveryRequest`, `OrderItemRequest`,
 * `OrderResponse`, `OrderDeliveryResponse`, `OrderItemResponse`, and `OrderStatusHistoryResponse`.
 */

export interface OrderItemApiRequest {
  foodId: number;
  quantity: number;
}

export interface OrderDeliveryApiRequest {
  recipientName: string;
  phone: string;
  addressLine1: string;
  addressLine2?: string | null;
  landmark?: string | null;
  city: string;
  state: string;
  pincode: string;
  deliveryInstructions?: string | null;
}

export interface CreateOrderApiRequest {
  items: OrderItemApiRequest[];
  delivery: OrderDeliveryApiRequest;
  paymentMethod?: 'COD' | 'UPI' | 'CARD';
}

export interface CancelOrderApiRequest {
  reason: string;
}

export interface UpdateAdminNoteApiRequest {
  adminNote: string;
}

export interface OrderDeliveryApiResponse {
  recipientName: string;
  phone: string;
  addressLine1: string;
  addressLine2?: string | null;
  landmark?: string | null;
  city: string;
  state: string;
  pincode: string;
  deliveryInstructions?: string | null;
}

export interface OrderItemApiResponse {
  id: number;
  foodId: number | null;
  foodName: string;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
}

export interface OrderStatusHistoryApiResponse {
  id: number;
  orderId: number;
  fromStatus: string | null;
  toStatus: string;
  changedByRole: string;
  note?: string | null;
  createdAt: string;
}

export interface OrderApiResponse {
  id: number;
  orderNumber?: string;
  userId: number;
  customerName: string;
  customerEmail: string;
  customerPhone?: string;
  addressLine1?: string;
  addressLine2?: string | null;
  city?: string;
  state?: string;
  postalCode?: string;
  deliveryInstructions?: string | null;
  status: 'CONFIRMED' | 'PREPARING' | 'READY' | 'OUT_FOR_DELIVERY' | 'DELIVERED' | 'CANCELLED';
  paymentMethod: 'COD' | 'UPI' | 'CARD';
  subtotal: number;
  deliveryFee: number;
  total: number;
  delivery?: OrderDeliveryApiResponse | null;
  estimatedDeliveryMinutes: number;
  createdAt: string;
  items: OrderItemApiResponse[];

  // Phase 3 Extensions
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
  statusHistory?: OrderStatusHistoryApiResponse[];
}
