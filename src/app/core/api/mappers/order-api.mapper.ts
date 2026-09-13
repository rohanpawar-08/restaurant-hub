import { OrderApiResponse, OrderItemApiResponse } from '../models/order-api.model';
import { Order, OrderStatus } from '../../../shared/models/order.model';
import { CartItem } from '../../../shared/models/cart-item.model';
import { OrderDeliveryDetails, PaymentMethod } from '../../../shared/models/checkout.model';

/**
 * Maps a backend uppercase OrderStatus to the frontend lowercase status type.
 */
export function mapOrderStatus(status: string): OrderStatus {
  switch ((status || '').toUpperCase()) {
    case 'CONFIRMED':
      return 'confirmed';
    case 'PREPARING':
      return 'preparing';
    case 'READY':
      return 'ready';
    case 'OUT_FOR_DELIVERY':
      return 'out_for_delivery';
    case 'DELIVERED':
      return 'delivered';
    case 'CANCELLED':
      return 'cancelled';
    default:
      return 'confirmed';
  }
}

/**
 * Maps a backend uppercase PaymentMethod to the frontend lowercase payment method type.
 */
export function mapPaymentMethod(method: string): PaymentMethod {
  switch ((method || '').toUpperCase()) {
    case 'COD':
      return 'cod';
    case 'UPI':
      return 'upi';
    case 'CARD':
      return 'card';
    default:
      return 'cod';
  }
}

/**
 * Maps a backend OrderItemApiResponse DTO to a frontend CartItem model
 * while preserving immutable price snapshot data.
 */
export function mapOrderItemApiResponseToCartItem(dto: OrderItemApiResponse): CartItem {
  return {
    food: {
      id: String(dto.foodId || dto.id),
      name: dto.foodName,
      description: dto.foodName,
      category: '',
      categorySlug: '',
      price: Number(dto.unitPrice),
      rating: 5.0,
      image: '',
      isVeg: true,
      isPopular: false,
    },
    quantity: dto.quantity,
  };
}

/**
 * Maps a backend OrderApiResponse DTO to the Angular frontend Order model
 * with immutable orderNumber and delivery snapshot.
 */
export function mapOrderApiResponseToOrder(dto: OrderApiResponse): Order {
  const deliverySnapshot: OrderDeliveryDetails | null = dto.delivery
    ? {
        recipientName: dto.delivery.recipientName,
        phone: dto.delivery.phone,
        addressLine1: dto.delivery.addressLine1,
        addressLine2: dto.delivery.addressLine2 || undefined,
        landmark: dto.delivery.landmark || undefined,
        city: dto.delivery.city,
        state: dto.delivery.state,
        pincode: dto.delivery.pincode,
        deliveryInstructions: dto.delivery.deliveryInstructions || undefined,
      }
    : null;

  return {
    id: String(dto.id),
    orderNumber: dto.orderNumber || `RH-${dto.id}`,
    status: mapOrderStatus(dto.status),
    paymentMethod: mapPaymentMethod(dto.paymentMethod),
    subtotal: Number(dto.subtotal),
    deliveryFee: Number(dto.deliveryFee),
    total: Number(dto.total),
    createdAt: dto.createdAt,
    estimatedDeliveryMinutes: dto.estimatedDeliveryMinutes || 35,
    delivery: deliverySnapshot,
    customer: {
      fullName: dto.customerName || (deliverySnapshot ? deliverySnapshot.recipientName : 'Valued Customer'),
      email: dto.customerEmail || '',
      phone: deliverySnapshot ? deliverySnapshot.phone : undefined,
      addressLine1: deliverySnapshot?.addressLine1,
      addressLine2: deliverySnapshot?.addressLine2,
      city: deliverySnapshot?.city,
      state: deliverySnapshot?.state,
      postalCode: deliverySnapshot?.pincode,
    },
    items: (dto.items || []).map(mapOrderItemApiResponseToCartItem),
    version: dto.version,
    confirmedAt: dto.confirmedAt,
    preparingAt: dto.preparingAt,
    readyAt: dto.readyAt,
    outForDeliveryAt: dto.outForDeliveryAt,
    deliveredAt: dto.deliveredAt,
    cancelledAt: dto.cancelledAt,
    cancellationReason: dto.cancellationReason,
    cancelledByRole: dto.cancelledByRole,
    adminNote: dto.adminNote,
    statusHistory: (dto.statusHistory || []).map((h) => ({
      id: h.id,
      orderId: h.orderId,
      fromStatus: h.fromStatus ? mapOrderStatus(h.fromStatus) : null,
      toStatus: mapOrderStatus(h.toStatus),
      changedByRole: h.changedByRole,
      note: h.note,
      createdAt: h.createdAt,
    })),
  };
}
