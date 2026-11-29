import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { signal } from '@angular/core';
import { Cart } from './cart';
import { CartService } from '../../../../core/services/cart.service';
import { RestaurantSettingsService } from '../../../../core/services/restaurant-settings.service';
import { Food } from '../../../../shared/models/food.model';
import { CartItem } from '../../../../shared/models/cart-item.model';

describe('Cart Component', () => {
  let component: Cart;
  let fixture: ComponentFixture<Cart>;
  let cartServiceMock: {
    cartItems: ReturnType<typeof signal<CartItem[]>>;
    totalQuantity: ReturnType<typeof signal<number>>;
    subtotal: ReturnType<typeof signal<number>>;
    deliveryFee: ReturnType<typeof signal<number>>;
    grandTotal: ReturnType<typeof signal<number>>;
    isEmpty: ReturnType<typeof signal<boolean>>;
    increaseQuantity: ReturnType<typeof vi.fn>;
    decreaseQuantity: ReturnType<typeof vi.fn>;
    removeItem: ReturnType<typeof vi.fn>;
    clearCart: ReturnType<typeof vi.fn>;
  };

  const mockFood: Food = {
    id: '1',
    name: 'Butter Naan',
    description: 'Crispy buttered flatbread',
    category: 'Breads',
    categorySlug: 'breads',
    price: 60,
    rating: 4.8,
    image: 'naan.jpg',
    isVeg: true,
    isPopular: true,
  };

  beforeEach(async () => {
    cartServiceMock = {
      cartItems: signal<CartItem[]>([{ food: mockFood, quantity: 2 }]),
      totalQuantity: signal<number>(2),
      subtotal: signal<number>(120),
      deliveryFee: signal<number>(40),
      grandTotal: signal<number>(160),
      isEmpty: signal<number>(0).asReadonly() as any,
      increaseQuantity: vi.fn(),
      decreaseQuantity: vi.fn(),
      removeItem: vi.fn(),
      clearCart: vi.fn(),
    };
    (cartServiceMock as any).isEmpty = signal(false);

    const settingsServiceMock = {
      deliveryFee: signal(40),
      freeDeliveryThreshold: signal(500),
      currencySymbol: signal('₹'),
      isAcceptingOrders: signal(true),
    };

    await TestBed.configureTestingModule({
      imports: [Cart],
      providers: [
        provideRouter([]),
        { provide: CartService, useValue: cartServiceMock },
        { provide: RestaurantSettingsService, useValue: settingsServiceMock },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Cart);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create cart component and compute free delivery progress dynamically', () => {
    expect(component).toBeTruthy();
    expect(component.freeDeliveryThreshold()).toBe(500);
    expect(component.amountForFreeDelivery()).toBe(380); // 500 - 120
    expect(component.freeDeliveryProgress()).toBe(24); // (120 / 500) * 100
  });

  it('should delegate increase, decrease, remove, and clear actions to CartService', () => {
    component.onIncrease('1');
    expect(cartServiceMock.increaseQuantity).toHaveBeenCalledWith('1');

    component.onDecrease('1');
    expect(cartServiceMock.decreaseQuantity).toHaveBeenCalledWith('1');

    component.onRemove('1');
    expect(cartServiceMock.removeItem).toHaveBeenCalledWith('1');

    component.onClear();
    expect(cartServiceMock.clearCart).toHaveBeenCalled();
  });

  it('should display warning banner and disable checkout when accepting orders is false', () => {
    const settingsService = TestBed.inject(RestaurantSettingsService);
    (settingsService.isAcceptingOrders as any).set(false);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    const warning = compiled.querySelector('.cart-warning-banner');
    expect(warning).toBeTruthy();
    expect(warning?.textContent).toContain('Online ordering paused');
    const disabledBtn = compiled.querySelector('.checkout-btn.btn-disabled');
    expect(disabledBtn).toBeTruthy();
    expect(disabledBtn?.textContent?.trim()).toBe('Ordering paused');
  });

  it('should render editorial cart header and avoid outdated badge', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const headerTitle = compiled.querySelector('.cart-title');
    const badge = compiled.querySelector('.cart-badge');
    expect(headerTitle?.textContent?.trim()).toBe('Your cart.');
    expect(badge).toBeNull();
  });

  it('should render minimal empty cart state when cart is empty', () => {
    (cartServiceMock as any).isEmpty.set(true);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    const emptyTitle = compiled.querySelector('.empty-title');
    const browseBtn = compiled.querySelector('.browse-menu-btn');
    expect(emptyTitle?.textContent?.trim()).toBe('Your cart is empty.');
    expect(browseBtn?.textContent?.trim()).toBe('Browse menu');
  });

  it('should render filled cart item row with dish name, controls, and continue browsing link', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const itemName = compiled.querySelector('.item-name');
    expect(itemName?.textContent?.trim()).toBe('Butter Naan');

    const heading = compiled.querySelector('#items-heading');
    expect(heading?.textContent?.trim()).toBe('Your order');

    const qtyControls = compiled.querySelector('.quantity-controls');
    expect(qtyControls).toBeTruthy();

    const removeBtn = compiled.querySelector('.remove-btn');
    expect(removeBtn?.textContent?.trim()).toContain('Remove');

    const continueLink = compiled.querySelector('.continue-shopping a');
    expect(continueLink?.getAttribute('routerlink') || continueLink?.getAttribute('href')).toBe('/menu');
    expect(continueLink?.textContent?.trim()).toContain('Continue browsing');
  });

  it('should render neutral fallback icon when image fails and avoid emoji fallback', () => {
    component.onImageError('1');
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    const fallback = compiled.querySelector('.item-image-fallback');
    expect(fallback).toBeTruthy();
    expect(fallback?.querySelector('.ph-bowl-food')).toBeTruthy();
    expect(compiled.textContent).not.toContain('🍽');
  });

  it('should render order summary with subtotal, total, and checkout route', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const summaryCard = compiled.querySelector('.summary-card');
    expect(summaryCard).toBeTruthy();
    expect(summaryCard?.textContent).toContain('Order summary');
    expect(summaryCard?.textContent).toContain('Subtotal (2 items)');
    expect(summaryCard?.textContent).toContain('Total');

    const checkoutLink = compiled.querySelector('.checkout-btn') as HTMLElement;
    expect(checkoutLink?.getAttribute('routerlink') || checkoutLink?.getAttribute('href')).toBe('/checkout');
    expect(checkoutLink?.textContent?.trim()).toContain('Proceed to checkout');
  });

  it('should render calm free delivery applied state without celebratory emoji when delivery fee is zero', () => {
    (cartServiceMock as any).deliveryFee.set(0);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    const perkBanner = compiled.querySelector('.delivery-perk-banner.achieved');
    expect(perkBanner).toBeTruthy();
    expect(perkBanner?.textContent).toContain('Free delivery applied');
    expect(perkBanner?.querySelector('.ph-check-circle')).toBeTruthy();
    expect(perkBanner?.textContent).not.toContain('🎉');
    expect(compiled.querySelector('.free-text')?.textContent?.trim()).toBe('Free');
  });
});

