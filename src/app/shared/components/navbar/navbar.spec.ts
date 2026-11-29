import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { signal } from '@angular/core';
import { of } from 'rxjs';
import { Navbar } from './navbar';
import { AuthService } from '../../../core/services/auth.service';
import { CartService } from '../../../core/services/cart.service';
import { RestaurantSettingsService } from '../../../core/services/restaurant-settings.service';
import { User } from '../../models/user.model';

describe('Navbar', () => {
  let component: Navbar;
  let fixture: ComponentFixture<Navbar>;
  let authServiceMock: {
    currentUser: ReturnType<typeof signal<User | null>>;
    isAuthenticated: ReturnType<typeof signal<boolean>>;
    logout: ReturnType<typeof vi.fn>;
  };
  let cartServiceMock: {
    totalQuantity: ReturnType<typeof signal<number>>;
  };
  let router: Router;

  beforeEach(async () => {
    authServiceMock = {
      currentUser: signal<User | null>(null),
      isAuthenticated: signal<boolean>(false),
      logout: vi.fn().mockReturnValue(of(undefined)),
    };

    cartServiceMock = {
      totalQuantity: signal<number>(0),
    };

    const settingsServiceMock = {
      restaurantName: signal('RestaurantHub'),
      logoUrl: signal(null),
    };

    await TestBed.configureTestingModule({
      imports: [Navbar],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authServiceMock },
        { provide: CartService, useValue: cartServiceMock },
        { provide: RestaurantSettingsService, useValue: settingsServiceMock },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Navbar);
    component = fixture.componentInstance;
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockImplementation(() => Promise.resolve(true));
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should render brand/home link, and primary nav links Menu, Orders, and Cart', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const brandHomeLink = compiled.querySelector('.logo[routerLink="/"]');
    const menuLink = compiled.querySelector('a[routerLink="/menu"]');
    const ordersLink = compiled.querySelector('a[routerLink="/orders"]');
    const cartLink = compiled.querySelector('a[routerLink="/cart"]');

    expect(brandHomeLink).toBeTruthy();
    expect(menuLink?.textContent?.trim()).toBe('Menu');
    expect(ordersLink?.textContent?.trim()).toBe('Orders');
    expect(cartLink?.textContent?.trim()).toContain('Cart');
  });

  it('should NOT duplicate Home as a primary nav item, and NOT include About or Contact in Navbar', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const primaryNavLinks = compiled.querySelector('.nav-links');
    const homeInPrimaryNav = primaryNavLinks?.querySelector('a[routerLink="/"]');
    const aboutLink = compiled.querySelector('a[routerLink="/about"]');
    const contactLink = compiled.querySelector('a[routerLink="/contact"]');

    expect(homeInPrimaryNav).toBeNull();
    expect(aboutLink).toBeNull();
    expect(contactLink).toBeNull();
  });

  it('should show Sign in button and NOT show Register button or Admin link when unauthenticated', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const signInBtn = compiled.querySelector('.btn-signin');
    const registerLink = compiled.querySelector('a[routerLink="/register"]');
    const adminLink = compiled.querySelector('a[routerLink="/admin"]');
    const profileLink = compiled.querySelector('a[routerLink="/profile"]');
    const signOutBtn = compiled.querySelector('.btn-signout');

    expect(signInBtn).toBeTruthy();
    expect(signInBtn?.textContent?.trim()).toBe('Sign in');
    expect(registerLink).toBeNull();
    expect(adminLink).toBeNull();
    expect(profileLink).toBeNull();
    expect(signOutBtn).toBeNull();
  });

  it('should show Profile link and Sign out button when authenticated', async () => {
    authServiceMock.currentUser.set({
      id: 'USR-01',
      fullName: 'Rohan Pawar',
      email: 'rohan@example.com',
      phone: '9876543210',
      createdAt: '2026-01-01',
    });
    authServiceMock.isAuthenticated.set(true);

    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    const signInBtn = compiled.querySelector('.btn-signin');
    const profileLink = compiled.querySelector('a[routerLink="/profile"]');
    const signOutBtn = compiled.querySelector('.btn-signout');

    expect(signInBtn).toBeNull();
    expect(profileLink).toBeTruthy();
    expect(profileLink?.textContent?.trim()).toBe('Profile');
    expect(signOutBtn).toBeTruthy();
    expect(signOutBtn?.textContent?.trim()).toBe('Sign out');
  });

  it('should call authService.logout and navigate to root on Sign out click', () => {
    authServiceMock.isAuthenticated.set(true);
    authServiceMock.currentUser.set({
      id: 'USR-01',
      fullName: 'Rohan Pawar',
      email: 'rohan@example.com',
      phone: '9876543210',
      createdAt: '2026-01-01',
    });
    fixture.detectChanges();

    const signOutBtn = fixture.nativeElement.querySelector('.btn-signout') as HTMLButtonElement;
    signOutBtn.click();

    expect(authServiceMock.logout).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/']);
  });

  it('should display restrained cart count when cart has items', async () => {
    cartServiceMock.totalQuantity.set(3);
    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    const cartCount = compiled.querySelector('.cart-count');
    expect(cartCount).toBeTruthy();
    expect(cartCount?.textContent?.trim()).toBe('3');
  });

  it('should show Admin link pointing to /admin ONLY when authenticated user has ADMIN role', async () => {
    // Non-admin customer
    authServiceMock.currentUser.set({
      id: 'USR-CUST',
      fullName: 'Customer Rohan',
      email: 'rohan@example.com',
      phone: '9876543210',
      role: 'CUSTOMER',
      createdAt: '2026-01-01',
    });
    authServiceMock.isAuthenticated.set(true);

    fixture.detectChanges();
    await fixture.whenStable();

    let compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('a[routerLink="/admin"]')).toBeNull();

    // Admin user
    authServiceMock.currentUser.set({
      id: 'USR-ADMIN',
      fullName: 'Admin Chef',
      email: 'admin@example.com',
      phone: '9876543210',
      role: 'ADMIN',
      createdAt: '2026-01-01',
    });

    fixture.detectChanges();
    await fixture.whenStable();

    compiled = fixture.nativeElement as HTMLElement;
    const adminLink = compiled.querySelector('a[routerLink="/admin"]');
    expect(adminLink).toBeTruthy();
    expect(adminLink?.textContent?.trim()).toBe('Admin');
  });

  it('should toggle and close the mobile navigation menu', () => {
    expect(component.isMenuOpen()).toBe(false);

    component.toggleMenu();
    expect(component.isMenuOpen()).toBe(true);

    component.toggleMenu();
    expect(component.isMenuOpen()).toBe(false);

    component.toggleMenu();
    expect(component.isMenuOpen()).toBe(true);

    component.closeMenu();
    expect(component.isMenuOpen()).toBe(false);
  });

  it('should close mobile menu on escape key', () => {
    component.isMenuOpen.set(true);
    expect(component.isMenuOpen()).toBe(true);

    component.onEscape();
    expect(component.isMenuOpen()).toBe(false);
  });
});
