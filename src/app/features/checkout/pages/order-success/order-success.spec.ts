import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { OrderSuccess } from './order-success';
import { OrderService } from '../../../../core/services/order.service';
import { Order } from '../../../../shared/models/order.model';

describe('OrderSuccess', () => {
  let component: OrderSuccess;
  let fixture: ComponentFixture<OrderSuccess>;
  let orderService: OrderService;

  const mockFullOrder: Order = {
    id: '500',
    orderNumber: 'RH-20260912-ORDER500X',
    status: 'confirmed',
    paymentMethod: 'cod',
    subtotal: 500,
    deliveryFee: 40,
    total: 540,
    estimatedDeliveryMinutes: 35,
    createdAt: '2026-09-12T10:00:00.000Z',
    delivery: {
      recipientName: 'Rohan Pawar',
      phone: '9876543210',
      addressLine1: 'Flat 101, Galaxy Apts',
      addressLine2: 'MG Road',
      landmark: 'Near City Bank',
      city: 'Pune',
      state: 'Maharashtra',
      pincode: '411001',
      deliveryInstructions: 'Ring doorbell',
    },
    items: [
      {
        food: {
          id: '1',
          name: 'Paneer Butter Masala',
          price: 250,
          description: 'Rich tomato gravy',
          category: 'Main Course',
          categorySlug: 'main-course',
          rating: 4.5,
          image: '/assets/paneer.jpg',
          isVeg: true,
          isPopular: true,
        },
        quantity: 2,
      },
    ],
    customer: {
      fullName: 'Rohan Pawar',
      email: 'rohan@example.com',
      phone: '9876543210',
    },
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [OrderSuccess],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        OrderService,
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(OrderSuccess);
    component = fixture.componentInstance;
    orderService = TestBed.inject(OrderService);
    await fixture.whenStable();
  });

  it('should create the order success component', () => {
    expect(component).toBeTruthy();
  });

  it('should format payment method labels correctly', () => {
    expect(component.getPaymentMethodLabel('cod')).toContain('Cash on Delivery');
    expect(component.getPaymentMethodLabel('upi')).toBe('UPI Payment');
    expect(component.getPaymentMethodLabel('card')).toBe('Credit / Debit Card');
    expect(component.getPaymentMethodLabel(undefined)).toBe('Cash on Delivery');
  });

  it('should render link to View My Orders', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const ordersLinks = compiled.querySelectorAll('a[routerLink="/orders"]');
    expect(ordersLinks.length).toBeGreaterThanOrEqual(1);
    expect(ordersLinks[0].textContent).toContain('View My Orders');
  });

  it('should display order number, total, and delivery snapshot when order is available', async () => {
    (orderService as any).latestOrderState.set(mockFullOrder);

    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Order Placed Successfully!');
    expect(compiled.textContent).toContain('RH-20260912-ORDER500X');
    expect(compiled.textContent).toContain('Cash on Delivery');
    expect(compiled.textContent).toContain('Flat 101, Galaxy Apts');
    expect(compiled.textContent).toContain('Near City Bank');
    expect(compiled.textContent).toContain('Pune, Maharashtra - 411001');
  });

  it('should render empty state and all navigation links when order is null', async () => {
    (orderService as any).latestOrderState.set(null);

    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('No Recent Order Found');
    expect(compiled.querySelector('.no-order-card')).toBeTruthy();

    const ordersLink = compiled.querySelector('a[routerLink="/orders"]');
    const menuLink = compiled.querySelector('a[routerLink="/menu"]');
    const homeLink = compiled.querySelector('a[routerLink="/"]');

    expect(ordersLink).toBeTruthy();
    expect(ordersLink?.textContent).toContain('View My Orders');
    expect(menuLink).toBeTruthy();
    expect(menuLink?.textContent).toContain('Explore Menu');
    expect(homeLink).toBeTruthy();
    expect(homeLink?.textContent).toContain('Back to Home');
  });

  it('should not hardcode (COD) in the total amount label', async () => {
    (orderService as any).latestOrderState.set({
      ...mockFullOrder,
      paymentMethod: 'upi',
    });

    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    const totalRow = compiled.querySelector('.grand-total-bill');
    expect(totalRow).toBeTruthy();
    expect(totalRow?.textContent).toContain('Total Amount');
    expect(totalRow?.textContent).not.toContain('(COD)');
  });

  it('should render delivery estimate only when valid estimate is provided', async () => {
    (orderService as any).latestOrderState.set({
      ...mockFullOrder,
      estimatedDeliveryMinutes: 45,
    });

    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Estimated Delivery: ~45 Minutes');
  });

  it('should not show fabricated 35-minute fallback when estimate is missing or null', async () => {
    (orderService as any).latestOrderState.set({
      ...mockFullOrder,
      estimatedDeliveryMinutes: undefined,
    });

    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain("Delivery estimate isn't available yet.");
    expect(compiled.textContent).not.toContain('~35 Minutes');
  });

  it('should accurately format known order statuses and safely handle unknown/missing statuses', async () => {
    expect(component.getOrderStatusLabel('confirmed')).toBe('Confirmed');
    expect(component.getOrderStatusLabel('preparing')).toBe('Preparing');
    expect(component.getOrderStatusLabel('ready')).toBe('Ready');
    expect(component.getOrderStatusLabel('out_for_delivery')).toBe('Out for Delivery');
    expect(component.getOrderStatusLabel('delivered')).toBe('Delivered');
    expect(component.getOrderStatusLabel('cancelled')).toBe('Cancelled');
    expect(component.getOrderStatusLabel(undefined)).toBe('Status Pending');
    expect(component.getOrderStatusLabel(null)).toBe('Status Pending');
    expect(component.getOrderStatusLabel('custom_status')).toBe('custom_status');

    expect(component.getStatusClass('confirmed')).toBe('status-confirmed');
    expect(component.getStatusClass('preparing')).toBe('status-preparing');
    expect(component.getStatusClass('ready')).toBe('status-ready');
    expect(component.getStatusClass('out_for_delivery')).toBe('status-out-for-delivery');
    expect(component.getStatusClass('delivered')).toBe('status-delivered');
    expect(component.getStatusClass('cancelled')).toBe('status-cancelled');
    expect(component.getStatusClass(undefined)).toBe('status-pending');

    (orderService as any).latestOrderState.set({
      ...mockFullOrder,
      status: 'preparing',
    });

    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    const badge = compiled.querySelector('.status-badge');
    expect(badge?.textContent?.trim()).toBe('Preparing');
    expect(badge?.classList.contains('status-preparing')).toBe(true);
  });

  it('should render customer fallback details when delivery snapshot is absent', async () => {
    (orderService as any).latestOrderState.set({
      ...mockFullOrder,
      delivery: null,
      customer: {
        fullName: 'Anita Desai',
        phone: '9876500000',
        email: 'anita@example.com',
        addressLine1: 'B-202 Green Acres',
        addressLine2: 'Baner',
        city: 'Pune',
        state: 'Maharashtra',
        postalCode: '411045',
      },
    });

    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Anita Desai');
    expect(compiled.textContent).toContain('+91 9876500000');
    expect(compiled.textContent).toContain('anita@example.com');
    expect(compiled.textContent).toContain('B-202 Green Acres');
    expect(compiled.textContent).toContain('Pune, Maharashtra - 411045');
  });

  it('should not contain decorative emojis in rendered text', async () => {
    // 1. Check with order loaded
    (orderService as any).latestOrderState.set(mockFullOrder);
    fixture.detectChanges();
    await fixture.whenStable();

    let compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).not.toContain('🛵');
    expect(compiled.textContent).not.toContain('📋');

    // 2. Check empty state
    (orderService as any).latestOrderState.set(null);
    fixture.detectChanges();
    await fixture.whenStable();

    compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).not.toContain('🛵');
    expect(compiled.textContent).not.toContain('📋');
  });

  it('should render action buttons in correct priority order', async () => {
    (orderService as any).latestOrderState.set(mockFullOrder);
    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    const actionButtons = compiled.querySelectorAll('.action-footer .btn');
    expect(actionButtons.length).toBe(3);

    // 1. View My Orders (primary filled terracotta)
    expect(actionButtons[0].textContent).toContain('View My Orders');
    expect(actionButtons[0].classList.contains('btn-primary')).toBe(true);

    // 2. Explore More Dishes (secondary)
    expect(actionButtons[1].textContent).toContain('Explore More Dishes');
    expect(actionButtons[1].classList.contains('btn-secondary')).toBe(true);

    // 3. Back to Home (tertiary)
    expect(actionButtons[2].textContent).toContain('Back to Home');
    expect(actionButtons[2].classList.contains('btn-tertiary')).toBe(true);
  });
});
