import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../../core/services/auth.service';
import { AddressService } from '../../../../core/services/address.service';
import {
  CustomerAddress,
  CreateAddressRequest,
  UpdateAddressRequest,
} from '../../../../shared/models/customer-address.model';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [RouterLink, DatePipe, ReactiveFormsModule],
  templateUrl: './profile.html',
  styleUrl: './profile.scss',
})
export class Profile implements OnInit {
  private readonly authService = inject(AuthService);
  private readonly addressService = inject(AddressService);
  private readonly fb = inject(FormBuilder);
  private readonly router = inject(Router);

  /** Direct reactive signal from AuthService */
  readonly currentUser = this.authService.currentUser;

  /** Saved customer addresses */
  readonly addresses = this.addressService.addresses;
  readonly isLoadingAddresses = this.addressService.isLoading;
  readonly addressError = this.addressService.error;

  /** Modal and form signals */
  readonly showAddressModal = signal(false);
  readonly editingAddress = signal<CustomerAddress | null>(null);
  readonly isSaving = signal(false);
  readonly saveError = signal<string | null>(null);
  readonly actionSuccessMessage = signal<string | null>(null);

  /** Reactive form for adding/editing an address */
  readonly addressForm: FormGroup = this.fb.group({
    label: ['Home', [Validators.required, Validators.maxLength(50)]],
    recipientName: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(120)]],
    recipientPhone: ['', [Validators.required, Validators.pattern(/^(?:\+91)?[6-9]\d{9}$/)]],
    addressLine1: ['', [Validators.required, Validators.minLength(5), Validators.maxLength(255)]],
    addressLine2: ['', [Validators.maxLength(255)]],
    landmark: ['', [Validators.maxLength(150)]],
    city: ['Pune', [Validators.required, Validators.minLength(2), Validators.maxLength(100)]],
    state: ['Maharashtra', [Validators.required, Validators.minLength(2), Validators.maxLength(100)]],
    pincode: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]],
    isDefault: [false],
  });

  /** Common label presets */
  readonly labelPresets = ['Home', 'Work', 'Other'];

  ngOnInit(): void {
    if (this.authService.isAuthenticated()) {
      this.addressService.loadAddresses().subscribe({
        error: () => {},
      });
    }
  }

  /**
   * Derive customer initials for avatar placeholder (e.g., "Rohan Pawar" -> "RP").
   */
  readonly userInitials = computed(() => {
    const user = this.currentUser();
    if (!user || !user.fullName) {
      return 'RH';
    }
    const parts = user.fullName.trim().split(/\s+/);
    if (parts.length >= 2) {
      return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    }
    return user.fullName.slice(0, 2).toUpperCase();
  });

  /**
   * Quick selector for label presets
   */
  selectLabel(label: string): void {
    this.addressForm.patchValue({ label });
  }

  /**
   * Open modal to create a new address
   */
  openAddModal(): void {
    this.editingAddress.set(null);
    this.saveError.set(null);
    const user = this.currentUser();
    this.addressForm.reset({
      label: 'Home',
      recipientName: user?.fullName || '',
      recipientPhone: user?.phone || '',
      addressLine1: '',
      addressLine2: '',
      landmark: '',
      city: 'Pune',
      state: 'Maharashtra',
      pincode: '',
      isDefault: this.addresses().length === 0,
    });
    this.showAddressModal.set(true);
  }

  /**
   * Open modal to edit an existing address
   */
  openEditModal(address: CustomerAddress): void {
    this.editingAddress.set(address);
    this.saveError.set(null);
    this.addressForm.patchValue({
      label: address.label,
      recipientName: address.recipientName,
      recipientPhone: address.recipientPhone,
      addressLine1: address.addressLine1,
      addressLine2: address.addressLine2 || '',
      landmark: address.landmark || '',
      city: address.city,
      state: address.state,
      pincode: address.pincode,
      isDefault: address.isDefault,
    });
    this.showAddressModal.set(true);
  }

  /**
   * Close the address modal
   */
  closeModal(): void {
    if (this.isSaving()) return;
    this.showAddressModal.set(false);
    this.editingAddress.set(null);
    this.saveError.set(null);
  }

  /**
   * Save address (create or update)
   */
  saveAddress(): void {
    if (this.addressForm.invalid) {
      this.addressForm.markAllAsTouched();
      return;
    }

    this.isSaving.set(true);
    this.saveError.set(null);

    const formVal = this.addressForm.value;
    const editing = this.editingAddress();

    if (editing) {
      const payload: UpdateAddressRequest = {
        label: formVal.label.trim(),
        recipientName: formVal.recipientName.trim(),
        recipientPhone: formVal.recipientPhone.trim(),
        addressLine1: formVal.addressLine1.trim(),
        addressLine2: formVal.addressLine2?.trim() || null,
        landmark: formVal.landmark?.trim() || null,
        city: formVal.city.trim(),
        state: formVal.state.trim(),
        pincode: formVal.pincode.trim(),
        isDefault: formVal.isDefault,
      };

      this.addressService.updateAddress(editing.id, payload).subscribe({
        next: () => {
          this.isSaving.set(false);
          this.closeModal();
          this.showSuccessFeedback('Address updated successfully.');
        },
        error: (err: Error) => {
          this.isSaving.set(false);
          this.saveError.set(err.message || 'Failed to update address.');
        },
      });
    } else {
      const payload: CreateAddressRequest = {
        label: formVal.label.trim(),
        recipientName: formVal.recipientName.trim(),
        recipientPhone: formVal.recipientPhone.trim(),
        addressLine1: formVal.addressLine1.trim(),
        addressLine2: formVal.addressLine2?.trim() || null,
        landmark: formVal.landmark?.trim() || null,
        city: formVal.city.trim(),
        state: formVal.state.trim(),
        pincode: formVal.pincode.trim(),
        isDefault: formVal.isDefault,
      };

      this.addressService.createAddress(payload).subscribe({
        next: () => {
          this.isSaving.set(false);
          this.closeModal();
          this.showSuccessFeedback('Address saved successfully.');
        },
        error: (err: Error) => {
          this.isSaving.set(false);
          this.saveError.set(err.message || 'Failed to save address.');
        },
      });
    }
  }

  /**
   * Set address as default
   */
  setDefault(address: CustomerAddress): void {
    if (address.isDefault) return;
    this.addressService.setDefaultAddress(address.id).subscribe({
      next: () => {
        this.showSuccessFeedback(`"${address.label}" set as primary default address.`);
      },
      error: (err: Error) => {
        this.saveError.set(err.message || 'Failed to set default address.');
      },
    });
  }

  /**
   * Delete an address
   */
  deleteAddress(address: CustomerAddress): void {
    if (!confirm(`Are you sure you want to delete "${address.label}"?`)) {
      return;
    }
    this.addressService.deleteAddress(address.id).subscribe({
      next: () => {
        this.showSuccessFeedback(`"${address.label}" address deleted.`);
      },
      error: (err: Error) => {
        this.saveError.set(err.message || 'Failed to delete address.');
      },
    });
  }

  isFieldInvalid(field: string): boolean {
    const ctrl = this.addressForm.get(field);
    return !!(ctrl && ctrl.invalid && (ctrl.dirty || ctrl.touched));
  }

  private showSuccessFeedback(msg: string): void {
    this.actionSuccessMessage.set(msg);
    setTimeout(() => {
      this.actionSuccessMessage.set(null);
    }, 3500);
  }

  /**
   * Handle user logout and navigate to login.
   */
  logout(): void {
    this.authService.logout().subscribe({
      next: () => this.router.navigate(['/login']),
    });
  }
}
