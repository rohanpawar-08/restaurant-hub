import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { OrderSuccess } from './order-success';
import { OrderService } from '../../../../core/services/order.service';

describe('OrderSuccess', () => {
  let component: OrderSuccess;
  let fixture: ComponentFixture<OrderSuccess>;
  let orderService: OrderService;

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
  });

  it('should render link to View My Orders', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const ordersLinks = compiled.querySelectorAll('a[routerLink="/orders"]');
    expect(ordersLinks.length).toBeGreaterThanOrEqual(1);
    expect(ordersLinks[0].textContent).toContain('View My Orders');
  });

  it('should display order number, total, and delivery snapshot when order is available', async () => {
    (orderService as any).latestOrderState.set({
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
      items: [],
      customer: {
        fullName: 'Rohan Pawar',
        email: 'rohan@example.com',
        phone: '9876543210',
      },
    });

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
});
