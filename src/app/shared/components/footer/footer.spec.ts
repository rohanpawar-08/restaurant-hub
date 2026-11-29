import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { signal } from '@angular/core';
import { Footer } from './footer';
import { RestaurantSettingsService } from '../../../core/services/restaurant-settings.service';

describe('Footer', () => {
  let component: Footer;
  let fixture: ComponentFixture<Footer>;

  const mockSettingsService = {
    restaurantName: signal('RestaurantHub India'),
    tagline: signal('Simple, honest food ordering'),
    phone: signal('9876543210'),
    email: signal('hello@restauranthub.com'),
    addressLine1: signal('123 Gourmet St'),
    addressLine2: signal('Bandra West'),
    city: signal('Mumbai'),
    state: signal('Maharashtra'),
    pinCode: signal('400050'),
    gstin: signal('27ABCDE1234F1Z5'),
    fssaiNumber: signal('11521000000001'),
    openingTime: signal('10:00:00'),
    closingTime: signal('23:00:00'),
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Footer],
      providers: [
        provideRouter([]),
        { provide: RestaurantSettingsService, useValue: mockSettingsService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Footer);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create and render dynamic restaurant brand, tagline, and current year', () => {
    expect(component).toBeTruthy();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('RestaurantHub India');
    expect(compiled.textContent).toContain('Simple, honest food ordering');
    expect(compiled.textContent).toContain(new Date().getFullYear().toString());
  });

  it('should render dynamic contact details, formatted 12-hour hours, and compliance data without badges or icons', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('123 Gourmet St');
    expect(compiled.textContent).toContain('Mumbai');
    expect(compiled.textContent).toContain('9876543210');
    expect(compiled.textContent).toContain('hello@restauranthub.com');
    expect(compiled.textContent).toContain('Daily: 10:00 AM – 11:00 PM');
    expect(component.formattedHours()).toBe('Daily: 10:00 AM – 11:00 PM');
    expect(compiled.textContent).toContain('FSSAI 11521000000001');
    expect(compiled.textContent).toContain('GSTIN 27ABCDE1234F1Z5');

    // No compliance badge icons
    expect(compiled.querySelector('.material-symbols-rounded')).toBeNull();
  });

  it('should render Explore and Account links with valid application routes', () => {
    const compiled = fixture.nativeElement as HTMLElement;

    // Explore links
    expect(compiled.querySelector('a[routerLink="/"]')).toBeTruthy();
    expect(compiled.querySelector('a[routerLink="/menu"]')).toBeTruthy();
    expect(compiled.querySelector('a[routerLink="/about"]')).toBeTruthy();
    expect(compiled.querySelector('a[routerLink="/contact"]')).toBeTruthy();

    // Account links
    expect(compiled.querySelector('a[routerLink="/login"]')).toBeTruthy();
    expect(compiled.querySelector('a[routerLink="/register"]')).toBeTruthy();
    expect(compiled.querySelector('a[routerLink="/orders"]')).toBeTruthy();
    expect(compiled.querySelector('a[routerLink="/cart"]')).toBeTruthy();
  });

  it('should NOT render fake social links or fake legal links', () => {
    const compiled = fixture.nativeElement as HTMLElement;

    // No fake social links
    expect(compiled.querySelector('.social-links')).toBeNull();
    expect(compiled.querySelector('a[href="#"]')).toBeNull();

    // No fake legal links
    expect(compiled.textContent).not.toContain('Privacy Policy');
    expect(compiled.textContent).not.toContain('Terms of Service');
    expect(compiled.textContent).not.toContain('Cookie Settings');
  });
});
