import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ComponentRef } from '@angular/core';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { OrderCard } from './order-card';
import { Order } from '../../models/order.model';
import { OrderService } from '../../../core/services/order.service';
import { CartService } from '../../../core/services/cart.service';

describe('OrderCard', () => {
  let component: OrderCard;
  let fixture: ComponentFixture<OrderCard>;
  let componentRef: ComponentRef<OrderCard>;
  let orderServiceMock: {
    cancelOrder: ReturnType<typeof vi.fn>;
    getReorderPreview: ReturnType<typeof vi.fn>;
  };
  let cartService: CartService;
  let router: Router;

  const mockOrder: Order = {
    id: 'RH-9001',
    orderNumber: 'RH-20260912-9001',
    delivery: {
      recipientName: 'Rohan Sharma',
      phone: '9876543210',
      addressLine1: 'Flat 304, Green Heights',
      addressLine2: 'Indiranagar',
      landmark: 'Opposite Park',
      city: 'Bengaluru',
      state: 'Karnataka',
      pincode: '560038',
      deliveryInstructions: 'Ring doorbell twice',
    },
    items: [
      {
        food: {
          id: '101',
          name: 'Paneer Tikka Masala',
          description: 'Spiced cottage cheese',
          category: 'Curry',
          categorySlug: 'curry',
          price: 280,
          rating: 4.7,
          image: 'assets/paneer.jpg',
          isVeg: true,
          isPopular: true,
        },
        quantity: 2,
      },
      {
        food: {
          id: '102',
          name: 'Garlic Naan',
          description: 'Clay-oven baked flatbread',
          category: 'Breads',
          categorySlug: 'breads',
          price: 60,
          rating: 4.9,
          image: 'assets/naan.jpg',
          isVeg: true,
          isPopular: true,
        },
        quantity: 3,
      },
    ],
    customer: {
      fullName: 'Rohan Sharma',
      email: 'rohan@example.com',
      phone: '9876543210',
      addressLine1: 'Flat 304, Green Heights',
      addressLine2: 'Indiranagar',
      city: 'Bengaluru',
      state: 'Karnataka',
      postalCode: '560038',
      deliveryInstructions: 'Ring doorbell twice',
    },
    paymentMethod: 'cod',
    subtotal: 740,
    deliveryFee: 0,
    total: 740,
    status: 'confirmed',
    createdAt: '2026-08-22T10:00:00.000Z',
    estimatedDeliveryMinutes: 35,
  };

  beforeEach(async () => {
    orderServiceMock = {
      cancelOrder: vi.fn(),
      getReorderPreview: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [OrderCard],
      providers: [
        provideRouter([]),
        { provide: OrderService, useValue: orderServiceMock },
        CartService,
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(OrderCard);
    component = fixture.componentInstance;
    componentRef = fixture.componentRef;
    componentRef.setInput('order', mockOrder);
    cartService = TestBed.inject(CartService);
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockImplementation(() => Promise.resolve(true));

    cartService.clearCart();
    await fixture.whenStable();
  });

  it('should create the order card component', () => {
    expect(component).toBeTruthy();
  });

  it('should render key order summary details correctly', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('RH-20260912-9001');
    expect(compiled.textContent).toContain('Rohan Sharma');
    expect(compiled.textContent).toContain('5 items');
    expect(compiled.textContent).toContain('Paneer Tikka Masala');
  });

  it('should compute total item count correctly', () => {
    expect(component.totalItemCount()).toBe(5);
  });

  it('should format preview text correctly', () => {
    expect(component.itemsPreviewText()).toContain('2 × Paneer Tikka Masala');
    expect(component.itemsPreviewText()).toContain('3 × Garlic Naan');
  });

  it('should toggle expanded details state when action clicked', async () => {
    expect(component.isExpanded()).toBe(false);

    component.toggleDetails();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(component.isExpanded()).toBe(true);
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Flat 304, Green Heights');
    expect(compiled.textContent).toContain('Ring doorbell twice');
  });

  it('should show Cancel Order button only when order is CONFIRMED', async () => {
    // Confirmed order: cancel button visible
    componentRef.setInput('order', { ...mockOrder, status: 'confirmed' });
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('.btn-cancel-trigger')).toBeTruthy();

    // Preparing order: cancel button hidden
    componentRef.setInput('order', { ...mockOrder, status: 'preparing' });
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('.btn-cancel-trigger')).toBeFalsy();

    // Delivered order: cancel button hidden
    componentRef.setInput('order', { ...mockOrder, status: 'delivered' });
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('.btn-cancel-trigger')).toBeFalsy();
  });

  it('should open cancellation modal and enforce reason validation', async () => {
    componentRef.setInput('order', { ...mockOrder, status: 'confirmed' });
    fixture.detectChanges();
    await fixture.whenStable();

    const trigger = fixture.nativeElement.querySelector('.btn-cancel-trigger') as HTMLButtonElement;
    trigger.click();
    fixture.detectChanges();

    expect(component.showCancelModal()).toBe(true);

    // Reason under 3 characters should be rejected
    component.cancelReason.set('No');
    component.submitCancellation();
    expect(component.cancelError()).toContain('at least 3 characters');
  });

  it('reorder button should be present on the order card', () => {
    const reorderBtn = fixture.nativeElement.querySelector('.btn-reorder-trigger');
    expect(reorderBtn).toBeTruthy();
    expect(reorderBtn.textContent).toContain('Reorder');
  });

  it('successful reorder should add available items to cart with CURRENT prices', () => {
    const mockPreview = {
      orderId: 9001,
      orderNumber: 'RH-20260912-9001',
      items: [
        {
          foodId: 101,
          name: 'Paneer Tikka Masala',
          quantity: 2,
          currentPrice: 320, // CURRENT PRICE is 320 (historical was 280)
          available: true,
          categoryName: 'Curry',
        },
      ],
      unavailableItems: [],
      canReorder: true,
    };

    orderServiceMock.getReorderPreview.mockReturnValue(of(mockPreview));

    component.reorder();

    expect(orderServiceMock.getReorderPreview).toHaveBeenCalledWith('RH-9001');
    expect(cartService.cartItems().length).toBe(1);
    expect(cartService.cartItems()[0].food.price).toBe(320); // Uses CURRENT price!
    expect(cartService.cartItems()[0].quantity).toBe(2);
    expect(component.reorderFeedback()?.type).toBe('success');
  });

  it('partial reorder should add available items and display warning for unavailable ones', () => {
    const mockPreview = {
      orderId: 9001,
      orderNumber: 'RH-20260912-9001',
      items: [
        {
          foodId: 101,
          name: 'Paneer Tikka Masala',
          quantity: 1,
          currentPrice: 300,
          available: true,
          categoryName: 'Curry',
        },
      ],
      unavailableItems: [
        {
          foodId: 102,
          name: 'Garlic Naan',
          quantity: 2,
          reason: 'Item is currently out of stock',
        },
      ],
      canReorder: true,
    };

    orderServiceMock.getReorderPreview.mockReturnValue(of(mockPreview));

    component.reorder();

    expect(cartService.cartItems().length).toBe(1);
    expect(component.reorderFeedback()?.type).toBe('warning');
    expect(component.reorderFeedback()?.unavailableNames?.[0]).toContain('Garlic Naan');
  });

  it('all unavailable reorder should NOT modify cart and show error message', () => {
    const mockPreview = {
      orderId: 9001,
      orderNumber: 'RH-20260912-9001',
      items: [],
      unavailableItems: [
        {
          foodId: 101,
          name: 'Paneer Tikka Masala',
          quantity: 2,
          reason: 'Item is currently out of stock',
        },
      ],
      canReorder: false,
    };

    orderServiceMock.getReorderPreview.mockReturnValue(of(mockPreview));

    component.reorder();

    expect(cartService.cartItems().length).toBe(0); // Cart was NOT modified!
    expect(component.reorderFeedback()?.type).toBe('error');
    expect(component.reorderFeedback()?.message).toContain('None of the items');
  });
});
