import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { of, throwError } from 'rxjs';
import { Checkout } from './checkout';
import { CartService } from '../../../../core/services/cart.service';
import { OrderService } from '../../../../core/services/order.service';
import { AuthService } from '../../../../core/services/auth.service';
import { AddressService } from '../../../../core/services/address.service';
import { Order } from '../../../../shared/models/order.model';
import { Food } from '../../../../shared/models/food.model';
import { User } from '../../../../shared/models/user.model';

import { RestaurantSettingsService } from '../../../../core/services/restaurant-settings.service';
import { signal } from '@angular/core';

describe('Checkout', () => {
  let component: Checkout;
  let fixture: ComponentFixture<Checkout>;
  let cartService: CartService;
  let orderService: OrderService;
  let authService: AuthService;
  let addressService: AddressService;
  let router: Router;
  let settingsServiceMock: {
    isAcceptingOrders: ReturnType<typeof signal<boolean>>;
    deliveryFee: ReturnType<typeof signal<number>>;
    freeDeliveryThreshold: ReturnType<typeof signal<number>>;
    estimatedDeliveryMinutes: ReturnType<typeof signal<number>>;
    currencySymbol: ReturnType<typeof signal<string>>;
    minimumOrderAmount: ReturnType<typeof signal<number>>;
    checkAvailability: ReturnType<typeof vi.fn>;
  };

  const mockFood: Food = {
    id: '10',
    name: 'Paneer Butter Masala',
    description: 'Creamy curry',
    category: 'Main Course',
    categorySlug: 'main-course',
    price: 250,
    rating: 4.5,
    image: 'paneer.jpg',
    isVeg: true,
    isPopular: true,
  };

  const mockUser: User = {
    id: '1',
    fullName: 'Rohan Pawar',
    email: 'rohan@example.com',
    phone: '9876543210',
    role: 'CUSTOMER',
    createdAt: '2026-08-24T10:00:00.000Z',
  };

  const mockOrderResponse: Order = {
    id: '500',
    status: 'confirmed',
    paymentMethod: 'cod',
    subtotal: 500,
    deliveryFee: 0,
    total: 500,
    createdAt: '2026-08-24T10:00:00.000Z',
    customer: {
      fullName: 'Rohan Pawar',
      email: 'rohan@example.com',
      phone: '9876543210',
      addressLine1: '123 MG Road',
      city: 'Mumbai',
      state: 'Maharashtra',
      postalCode: '400001',
    },
    items: [{ food: mockFood, quantity: 2 }],
  };

  beforeEach(async () => {
    settingsServiceMock = {
      isAcceptingOrders: signal(true),
      deliveryFee: signal(40),
      freeDeliveryThreshold: signal(500),
      estimatedDeliveryMinutes: signal(35),
      currencySymbol: signal('₹'),
      minimumOrderAmount: signal(0),
      checkAvailability: vi.fn().mockReturnValue(
        of({
          acceptingOrders: true,
          currentlyOpen: true,
          pincodeServiceable: true,
          canPlaceOrder: true,
          minimumOrderAmount: 0,
          deliveryFee: 40,
          freeDeliveryThreshold: 500,
          estimatedDeliveryMinutes: 35,
          message: 'Delivery available',
        })
      ),
    };

    await TestBed.configureTestingModule({
      imports: [Checkout],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        CartService,
        OrderService,
        AuthService,
        AddressService,
        { provide: RestaurantSettingsService, useValue: settingsServiceMock },
      ],
    }).compileComponents();

    cartService = TestBed.inject(CartService);
    orderService = TestBed.inject(OrderService);
    authService = TestBed.inject(AuthService);
    addressService = TestBed.inject(AddressService);
    router = TestBed.inject(Router);

    cartService.clearCart();
  });

  it('should create the checkout component and prefill user details if logged in', async () => {
    (authService as any).currentUserState.set(mockUser);

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();

    expect(component).toBeTruthy();
    expect(component.checkoutForm.get('recipientName')?.value).toBe('Rohan Pawar');
    expect(component.checkoutForm.get('phone')?.value).toBe('9876543210');
  });

  it('should initialize with an invalid form when fields are empty', async () => {
    (authService as any).currentUserState.set(null);

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();

    expect(component.checkoutForm.valid).toBe(false);
  });

  it('should validate required fields', async () => {
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const form = component.checkoutForm;
    expect(form.get('recipientName')?.valid).toBe(false);
    expect(form.get('phone')?.valid).toBe(false);
    expect(form.get('addressLine1')?.valid).toBe(false);
    expect(form.get('city')?.valid).toBe(false);
    expect(form.get('state')?.valid).toBe(false);
    expect(form.get('pincode')?.valid).toBe(false);

    // Optional fields should be valid even when empty
    expect(form.get('addressLine2')?.valid).toBe(true);
    expect(form.get('landmark')?.valid).toBe(true);
    expect(form.get('deliveryInstructions')?.valid).toBe(true);
  });

  it('should validate 10-digit Indian phone numbers', async () => {
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const phoneControl = component.checkoutForm.get('phone');
    phoneControl?.setValue('12345');
    expect(phoneControl?.valid).toBe(false);

    phoneControl?.setValue('9876543210');
    expect(phoneControl?.valid).toBe(true);

    phoneControl?.setValue('5876543210'); // Starts with 5 (invalid)
    expect(phoneControl?.valid).toBe(false);
  });

  it('should validate 6-digit PIN code', async () => {
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const pinControl = component.checkoutForm.get('pincode');
    pinControl?.setValue('5600');
    expect(pinControl?.valid).toBe(false);

    pinControl?.setValue('560038');
    expect(pinControl?.valid).toBe(true);
  });

  it('should display Coming Soon and disabled status for UPI and Card options in UI', async () => {
    cartService.addToCart(mockFood);

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    const optionCards = compiled.querySelectorAll('.payment-option-card');
    expect(optionCards.length).toBe(3);

    // COD is active
    expect(compiled.textContent).toContain('Active');
    // UPI & Card are Coming Soon
    expect(compiled.textContent).toContain('Coming Soon');
    expect(compiled.textContent).toContain('Online payment will be available soon');

    const upiInput = compiled.querySelector('input[value="upi"]') as HTMLInputElement;
    const cardInput = compiled.querySelector('input[value="card"]') as HTMLInputElement;
    const codInput = compiled.querySelector('input[value="cod"]') as HTMLInputElement;

    expect(codInput.disabled).toBe(false);
    expect(upiInput.disabled).toBe(true);
    expect(cardInput.disabled).toBe(true);
  });

  it('should keep COD selected and display notice when selecting UPI or Card', async () => {
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    // Selecting UPI should not change selectedPaymentMethod from COD
    component.onSelectPayment('upi');
    expect(component.selectedPaymentMethod()).toBe('cod');
    expect(component.checkoutForm.get('paymentMethod')?.value).toBe('cod');
    expect(component.onlinePaymentNotice()).toBe(
      'Online payment is not available yet. Please choose Cash on Delivery.'
    );

    // Selecting CARD should also not change selectedPaymentMethod from COD
    component.onSelectPayment('card');
    expect(component.selectedPaymentMethod()).toBe('cod');
    expect(component.checkoutForm.get('paymentMethod')?.value).toBe('cod');
    expect(component.onlinePaymentNotice()).toBe(
      'Online payment is not available yet. Please choose Cash on Delivery.'
    );

    // Selecting COD clears notice
    component.onSelectPayment('cod');
    expect(component.selectedPaymentMethod()).toBe('cod');
    expect(component.onlinePaymentNotice()).toBeNull();
  });

  it('should submit COD order to backend and clear cart on success', async () => {
    cartService.addToCart(mockFood);
    cartService.addToCart(mockFood); // qty 2

    const createOrderSpy = vi
      .spyOn(orderService, 'createOrder')
      .mockReturnValue(of(mockOrderResponse));
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const clearCartSpy = vi.spyOn(cartService, 'clearCart');

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    component.checkoutForm.setValue({
      recipientName: 'Rohan Pawar',
      phone: '9876543210',
      addressLine1: '123 MG Road',
      addressLine2: '',
      landmark: '',
      city: 'Mumbai',
      state: 'Maharashtra',
      pincode: '400001',
      deliveryInstructions: '',
      paymentMethod: 'cod',
    });

    component.onSubmit();

    expect(createOrderSpy).toHaveBeenCalledWith({
      paymentMethod: 'COD',
      items: [{ foodId: 10, quantity: 2 }],
      delivery: {
        recipientName: 'Rohan Pawar',
        phone: '9876543210',
        addressLine1: '123 MG Road',
        addressLine2: null,
        landmark: null,
        city: 'Mumbai',
        state: 'Maharashtra',
        pincode: '400001',
        deliveryInstructions: null,
      },
    });

    expect(clearCartSpy).toHaveBeenCalled();
    expect(navigateSpy).toHaveBeenCalledWith(['/order-success']);
  });

  it('should disable Place Order button while form is invalid', async () => {
    cartService.addToCart(mockFood);

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();

    const submitBtn = fixture.nativeElement.querySelector('button[type="submit"]') as HTMLButtonElement;
    expect(submitBtn.disabled).toBe(true);

    component.checkoutForm.setValue({
      recipientName: 'Rohan Pawar',
      phone: '9876543210',
      addressLine1: '123 MG Road',
      addressLine2: '',
      landmark: '',
      city: 'Mumbai',
      state: 'Maharashtra',
      pincode: '400001',
      deliveryInstructions: '',
      paymentMethod: 'cod',
    });
    fixture.detectChanges();
    await fixture.whenStable();

    expect(submitBtn.disabled).toBe(false);
  });

  it('should prevent double submission when already submitting', async () => {
    cartService.addToCart(mockFood);
    const createOrderSpy = vi.spyOn(orderService, 'createOrder').mockReturnValue(of(mockOrderResponse));

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    component.checkoutForm.setValue({
      recipientName: 'Rohan Pawar',
      phone: '9876543210',
      addressLine1: '123 MG Road',
      addressLine2: '',
      landmark: '',
      city: 'Mumbai',
      state: 'Maharashtra',
      pincode: '400001',
      deliveryInstructions: '',
      paymentMethod: 'cod',
    });

    component.isSubmitting.set(true);
    component.onSubmit();

    expect(createOrderSpy).not.toHaveBeenCalled();
  });

  it('should NOT submit order if payment method is not COD', async () => {
    cartService.addToCart(mockFood);

    const createOrderSpy = vi.spyOn(orderService, 'createOrder');

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    component.checkoutForm.setValue({
      recipientName: 'Rohan Pawar',
      phone: '9876543210',
      addressLine1: '123 MG Road',
      addressLine2: '',
      landmark: '',
      city: 'Mumbai',
      state: 'Maharashtra',
      pincode: '400001',
      deliveryInstructions: '',
      paymentMethod: 'upi',
    });
    (component.selectedPaymentMethod as any).set('upi');

    component.onSubmit();

    expect(createOrderSpy).not.toHaveBeenCalled();
    expect(component.onlinePaymentNotice()).toBe(
      'Online payment is not available yet. Please choose Cash on Delivery.'
    );
  });

  it('should NOT clear cart and should display error when backend creation fails', async () => {
    cartService.addToCart(mockFood);

    const createOrderSpy = vi
      .spyOn(orderService, 'createOrder')
      .mockReturnValue(throwError(() => new Error('Dish is currently out of stock')));
    const clearCartSpy = vi.spyOn(cartService, 'clearCart');
    const navigateSpy = vi.spyOn(router, 'navigate');

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    component.checkoutForm.setValue({
      recipientName: 'Rohan Pawar',
      phone: '9876543210',
      addressLine1: '123 MG Road',
      addressLine2: '',
      landmark: '',
      city: 'Mumbai',
      state: 'Maharashtra',
      pincode: '400001',
      deliveryInstructions: '',
      paymentMethod: 'cod',
    });

    component.onSubmit();

    expect(createOrderSpy).toHaveBeenCalled();
    expect(clearCartSpy).not.toHaveBeenCalled();
    expect(navigateSpy).not.toHaveBeenCalled();
    expect(component.isSubmitting()).toBe(false);
    expect(component.serverErrorMessage()).toBe('Dish is currently out of stock');
    expect(cartService.isEmpty()).toBe(false);
  });

  it('should block order submission when store is not accepting orders', () => {
    settingsServiceMock.isAcceptingOrders.set(false);
    cartService.addToCart(mockFood);

    const createOrderSpy = vi.spyOn(orderService, 'createOrder');

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    component.checkoutForm.setValue({
      recipientName: 'Rohan Pawar',
      phone: '9876543210',
      addressLine1: '123 MG Road',
      addressLine2: '',
      landmark: '',
      city: 'Mumbai',
      state: 'Maharashtra',
      pincode: '400001',
      deliveryInstructions: '',
      paymentMethod: 'cod',
    });

    component.onSubmit();

    expect(createOrderSpy).not.toHaveBeenCalled();
    expect(component.serverErrorMessage()).toContain('not accepting online orders');
  });

  it('should trigger PIN lookup with loading state on 6-digit input', async () => {
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    component.checkAvailability('416001');
    expect(settingsServiceMock.checkAvailability).toHaveBeenCalledWith('416001');
    expect(component.availability()?.pincodeServiceable).toBe(true);
  });

  it('should reflect serviceable and non-serviceable PIN codes and gate Place Order', async () => {
    cartService.addToCart(mockFood);
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    component.checkoutForm.setValue({
      recipientName: 'Rohan Pawar',
      phone: '9876543210',
      addressLine1: '123 MG Road',
      addressLine2: '',
      landmark: '',
      city: 'Mumbai',
      state: 'Maharashtra',
      pincode: '999999',
      deliveryInstructions: '',
      paymentMethod: 'cod',
    });

    // Unserviceable PIN response
    component.availability.set({
      acceptingOrders: true,
      currentlyOpen: true,
      pincodeServiceable: false,
      canPlaceOrder: false,
      minimumOrderAmount: 0,
      deliveryFee: 40,
      freeDeliveryThreshold: 500,
      estimatedDeliveryMinutes: 35,
      message: 'Delivery is not available for PIN code 999999',
    });
    fixture.detectChanges();

    expect(component.isPincodeServiceable()).toBe(false);
    expect(component.canPlaceOrder()).toBe(false);

    // Make serviceable
    component.availability.set({
      acceptingOrders: true,
      currentlyOpen: true,
      pincodeServiceable: true,
      canPlaceOrder: true,
      minimumOrderAmount: 0,
      deliveryFee: 40,
      freeDeliveryThreshold: 500,
      estimatedDeliveryMinutes: 35,
      message: 'Delivery available',
    });
    fixture.detectChanges();

    expect(component.isPincodeServiceable()).toBe(true);
    expect(component.canPlaceOrder()).toBe(true);
  });

  it('should disable Place Order and show warning when restaurant is closed', async () => {
    cartService.addToCart(mockFood);
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    component.checkoutForm.setValue({
      recipientName: 'Rohan Pawar',
      phone: '9876543210',
      addressLine1: '123 MG Road',
      addressLine2: '',
      landmark: '',
      city: 'Mumbai',
      state: 'Maharashtra',
      pincode: '400001',
      deliveryInstructions: '',
      paymentMethod: 'cod',
    });

    component.availability.set({
      acceptingOrders: true,
      currentlyOpen: false,
      pincodeServiceable: true,
      canPlaceOrder: false,
      minimumOrderAmount: 0,
      deliveryFee: 40,
      freeDeliveryThreshold: 500,
      estimatedDeliveryMinutes: 35,
      message: 'Restaurant is currently closed',
    });
    fixture.detectChanges();

    expect(component.isRestaurantOpen()).toBe(false);
    expect(component.canPlaceOrder()).toBe(false);
  });

  it('should calculate amount needed for minimum order and disable Place Order if not met', async () => {
    cartService.addToCart(mockFood); // subtotal is 250
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    component.checkoutForm.setValue({
      recipientName: 'Rohan Pawar',
      phone: '9876543210',
      addressLine1: '123 MG Road',
      addressLine2: '',
      landmark: '',
      city: 'Mumbai',
      state: 'Maharashtra',
      pincode: '400001',
      deliveryInstructions: '',
      paymentMethod: 'cod',
    });

    component.availability.set({
      acceptingOrders: true,
      currentlyOpen: true,
      pincodeServiceable: true,
      canPlaceOrder: true,
      minimumOrderAmount: 400,
      deliveryFee: 40,
      freeDeliveryThreshold: 500,
      estimatedDeliveryMinutes: 35,
      message: 'Available',
    });
    fixture.detectChanges();

    expect(component.minimumOrderAmount()).toBe(400);
    expect(component.amountNeededForMinimum()).toBe(150); // 400 - 250
    expect(component.canPlaceOrder()).toBe(false);

    // Satisfy minimum order
    cartService.addToCart(mockFood); // subtotal is now 500
    fixture.detectChanges();

    expect(component.amountNeededForMinimum()).toBe(0);
    expect(component.canPlaceOrder()).toBe(true);
  });

  it('should handle backend rejection after successful availability lookup when restaurant state changes', async () => {
    cartService.addToCart(mockFood);
    const createOrderSpy = vi
      .spyOn(orderService, 'createOrder')
      .mockReturnValue(throwError(() => ({ status: 409, error: { message: 'Restaurant is currently closed.' } })));

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    component.checkoutForm.setValue({
      recipientName: 'Rohan Pawar',
      phone: '9876543210',
      addressLine1: '123 MG Road',
      addressLine2: '',
      landmark: '',
      city: 'Mumbai',
      state: 'Maharashtra',
      pincode: '400001',
      deliveryInstructions: '',
      paymentMethod: 'cod',
    });

    component.availability.set({
      acceptingOrders: true,
      currentlyOpen: true,
      pincodeServiceable: true,
      canPlaceOrder: true,
      minimumOrderAmount: 0,
      deliveryFee: 40,
      freeDeliveryThreshold: 500,
      estimatedDeliveryMinutes: 35,
      message: 'Available',
    });
    fixture.detectChanges();

    expect(component.canPlaceOrder()).toBe(true);

    component.onSubmit();

    expect(createOrderSpy).toHaveBeenCalled();
    expect(component.serverErrorMessage()).toBe('Restaurant is currently closed.');
    expect(component.isSubmitting()).toBe(false);
  });

  it('selecting saved address should populate the form and trigger serviceability lookup', () => {
    (authService as any).currentUserState.set(mockUser);
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const sampleAddress = {
      id: 99,
      label: 'Home',
      recipientName: 'Aarav Sharma',
      recipientPhone: '9876543210',
      addressLine1: '402 Sunshine Tower',
      addressLine2: 'Wing B',
      landmark: 'Near City Mall',
      city: 'Pune',
      state: 'Maharashtra',
      pincode: '411001',
      isDefault: true,
      createdAt: '2026-09-29T10:00:00Z',
      updatedAt: '2026-09-29T10:00:00Z',
    };

    component.selectSavedAddress(sampleAddress);

    expect(component.selectedAddressId()).toBe(99);
    expect(component.checkoutForm.get('recipientName')?.value).toBe('Aarav Sharma');
    expect(component.checkoutForm.get('addressLine1')?.value).toBe('402 Sunshine Tower');
    expect(component.checkoutForm.get('city')?.value).toBe('Pune');
    expect(component.checkoutForm.get('pincode')?.value).toBe('411001');

    // Serviceability check was triggered for the selected address PIN
    expect(settingsServiceMock.checkAvailability).toHaveBeenCalledWith('411001');
  });

  it('clicking useDifferentAddress clears selection and allows manual input', () => {
    (authService as any).currentUserState.set(mockUser);
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();

    component.selectedAddressId.set(99);
    component.useDifferentAddress();

    expect(component.selectedAddressId()).toBeNull();
    expect(component.checkoutForm.get('addressLine1')?.value).toBe('');
    expect(component.checkoutForm.get('pincode')?.value).toBe('');
    // User info defaults remain for recipient
    expect(component.checkoutForm.get('recipientName')?.value).toBe('Rohan Pawar');
  });

  it('Phase 1: should render editorial header with DM Serif heading, overline, Phosphor icons, and no guarantee block', async () => {
    cartService.addToCart(mockFood);
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;

    // Editorial Header
    const overline = compiled.querySelector('.checkout-overline');
    expect(overline?.textContent?.trim()).toBe('CHECKOUT');

    const title = compiled.querySelector('.checkout-title');
    expect(title?.textContent?.trim()).toBe('Complete your order.');

    // Breadcrumbs link back to cart
    const breadcrumbLink = compiled.querySelector('.breadcrumb-link');
    expect(breadcrumbLink?.getAttribute('href') || breadcrumbLink?.getAttribute('ng-reflect-router-link')).toContain('cart');
    expect(breadcrumbLink?.querySelector('.ph.ph-arrow-left')).toBeTruthy();

    // Payment options render Phosphor icon without raw emojis
    const optionIcons = compiled.querySelectorAll('.option-icon i.ph');
    expect(optionIcons.length).toBeGreaterThan(0);
    expect(compiled.querySelector('.option-icon i.ph-money')).toBeTruthy();
    expect(compiled.querySelector('.option-icon i.ph-device-mobile')).toBeTruthy();
    expect(compiled.querySelector('.option-icon i.ph-credit-card')).toBeTruthy();

    // Guarantee claims block is removed
    expect(compiled.querySelector('.checkout-guarantee')).toBeNull();
  });

  it('Phase 2: pressing Enter on a saved-address card selects that address and populates form fields', async () => {
    cartService.addToCart(mockFood);
    (authService as any).currentUserState.set(mockUser);
    const sampleAddress = {
      id: 99,
      label: 'Home',
      recipientName: 'Aarav Sharma',
      recipientPhone: '9876543210',
      addressLine1: '402 Sunshine Tower',
      addressLine2: 'Wing B',
      landmark: 'Near City Mall',
      city: 'Pune',
      state: 'Maharashtra',
      pincode: '411001',
      isDefault: false,
      createdAt: '2026-09-29T10:00:00Z',
      updatedAt: '2026-09-29T10:00:00Z',
    };
    (addressService as any).addressesState.set([sampleAddress]);

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();

    component.selectedAddressId.set(null);
    fixture.detectChanges();

    const addressCard = fixture.nativeElement.querySelector('.saved-address-pill-card') as HTMLElement;
    expect(addressCard).toBeTruthy();

    addressCard.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', bubbles: true }));
    fixture.detectChanges();

    expect(component.selectedAddressId()).toBe(99);
    expect(component.checkoutForm.get('recipientName')?.value).toBe('Aarav Sharma');
    expect(component.checkoutForm.get('phone')?.value).toBe('9876543210');
    expect(component.checkoutForm.get('addressLine1')?.value).toBe('402 Sunshine Tower');
    expect(component.checkoutForm.get('city')?.value).toBe('Pune');
    expect(component.checkoutForm.get('pincode')?.value).toBe('411001');
  });

  it('Phase 2: pressing Space on a saved-address card selects address and prevents default scrolling', async () => {
    cartService.addToCart(mockFood);
    (authService as any).currentUserState.set(mockUser);
    const sampleAddress = {
      id: 101,
      label: 'Office',
      recipientName: 'Aarav Sharma',
      recipientPhone: '9876543210',
      addressLine1: '801 Tech Park',
      addressLine2: '',
      landmark: '',
      city: 'Pune',
      state: 'Maharashtra',
      pincode: '411001',
      isDefault: false,
      createdAt: '2026-09-29T10:00:00Z',
      updatedAt: '2026-09-29T10:00:00Z',
    };
    (addressService as any).addressesState.set([sampleAddress]);

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();

    component.selectedAddressId.set(null);
    fixture.detectChanges();

    const addressCard = fixture.nativeElement.querySelector('.saved-address-pill-card') as HTMLElement;
    expect(addressCard).toBeTruthy();

    const spaceEvent = new KeyboardEvent('keydown', { key: ' ', code: 'Space', cancelable: true, bubbles: true });
    const preventDefaultSpy = vi.spyOn(spaceEvent, 'preventDefault');

    addressCard.dispatchEvent(spaceEvent);
    fixture.detectChanges();

    expect(preventDefaultSpy).toHaveBeenCalled();
    expect(component.selectedAddressId()).toBe(101);
    expect(component.checkoutForm.get('addressLine1')?.value).toBe('801 Tech Park');
  });

  it('Phase 2: PIN status container exposes role="status" and aria-live="polite" when rendered', async () => {
    cartService.addToCart(mockFood);
    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();

    component.checkoutForm.get('pincode')?.setValue('416001');
    component.availabilityLoading.set(false);
    component.availability.set({
      acceptingOrders: true,
      currentlyOpen: true,
      pincodeServiceable: true,
      canPlaceOrder: true,
      minimumOrderAmount: 0,
      deliveryFee: 40,
      freeDeliveryThreshold: 500,
      estimatedDeliveryMinutes: 35,
      message: 'Delivery available for 416001',
    });
    fixture.detectChanges();

    const statusBox = fixture.nativeElement.querySelector('.pincode-status-box') as HTMLElement;
    expect(statusBox).toBeTruthy();
    expect(statusBox.getAttribute('role')).toBe('status');
    expect(statusBox.getAttribute('aria-live')).toBe('polite');
  });

  it('Phase 2: activating the different-address button clears selection and resets delivery fields', async () => {
    cartService.addToCart(mockFood);
    (authService as any).currentUserState.set(mockUser);
    const sampleAddress = {
      id: 99,
      label: 'Home',
      recipientName: 'Aarav Sharma',
      recipientPhone: '9876543210',
      addressLine1: '402 Sunshine Tower',
      addressLine2: 'Wing B',
      landmark: 'Near City Mall',
      city: 'Pune',
      state: 'Maharashtra',
      pincode: '411001',
      isDefault: true,
      createdAt: '2026-09-29T10:00:00Z',
      updatedAt: '2026-09-29T10:00:00Z',
    };
    (addressService as any).addressesState.set([sampleAddress]);

    fixture = TestBed.createComponent(Checkout);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();

    component.selectSavedAddress(sampleAddress);
    fixture.detectChanges();
    expect(component.selectedAddressId()).toBe(99);

    const differentAddressBtn = fixture.nativeElement.querySelector('.btn-different-address') as HTMLButtonElement;
    expect(differentAddressBtn).toBeTruthy();

    differentAddressBtn.click();
    fixture.detectChanges();

    expect(component.selectedAddressId()).toBeNull();
    expect(component.checkoutForm.get('addressLine1')?.value).toBe('');
    expect(component.checkoutForm.get('pincode')?.value).toBe('');
    expect(component.checkoutForm.get('recipientName')?.value).toBe('Rohan Pawar');
  });
});
