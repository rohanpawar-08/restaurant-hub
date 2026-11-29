import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { signal } from '@angular/core';
import { of } from 'rxjs';
import { Profile } from './profile';
import { AuthService } from '../../../../core/services/auth.service';
import { AddressService } from '../../../../core/services/address.service';
import { User } from '../../../../shared/models/user.model';
import { CustomerAddress } from '../../../../shared/models/customer-address.model';

describe('Profile', () => {
  let component: Profile;
  let fixture: ComponentFixture<Profile>;
  let authServiceMock: {
    currentUser: ReturnType<typeof signal<User | null>>;
    isAuthenticated: ReturnType<typeof vi.fn>;
    logout: ReturnType<typeof vi.fn>;
  };
  let addressServiceMock: {
    addresses: ReturnType<typeof signal<CustomerAddress[]>>;
    isLoading: ReturnType<typeof signal<boolean>>;
    error: ReturnType<typeof signal<string | null>>;
    loadAddresses: ReturnType<typeof vi.fn>;
    createAddress: ReturnType<typeof vi.fn>;
    updateAddress: ReturnType<typeof vi.fn>;
    setDefaultAddress: ReturnType<typeof vi.fn>;
    deleteAddress: ReturnType<typeof vi.fn>;
  };
  let router: Router;

  const mockUser: User = {
    id: 'USR-SEED-001',
    fullName: 'Rohan Pawar',
    email: 'rohan@restauranthub.com',
    phone: '9876543210',
    createdAt: '2026-01-15T10:00:00.000Z',
  };

  const mockAddress1: CustomerAddress = {
    id: 1,
    label: 'Home',
    recipientName: 'Rohan Pawar',
    recipientPhone: '9876543210',
    addressLine1: 'Flat 101, Green Heights',
    city: 'Pune',
    state: 'Maharashtra',
    pincode: '411001',
    isDefault: true,
    createdAt: '2026-09-29T10:00:00Z',
    updatedAt: '2026-09-29T10:00:00Z',
  };

  const mockAddress2: CustomerAddress = {
    id: 2,
    label: 'Work',
    recipientName: 'Rohan Pawar',
    recipientPhone: '9876543210',
    addressLine1: 'Tech Park, Tower 2',
    city: 'Pune',
    state: 'Maharashtra',
    pincode: '411057',
    isDefault: false,
    createdAt: '2026-09-29T10:05:00Z',
    updatedAt: '2026-09-29T10:05:00Z',
  };

  beforeEach(async () => {
    authServiceMock = {
      currentUser: signal<User | null>(mockUser),
      isAuthenticated: vi.fn().mockReturnValue(true),
      logout: vi.fn().mockReturnValue(of(undefined)),
    };

    addressServiceMock = {
      addresses: signal<CustomerAddress[]>([mockAddress1, mockAddress2]),
      isLoading: signal<boolean>(false),
      error: signal<string | null>(null),
      loadAddresses: vi.fn().mockReturnValue(of([mockAddress1, mockAddress2])),
      createAddress: vi.fn().mockReturnValue(of(mockAddress1)),
      updateAddress: vi.fn().mockReturnValue(of(mockAddress1)),
      setDefaultAddress: vi.fn().mockReturnValue(of(mockAddress2)),
      deleteAddress: vi.fn().mockReturnValue(of(undefined)),
    };

    await TestBed.configureTestingModule({
      imports: [Profile],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authServiceMock },
        { provide: AddressService, useValue: addressServiceMock },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Profile);
    component = fixture.componentInstance;
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockImplementation(() => Promise.resolve(true));
    fixture.detectChanges();
  });

  it('should create the profile component', () => {
    expect(component).toBeTruthy();
  });

  it('should render customer details correctly', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const nameEl = compiled.querySelector('.user-fullname');
    const emailEl = compiled.querySelector('.user-email');
    const initialsEl = compiled.querySelector('.avatar-initials');

    expect(nameEl?.textContent).toContain('Rohan Pawar');
    expect(emailEl?.textContent).toContain('rohan@restauranthub.com');
    expect(initialsEl?.textContent?.trim()).toBe('RP');
  });

  it('should compute avatar initials for single word names and multiple words', () => {
    expect(component.userInitials()).toBe('RP');

    authServiceMock.currentUser.set({
      id: 'USR-02',
      fullName: 'Alice',
      email: 'alice@example.com',
      phone: '9988776655',
      createdAt: '2026-01-01',
    });
    expect(component.userInitials()).toBe('AL');

    authServiceMock.currentUser.set({
      id: 'USR-03',
      fullName: 'John Middle Doe',
      email: 'john@example.com',
      phone: '9988776655',
      createdAt: '2026-01-01',
    });
    expect(component.userInitials()).toBe('JD');
  });

  it('should render links to /orders and /menu', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const ordersLink = compiled.querySelector('a[routerLink="/orders"]');
    const menuLink = compiled.querySelector('a[routerLink="/menu"]');

    expect(ordersLink).toBeTruthy();
    expect(menuLink).toBeTruthy();
  });

  it('should render saved addresses list with labels and default badge', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const addressItems = compiled.querySelectorAll('.address-card-item');
    expect(addressItems.length).toBe(2);
    expect(addressItems[0].textContent).toContain('Home');
    expect(addressItems[0].textContent).toContain('Primary Default');
    expect(addressItems[1].textContent).toContain('Work');
  });

  it('should open modal to add new address', () => {
    component.openAddModal();
    expect(component.showAddressModal()).toBe(true);
    expect(component.editingAddress()).toBeNull();
    expect(component.addressForm.get('recipientName')?.value).toBe('Rohan Pawar');
  });

  it('should open modal to edit existing address', () => {
    component.openEditModal(mockAddress2);
    expect(component.showAddressModal()).toBe(true);
    expect(component.editingAddress()).toBe(mockAddress2);
    expect(component.addressForm.get('label')?.value).toBe('Work');
    expect(component.addressForm.get('addressLine1')?.value).toBe('Tech Park, Tower 2');
  });

  it('should call AddressService.createAddress when saving a new address', () => {
    component.openAddModal();
    component.addressForm.patchValue({
      label: 'Gym',
      recipientName: 'Rohan Pawar',
      recipientPhone: '9876543210',
      addressLine1: 'Sports Complex, Road 5',
      city: 'Pune',
      state: 'Maharashtra',
      pincode: '411001',
      isDefault: false,
    });

    component.saveAddress();
    expect(addressServiceMock.createAddress).toHaveBeenCalled();
    expect(component.showAddressModal()).toBe(false);
  });

  it('should call AddressService.updateAddress when editing an existing address', () => {
    component.openEditModal(mockAddress1);
    component.addressForm.patchValue({
      label: 'Home Renovated',
    });

    component.saveAddress();
    expect(addressServiceMock.updateAddress).toHaveBeenCalledWith(
      1,
      expect.objectContaining({ label: 'Home Renovated' })
    );
  });

  it('should call AddressService.setDefaultAddress when clicking Set Default', () => {
    component.setDefault(mockAddress2);
    expect(addressServiceMock.setDefaultAddress).toHaveBeenCalledWith(2);
  });

  it('should call AddressService.deleteAddress when confirmed', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    component.deleteAddress(mockAddress2);
    expect(addressServiceMock.deleteAddress).toHaveBeenCalledWith(2);
  });

  it('should trigger logout and navigate to login on button click', () => {
    component.logout();
    expect(authServiceMock.logout).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
  });

  it('should render unauthenticated fallback message when currentUser is null', async () => {
    authServiceMock.currentUser.set(null);
    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    const fallbackEl = compiled.querySelector('.unauthenticated-card');
    expect(fallbackEl).toBeTruthy();
    expect(fallbackEl?.textContent).toContain('No Active Session');
  });

  it('should render editorial header, Phosphor icons, and avoid decorative emojis', () => {
    const compiled = fixture.nativeElement as HTMLElement;

    // Editorial Header
    const overline = compiled.querySelector('.profile-overline');
    const title = compiled.querySelector('.profile-title');
    expect(overline?.textContent?.trim()).toBe('MY ACCOUNT');
    expect(title?.textContent?.trim()).toBe('Your profile.');

    // Phosphor Icons
    const phosphorIcons = compiled.querySelectorAll('i.ph');
    expect(phosphorIcons.length).toBeGreaterThan(0);

    // No legacy emojis in text content
    const emojiRegex = /[👤⚡📦🍽️🚪📍🏡📞✓⚠️]/;
    expect(emojiRegex.test(compiled.textContent || '')).toBe(false);
  });
});
