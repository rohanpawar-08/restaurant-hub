import { Component, computed, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { CurrencyPipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { debounceTime, distinctUntilChanged } from 'rxjs/operators';
import { CartService } from '../../../../core/services/cart.service';
import { OrderService } from '../../../../core/services/order.service';
import { AuthService } from '../../../../core/services/auth.service';
import { AddressService } from '../../../../core/services/address.service';
import { RestaurantSettingsService } from '../../../../core/services/restaurant-settings.service';
import { PaymentMethod, PaymentOption } from '../../../../shared/models/checkout.model';
import { CreateOrderApiRequest } from '../../../../core/api/models/order-api.model';
import { RestaurantAvailability } from '../../../../shared/models/restaurant-settings.model';
import { CustomerAddress } from '../../../../shared/models/customer-address.model';

@Component({
  selector: 'app-checkout',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, CurrencyPipe],
  templateUrl: './checkout.html',
  styleUrl: './checkout.scss',
})
export class Checkout implements OnInit, OnDestroy {
  private readonly fb = inject(FormBuilder);
  readonly cartService = inject(CartService);
  private readonly orderService = inject(OrderService);
  private readonly authService = inject(AuthService);
  readonly addressService = inject(AddressService);
  private readonly settingsService = inject(RestaurantSettingsService);
  private readonly router = inject(Router);
  private readonly subs = new Subscription();

  /** Saved customer delivery addresses */
  readonly savedAddresses = this.addressService.addresses;
  readonly selectedAddressId = signal<number | null>(null);

  /** Direct cart signals */
  readonly cartItems = this.cartService.cartItems;
  readonly totalQuantity = this.cartService.totalQuantity;
  readonly subtotal = this.cartService.subtotal;
  readonly deliveryFee = this.cartService.deliveryFee;
  readonly grandTotal = this.cartService.grandTotal;
  readonly isEmpty = this.cartService.isEmpty;
  readonly isAcceptingOrders = this.settingsService.isAcceptingOrders;

  /** Availability & Operating Rules state */
  readonly availability = signal<RestaurantAvailability | null>(null);
  readonly availabilityLoading = signal<boolean>(false);
  readonly availabilityError = signal<string | null>(null);

  readonly minimumOrderAmount = computed(() => {
    return this.availability()?.minimumOrderAmount ?? (this.settingsService.minimumOrderAmount ? this.settingsService.minimumOrderAmount() : 0);
  });

  readonly amountNeededForMinimum = computed(() => {
    const min = this.minimumOrderAmount();
    const currentSubtotal = this.subtotal();
    return currentSubtotal < min ? min - currentSubtotal : 0;
  });

  readonly isRestaurantOpen = computed(() => {
    const avail = this.availability();
    return avail ? avail.currentlyOpen : true;
  });

  readonly isPincodeServiceable = computed(() => {
    const avail = this.availability();
    return avail ? avail.pincodeServiceable : null;
  });

  readonly dynamicDeliveryFee = computed(() => {
    return this.availability()?.deliveryFee ?? this.deliveryFee();
  });

  readonly dynamicFreeDeliveryThreshold = computed(() => {
    return this.availability()?.freeDeliveryThreshold ?? (this.settingsService.freeDeliveryThreshold ? this.settingsService.freeDeliveryThreshold() : 500);
  });

  readonly estimatedDeliveryMinutes = computed(() => {
    return this.availability()?.estimatedDeliveryMinutes ?? (this.settingsService.estimatedDeliveryMinutes ? this.settingsService.estimatedDeliveryMinutes() : 35);
  });

  readonly formValid = signal<boolean>(false);

  readonly canPlaceOrder = computed(() => {
    if (!this.formValid() || this.checkoutForm.invalid || this.isSubmitting() || this.selectedPaymentMethod() !== 'cod') {
      return false;
    }
    if (!this.isAcceptingOrders()) {
      return false;
    }
    if (this.availabilityLoading()) {
      return false;
    }
    if (this.amountNeededForMinimum() > 0) {
      return false;
    }
    const avail = this.availability();
    if (avail) {
      if (!avail.currentlyOpen || !avail.acceptingOrders || !avail.pincodeServiceable || !avail.canPlaceOrder) {
        return false;
      }
    }
    return true;
  });

  /** Component state */
  readonly isSubmitting = signal(false);
  readonly isSubmitted = signal(false);
  readonly selectedPaymentMethod = signal<PaymentMethod>('cod');
  readonly onlinePaymentNotice = signal<string | null>(null);
  readonly serverErrorMessage = signal<string | null>(null);
  private readonly failedImages = signal<Record<string, boolean>>({});

  /** Payment Options: COD is active, online methods are marked Coming Soon and disabled */
  readonly paymentOptions: PaymentOption[] = [
    {
      id: 'cod',
      title: 'Cash on Delivery',
      subtitle: 'Pay with cash upon food delivery',
      icon: '💵',
      badge: 'Active',
      isAvailable: true,
    },
    {
      id: 'upi',
      title: 'UPI (GPay / PhonePe / Paytm)',
      subtitle: 'Instant payment via UPI ID or QR code',
      icon: '📱',
      badge: 'Coming Soon',
      isAvailable: false,
    },
    {
      id: 'card',
      title: 'Credit / Debit Card',
      subtitle: 'Visa, Mastercard, RuPay cards',
      icon: '💳',
      badge: 'Coming Soon',
      isAvailable: false,
    },
  ];

  /** Reactive Checkout Form for immutable delivery snapshot */
  readonly checkoutForm: FormGroup = this.fb.group({
    recipientName: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(120)]],
    phone: [
      '',
      [
        Validators.required,
        Validators.pattern(/^[6-9]\d{9}$/),
      ],
    ],
    addressLine1: ['', [Validators.required, Validators.minLength(5), Validators.maxLength(255)]],
    addressLine2: ['', [Validators.maxLength(255)]],
    landmark: ['', [Validators.maxLength(150)]],
    city: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(100)]],
    state: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(100)]],
    pincode: [
      '',
      [
        Validators.required,
        Validators.pattern(/^\d{6}$/),
      ],
    ],
    deliveryInstructions: ['', [Validators.maxLength(500)]],
    paymentMethod: ['cod', [Validators.required]],
  });

  ngOnInit(): void {
    const user = this.authService.currentUser();
    if (user) {
      // Prefill recipientName and phone from current auth session
      // Customer is free to edit these for this specific delivery snapshot
      this.checkoutForm.patchValue({
        recipientName: user.fullName || '',
        phone: user.phone || '',
      });
    }

    // Form validation signal sync
    this.formValid.set(this.checkoutForm.valid);
    this.subs.add(
      this.checkoutForm.statusChanges.subscribe(() => {
        this.formValid.set(this.checkoutForm.valid);
      })
    );

    // Initial availability lookup
    this.checkAvailability();

    // Debounced PIN lookup
    const pinControl = this.checkoutForm.get('pincode');
    if (pinControl) {
      const pinSub = pinControl.valueChanges
        .pipe(
          debounceTime(350),
          distinctUntilChanged()
        )
        .subscribe((val: string) => {
          const pin = val?.trim() || '';
          if (/^\d{6}$/.test(pin)) {
            this.checkAvailability(pin);
          } else {
            this.checkAvailability();
          }
        });
      this.subs.add(pinSub);
    }
    // Load saved addresses for authenticated customer
    if (this.authService.isAuthenticated()) {
      this.subs.add(
        this.addressService.loadAddresses().subscribe({
          next: (addresses) => {
            if (addresses && addresses.length > 0) {
              const defaultAddr = addresses.find((a) => a.isDefault) || addresses[0];
              this.selectSavedAddress(defaultAddr);
            }
          },
          error: () => {},
        })
      );
    }
  }

  /**
   * Select a saved delivery address and populate the checkout delivery form.
   * Customer may still edit values for this specific order snapshot.
   */
  selectSavedAddress(address: CustomerAddress): void {
    this.selectedAddressId.set(address.id);
    this.checkoutForm.patchValue({
      recipientName: address.recipientName,
      phone: address.recipientPhone,
      addressLine1: address.addressLine1,
      addressLine2: address.addressLine2 || '',
      landmark: address.landmark || '',
      city: address.city,
      state: address.state,
      pincode: address.pincode,
    });
    this.checkoutForm.markAsDirty();
    this.checkAvailability(address.pincode);
  }

  /**
   * Clear address selection and reset delivery fields for manual different address entry.
   */
  useDifferentAddress(): void {
    this.selectedAddressId.set(null);
    const user = this.authService.currentUser();
    this.checkoutForm.patchValue({
      recipientName: user?.fullName || '',
      phone: user?.phone || '',
      addressLine1: '',
      addressLine2: '',
      landmark: '',
      city: '',
      state: '',
      pincode: '',
    });
    this.checkoutForm.markAsPristine();
    this.checkAvailability();
  }

  ngOnDestroy(): void {
    this.subs.unsubscribe();
  }

  checkAvailability(pincode?: string): void {
    if (typeof this.settingsService.checkAvailability !== 'function') {
      return;
    }
    this.availabilityLoading.set(true);
    this.availabilityError.set(null);

    this.settingsService.checkAvailability(pincode).subscribe({
      next: (res) => {
        this.availabilityLoading.set(false);
        this.availability.set(res);
      },
      error: () => {
        this.availabilityLoading.set(false);
        this.availabilityError.set('Unable to verify restaurant availability.');
      },
    });
  }

  /** Field validation helpers */
  isFieldInvalid(fieldName: string): boolean {
    const control = this.checkoutForm.get(fieldName);
    if (!control) {
      return false;
    }
    return control.invalid && (control.touched || control.dirty || this.isSubmitted());
  }

  getFieldError(fieldName: string): string {
    const control = this.checkoutForm.get(fieldName);
    if (!control || !control.errors) {
      return '';
    }

    if (control.errors['required']) {
      switch (fieldName) {
        case 'recipientName':
          return 'Full name is required';
        case 'phone':
          return 'Mobile number is required';
        case 'addressLine1':
          return 'Address Line 1 is required';
        case 'city':
          return 'City is required';
        case 'state':
          return 'State is required';
        case 'pincode':
          return 'PIN code is required';
        default:
          return 'This field is required';
      }
    }

    if (control.errors['minlength']) {
      const requiredLength = control.errors['minlength'].requiredLength;
      return `Must be at least ${requiredLength} characters`;
    }

    if (control.errors['maxlength']) {
      const requiredLength = control.errors['maxlength'].requiredLength;
      return `Must not exceed ${requiredLength} characters`;
    }

    if (control.errors['pattern']) {
      if (fieldName === 'phone') {
        return 'Please enter a valid 10-digit Indian mobile number (e.g. 9876543210)';
      }
      if (fieldName === 'pincode') {
        return 'Please enter a valid 6-digit PIN code (e.g. 416001)';
      }
    }

    return 'Invalid value';
  }

  onSelectPayment(method: PaymentMethod): void {
    if (method !== 'cod') {
      this.onlinePaymentNotice.set(
        'Online payment is not available yet. Please choose Cash on Delivery.'
      );
      return;
    }

    this.selectedPaymentMethod.set('cod');
    this.checkoutForm.patchValue({ paymentMethod: 'cod' });
    this.onlinePaymentNotice.set(null);
  }

  isImageFailed(foodId: string): boolean {
    return !!this.failedImages()[foodId];
  }

  onImageError(foodId: string): void {
    this.failedImages.update((current) => ({ ...current, [foodId]: true }));
  }

  /**
   * Handle Place Order Form Submission with Immutable Delivery Snapshot
   */
  onSubmit(): void {
    this.isSubmitted.set(true);
    this.serverErrorMessage.set(null);

    if (!this.isAcceptingOrders()) {
      this.serverErrorMessage.set("We're currently not accepting online orders.");
      return;
    }

    const avail = this.availability();
    if (avail) {
      if (!avail.currentlyOpen) {
        this.serverErrorMessage.set('Restaurant is currently closed.');
        return;
      }
      if (avail.pincodeServiceable === false) {
        this.serverErrorMessage.set(`Delivery is not available for PIN code ${this.checkoutForm.value.pincode}.`);
        return;
      }
    }

    if (this.amountNeededForMinimum() > 0) {
      this.serverErrorMessage.set(
        `Add ₹${this.amountNeededForMinimum().toFixed(2)} more to reach the minimum order.`
      );
      return;
    }

    if (this.isEmpty()) {
      return;
    }

    if (this.checkoutForm.invalid) {
      this.checkoutForm.markAllAsTouched();
      if (typeof document !== 'undefined') {
        const firstErrorEl = document.querySelector('.form-control.is-invalid, .form-group.has-error');
        firstErrorEl?.scrollIntoView({ behavior: 'smooth', block: 'center' });
      }
      return;
    }

    const currentPaymentMethod = this.selectedPaymentMethod();
    if (currentPaymentMethod !== 'cod' || this.checkoutForm.get('paymentMethod')?.value !== 'cod') {
      this.onlinePaymentNotice.set(
        'Online payment is not available yet. Please choose Cash on Delivery.'
      );
      return;
    }

    if (this.isSubmitting()) {
      return;
    }

    this.isSubmitting.set(true);

    const formValues = this.checkoutForm.value;
    const payload: CreateOrderApiRequest = {
      items: this.cartItems().map((item) => ({
        foodId: Number(item.food.id),
        quantity: item.quantity,
      })),
      delivery: {
        recipientName: formValues.recipientName.trim(),
        phone: formValues.phone.trim(),
        addressLine1: formValues.addressLine1.trim(),
        addressLine2: formValues.addressLine2 ? formValues.addressLine2.trim() : null,
        landmark: formValues.landmark ? formValues.landmark.trim() : null,
        city: formValues.city.trim(),
        state: formValues.state.trim(),
        pincode: formValues.pincode.trim(),
        deliveryInstructions: formValues.deliveryInstructions
          ? formValues.deliveryInstructions.trim()
          : null,
      },
      paymentMethod: 'COD',
    };

    this.orderService.createOrder(payload).subscribe({
      next: () => {
        this.isSubmitting.set(false);
        // Clear cart only after backend confirms successful order creation
        this.cartService.clearCart();
        this.router.navigate(['/order-success']);
      },
      error: (err) => {
        this.isSubmitting.set(false);
        const backendMsg = err.error?.message || err.message;
        this.serverErrorMessage.set(
          backendMsg || 'Unable to complete your order. Please check your network and try again.'
        );
      },
    });
  }
}
