import { ComponentFixture, TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { of, throwError } from 'rxjs';
import { AdminSettings } from './admin-settings';
import { RestaurantSettingsService } from '../../../../core/services/restaurant-settings.service';
import { RestaurantSettings } from '../../../../shared/models/restaurant-settings.model';

describe('AdminSettings', () => {
  let component: AdminSettings;
  let fixture: ComponentFixture<AdminSettings>;
  let settingsServiceMock: {
    settings: ReturnType<typeof signal<RestaurantSettings | null>>;
    updateSettings: ReturnType<typeof vi.fn>;
    checkMediaStatus: ReturnType<typeof vi.fn>;
    uploadMedia: ReturnType<typeof vi.fn>;
    getAdminServiceablePincodes: ReturnType<typeof vi.fn>;
    createServiceablePincode: ReturnType<typeof vi.fn>;
    toggleServiceablePincode: ReturnType<typeof vi.fn>;
    deleteServiceablePincode: ReturnType<typeof vi.fn>;
    getAdminOperatingHours: ReturnType<typeof vi.fn>;
    updateAdminOperatingHours: ReturnType<typeof vi.fn>;
  };

  const mockSettings: RestaurantSettings = {
    id: 1,
    restaurantName: 'Royal Spice Bistro',
    tagline: 'Authentic Indian Flavors',
    phone: '9876543210',
    email: 'contact@royalspice.com',
    addressLine1: '45 Palace Road',
    addressLine2: 'Near Central Park',
    city: 'Bengaluru',
    state: 'Karnataka',
    pinCode: '560001',
    currencyCode: 'INR',
    currencySymbol: '₹',
    deliveryFee: 40,
    freeDeliveryThreshold: 500,
    estimatedDeliveryMinutes: 35,
    minimumOrderAmount: 150,
    timezone: 'Asia/Kolkata',
    gstin: '29ABCDE1234F1Z5',
    fssaiNumber: '11521000000001',
    openingTime: '09:00:00',
    closingTime: '23:00:00',
    acceptingOrders: true,
    logoUrl: '/media/logo/logo.png',
    heroImageUrl: '/media/hero/hero.webp',
    primaryColor: '#FF6B00',
    secondaryColor: '#1E293B',
  };

  beforeEach(async () => {
    settingsServiceMock = {
      settings: signal<RestaurantSettings | null>(mockSettings),
      updateSettings: vi.fn().mockReturnValue(of(mockSettings)),
      checkMediaStatus: vi.fn().mockReturnValue(of({ available: true, provider: 'LOCAL', configured: true })),
      uploadMedia: vi.fn().mockReturnValue(of({ url: '/media/logo/new-logo.png', publicId: 'logo/new-logo.png' })),
      getAdminServiceablePincodes: vi.fn().mockReturnValue(of([{ id: 1, pincode: '400001', active: true }])),
      createServiceablePincode: vi.fn().mockReturnValue(of({ id: 2, pincode: '416001', active: true })),
      toggleServiceablePincode: vi.fn().mockReturnValue(of({ id: 1, pincode: '400001', active: false })),
      deleteServiceablePincode: vi.fn().mockReturnValue(of(undefined)),
      getAdminOperatingHours: vi.fn().mockReturnValue(of([{ id: 1, dayOfWeek: 'MONDAY', openTime: '09:00:00', closeTime: '23:00:00', closed: false }])),
      updateAdminOperatingHours: vi.fn().mockReturnValue(of([{ id: 1, dayOfWeek: 'MONDAY', openTime: '10:00:00', closeTime: '22:00:00', closed: false }])),
    };

    await TestBed.configureTestingModule({
      imports: [AdminSettings],
      providers: [
        { provide: RestaurantSettingsService, useValue: settingsServiceMock },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(AdminSettings);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create and populate all 8 form sections with current settings', () => {
    expect(component).toBeTruthy();
    expect(component.settingsForm.get('restaurantName')?.value).toBe('Royal Spice Bistro');
    expect(component.settingsForm.get('phone')?.value).toBe('9876543210');
    expect(component.settingsForm.get('pinCode')?.value).toBe('560001');
    expect(component.settingsForm.get('deliveryFee')?.value).toBe(40);
    expect(component.settingsForm.get('freeDeliveryThreshold')?.value).toBe(500);
    expect(component.settingsForm.get('acceptingOrders')?.value).toBe(true);
    expect(component.isMediaAvailable()).toBe(true);
    expect(component.mediaProvider()).toBe('LOCAL');
  });

  it('should validate invalid Indian mobile phone format', () => {
    const phoneControl = component.settingsForm.get('phone');
    phoneControl?.setValue('12345');
    phoneControl?.markAsTouched();
    expect(phoneControl?.valid).toBe(false);

    phoneControl?.setValue('9876543210');
    expect(phoneControl?.valid).toBe(true);
  });

  it('should validate invalid 6-digit Indian PIN code format', () => {
    const pinControl = component.settingsForm.get('pinCode');
    pinControl?.setValue('012345'); // Starts with 0
    expect(pinControl?.valid).toBe(false);

    pinControl?.setValue('560001');
    expect(pinControl?.valid).toBe(true);
  });

  it('should submit valid form and display success message', () => {
    component.onSubmit();

    expect(settingsServiceMock.updateSettings).toHaveBeenCalled();
    expect(component.successMessage()).toContain('Restaurant settings updated successfully');
    expect(component.isSaving()).toBe(false);
  });

  it('should handle update failure gracefully without blocking UI', () => {
    settingsServiceMock.updateSettings.mockReturnValue(
      throwError(() => ({ error: { message: 'Invalid GSTIN provided' } }))
    );

    component.onSubmit();

    expect(component.errorMessage()).toBe('Invalid GSTIN provided');
    expect(component.isSaving()).toBe(false);
  });

  it('should upload logo image with LOGO purpose and patch logoUrl in form', () => {
    const file = new File(['dummy'], 'logo.png', { type: 'image/png' });
    const event = {
      target: { files: [file] },
    } as unknown as Event;

    component.onLogoFileSelected(event);

    expect(settingsServiceMock.uploadMedia).toHaveBeenCalledWith(file, 'LOGO');
    expect(component.settingsForm.get('logoUrl')?.value).toBe('/media/logo/new-logo.png');
  });

  it('should upload hero image with HERO purpose and patch heroImageUrl in form', () => {
    settingsServiceMock.uploadMedia.mockReturnValue(
      of({ url: '/media/hero/new-hero.webp', publicId: 'hero/new-hero.webp' })
    );

    const file = new File(['dummy'], 'hero.webp', { type: 'image/webp' });
    const event = {
      target: { files: [file] },
    } as unknown as Event;

    component.onHeroFileSelected(event);

    expect(settingsServiceMock.uploadMedia).toHaveBeenCalledWith(file, 'HERO');
    expect(component.settingsForm.get('heroImageUrl')?.value).toBe('/media/hero/new-hero.webp');
  });

  it('should validate minimum order amount in form', () => {
    const minOrderControl = component.settingsForm.get('minimumOrderAmount');
    expect(minOrderControl?.value).toBe(150);
    expect(minOrderControl?.valid).toBe(true);

    minOrderControl?.setValue(-10);
    expect(minOrderControl?.valid).toBe(false);

    minOrderControl?.setValue(200);
    expect(minOrderControl?.valid).toBe(true);

    component.onSubmit();
    expect(settingsServiceMock.updateSettings).toHaveBeenCalledWith(
      expect.objectContaining({ minimumOrderAmount: 200 })
    );
  });

  it('should manage serviceable PIN codes (add, toggle, delete) and handle duplicate error', () => {
    expect(component.serviceablePincodes().length).toBe(1);
    expect(component.serviceablePincodes()[0].pincode).toBe('400001');

    // Add PIN invalid length
    component.newPincode.set('123');
    component.addPincode();
    expect(component.pincodeError()).toContain('exactly 6 digits');

    // Add PIN valid
    component.newPincode.set('416001');
    component.addPincode();
    expect(settingsServiceMock.createServiceablePincode).toHaveBeenCalledWith('416001', true);
    expect(component.serviceablePincodes().length).toBe(2);
    expect(component.pincodeSuccess()).toContain('added successfully');

    // Duplicate PIN error simulation
    settingsServiceMock.createServiceablePincode.mockReturnValue(
      throwError(() => ({ error: { message: 'PIN code 416001 is already configured.' } }))
    );
    component.newPincode.set('416001');
    component.addPincode();
    expect(component.pincodeError()).toBe('PIN code 416001 is already configured.');

    // Toggle PIN status
    component.togglePincode(1);
    expect(settingsServiceMock.toggleServiceablePincode).toHaveBeenCalledWith(1);
    expect(component.serviceablePincodes().find((p) => p.id === 1)?.active).toBe(false);

    // Delete PIN
    component.deletePincode(1);
    expect(settingsServiceMock.deleteServiceablePincode).toHaveBeenCalledWith(1);
    expect(component.serviceablePincodes().find((p) => p.id === 1)).toBeUndefined();
  });

  it('should manage weekly operating hours and toggle closed days', () => {
    expect(component.operatingHours().length).toBe(1);
    expect(component.operatingHours()[0].dayOfWeek).toBe('MONDAY');

    // Toggle closed
    component.updateHourField(0, 'closed', true);
    expect(component.operatingHours()[0].closed).toBe(true);

    // Change open and close time
    component.updateHourField(0, 'openTime', '10:00');
    component.updateHourField(0, 'closeTime', '22:00');
    expect(component.operatingHours()[0].openTime).toBe('10:00:00');
    expect(component.operatingHours()[0].closeTime).toBe('22:00:00');

    // Save hours
    component.saveOperatingHours();
    expect(settingsServiceMock.updateAdminOperatingHours).toHaveBeenCalled();
    expect(component.hoursSuccess()?.toLowerCase()).toContain('operating hours updated successfully');
  });

  it('editorial styling: renders editorial overline, title, Phosphor icons, and no legacy emojis', () => {
    fixture = TestBed.createComponent(AdminSettings);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;

    // Overline & title
    const overline = compiled.querySelector('.admin-overline');
    expect(overline?.textContent?.trim()).toBe('CONFIGURATION');

    const title = compiled.querySelector('.page-title');
    expect(title?.textContent).toContain('Restaurant Settings & Branding');

    // Phosphor icons present
    const phosphorIcons = compiled.querySelectorAll('i.ph');
    expect(phosphorIcons.length).toBeGreaterThan(0);

    // No legacy emojis in rendered markup
    const emojiRegex = /[💾✅⚠️✕📁⏳ℹ️]/;
    expect(emojiRegex.test(compiled.textContent || '')).toBe(false);
  });
});
